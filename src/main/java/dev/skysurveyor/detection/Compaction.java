package dev.skysurveyor.detection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.ShaftEvent.SacksChanged;

// a Sacks message lists all you got and also takes off what the compactor used up:
// +4,133 Glacite, +32 Enchanted Glacite, -4,160 Glacite is one compaction, not a sale
public final class Compaction {
	// the compactor also uses items from earlier messages, that shortfall comes off the next adds
	private final Map<String, Long> owed = new HashMap<>();
	// in the sacks but not mined (stash, loot), what the compactor makes of these isn't counted either
	private final Map<String, Long> free = new HashMap<>();

	public static Map<String, Long> of(SacksChanged sacks, Map<String, Long> crafted) {
		Map<String, Long> added = new HashMap<>();
		sacks.added().forEach(item -> added.merge(item.item(), item.count(), Long::sum));
		Map<String, Long> removed = new LinkedHashMap<>();
		sacks.removed().forEach(item -> removed.merge(item.item(), item.count(), Long::sum));
		Map<String, Long> compacted = new LinkedHashMap<>();
		removed.forEach((item, count) -> {
			Ladder.Step step = Ladder.compactsInto(item);
			if (step == null) return;
			long craftedInto = crafted.getOrDefault(step.into(), 0L);
			long into = added.getOrDefault(step.into(), 0L) - craftedInto;
			long taken = count - craftedInto * step.per();
			// the compactor takes whole steps and makes no more than what came in, anything else was sold or taken out
			if (into <= 0 || taken <= 0 || taken % step.per() != 0 || taken / step.per() > into) return;
			compacted.put(item, taken);
		});
		return compacted;
	}

	static Map<String, Long> combined(SacksChanged sacks, Map<String, Long> crafted, Map<String, Long> compacted) {
		Map<String, Long> combined = new LinkedHashMap<>(compacted);
		for (ItemCount item : sacks.removed()) {
			Ladder.Step step = Ladder.compactsInto(item.item());
			long used = step == null ? 0 : Math.min(item.count(), crafted.getOrDefault(step.into(), 0L) * step.per());
			if (used > 0) combined.merge(item.item(), used, Long::sum);
		}
		return combined;
	}

	public static Map<String, Long> beforeCompacting(Map<String, Long> added, Map<String, Long> compacted) {
		Map<String, Long> made = new LinkedHashMap<>(added);
		compacted.forEach((item, count) -> {
			Ladder.Step step = Ladder.compactsInto(item);
			if (step != null) made.computeIfPresent(step.into(), (into, has) -> Math.max(0, has - count / step.per()));
		});
		return made;
	}

	public static Map<String, Long> own(SacksChanged sacks, Map<String, Long> allCompacted) {
		Map<String, Long> all = new LinkedHashMap<>();
		sacks.added().forEach(item -> all.merge(item.item(), item.count(), Long::sum));
		Map<String, Long> added = withoutMade(all, allCompacted);
		Map<String, Long> compacted = moved(allCompacted);
		Map<String, Long> own = new LinkedHashMap<>();
		added.forEach((item, count) -> {
			long left = count - compacted.getOrDefault(item, 0L);
			if (left > 0) own.put(item, left);
		});
		compacted.forEach((item, count) -> {
			long older = count - added.getOrDefault(item, 0L);
			Ladder.Step step = Ladder.compactsInto(item);
			if (older <= 0 || step == null) return;
			long made = Math.round(older / (double) step.per());
			own.computeIfPresent(step.into(), (into, has) -> has > made ? has - made : null);
		});
		return own;
	}

	private static boolean keepsInput(String item) {
		Ladder.Step step = Ladder.compactsInto(item);
		return step != null && step.keepsInput();
	}

	private static Map<String, Long> withoutMade(Map<String, Long> added, Map<String, Long> compacted) {
		Map<String, Long> made = new LinkedHashMap<>(compacted);
		made.keySet().removeIf(item -> !keepsInput(item));
		return made.isEmpty() ? added : beforeCompacting(added, made);
	}

	private static Map<String, Long> moved(Map<String, Long> compacted) {
		Map<String, Long> moved = new LinkedHashMap<>(compacted);
		moved.keySet().removeIf(Compaction::keepsInput);
		return moved;
	}

	public void free(Map<String, Long> uncounted) {
		uncounted.forEach((item, count) -> free.merge(item, count, Long::sum));
	}

	public Map<String, Long> net(Map<String, Long> allAdded, Map<String, Long> allCompacted) {
		Map<String, Long> added = withoutMade(allAdded, allCompacted);
		Map<String, Long> compacted = moved(allCompacted);
		Set<String> items = new LinkedHashSet<>(added.keySet());
		items.addAll(compacted.keySet());
		Map<String, Long> made = fromFree(added, compacted);
		Map<String, Long> net = new LinkedHashMap<>();
		for (String item : items) {
			long count = added.getOrDefault(item, 0L) - compacted.getOrDefault(item, 0L) - owed.getOrDefault(item, 0L)
					- made.getOrDefault(item, 0L);
			if (count < 0) {
				owed.put(item, -count);
			} else {
				owed.remove(item);
				if (count > 0) net.put(item, count);
			}
		}
		return net;
	}

	private Map<String, Long> fromFree(Map<String, Long> added, Map<String, Long> compacted) {
		Map<String, Long> made = new HashMap<>();
		List<String> items = new ArrayList<>(compacted.keySet());
		items.sort(Comparator.comparingInt(Compaction::stepsLeft).reversed());
		for (String item : items) {
			Ladder.Step step = Ladder.compactsInto(item);
			long shortBy = compacted.get(item) + owed.getOrDefault(item, 0L) - added.getOrDefault(item, 0L) + made.getOrDefault(item, 0L);
			long used = Math.min(shortBy, free.getOrDefault(item, 0L));
			if (step == null || used <= 0) continue;
			long into = Math.round(used / (double) step.per());
			free.merge(item, -used, Long::sum);
			free.merge(step.into(), into, Long::sum);
			made.merge(item, -used, Long::sum);
			made.merge(step.into(), into, Long::sum);
		}
		return made;
	}

	private static int stepsLeft(String item) {
		int steps = 0;
		for (Ladder.Step step = Ladder.compactsInto(item); step != null && steps < 8; step = Ladder.compactsInto(step.into())) steps++;
		return steps;
	}

	public Map<String, Long> owed() {
		return Map.copyOf(owed);
	}

	public void owe(Map<String, Long> more) {
		more.forEach((item, count) -> owed.merge(item, count, Long::sum));
	}
}
