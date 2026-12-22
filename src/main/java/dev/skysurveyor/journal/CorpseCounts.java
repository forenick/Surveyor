package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.journal.JournalStats.CorpseCount;

// the tab list shows a corpse as looted up to 3 s late, too late for a quick exit, so chat counts too
public final class CorpseCounts {
	private CorpseCounts() {
	}

	public static Map<String, CorpseCount> of(JournalEntry entry) {
		return of(entry.corpses(), entry.loots());
	}

	public static Map<String, CorpseCount> of(Shaft shaft) {
		return of(shaft.corpses(), shaft.loots());
	}

	public static Map<String, CorpseCount> of(List<Corpse> corpses, List<CorpseLoot> loots) {
		Map<String, int[]> counts = new LinkedHashMap<>();
		for (Corpse corpse : corpses) {
			int[] count = counts.computeIfAbsent(corpse.type(), t -> new int[3]);
			if (corpse.looted()) count[0]++;
			count[1]++;
		}
		for (CorpseLoot loot : loots) counts.computeIfAbsent(loot.type(), t -> new int[3])[2]++;
		Map<String, CorpseCount> result = new LinkedHashMap<>();
		for (String type : JournalStats.ordered(counts.keySet())) {
			int[] count = counts.get(type);
			int looted = Math.max(count[0], count[2]);
			result.put(type, new CorpseCount(looted, Math.max(count[1], looted)));
		}
		return result;
	}

	public static Map<String, CorpseCount> of(List<JournalEntry> entries) {
		Map<String, int[]> sums = new LinkedHashMap<>();
		for (JournalEntry entry : entries) {
			of(entry).forEach((type, count) -> {
				int[] sum = sums.computeIfAbsent(type, t -> new int[2]);
				sum[0] += count.looted();
				sum[1] += count.total();
			});
		}
		Map<String, CorpseCount> result = new LinkedHashMap<>();
		for (String type : JournalStats.ordered(sums.keySet())) result.put(type, new CorpseCount(sums.get(type)[0], sums.get(type)[1]));
		return result;
	}

	public static int looted(JournalEntry entry, String type) {
		int tab = 0;
		for (Corpse corpse : entry.corpses()) {
			if (corpse.looted() && corpse.type().equals(type)) tab++;
		}
		int chat = 0;
		for (CorpseLoot loot : entry.loots()) {
			if (loot.type().equals(type)) chat++;
		}
		return Math.max(tab, chat);
	}

	public static int looted(Map<String, CorpseCount> counts) {
		return counts.values().stream().mapToInt(CorpseCount::looted).sum();
	}

	public static int total(Map<String, CorpseCount> counts) {
		return counts.values().stream().mapToInt(CorpseCount::total).sum();
	}

	public record Part(char color, String text) {
	}

	public static List<Part> parts(Map<String, CorpseCount> counts) {
		return parts(counts, (count, letter) -> count.looted() + "/" + count.total() + " " + letter);
	}

	public static List<Part> shortParts(Map<String, CorpseCount> counts) {
		return parts(counts, (count, letter) -> (count.looted() == count.total() ? String.valueOf(count.looted()) : count.looted() + "/" + count.total()) + letter);
	}

	private static List<Part> parts(Map<String, CorpseCount> counts, BiFunction<CorpseCount, Character, String> label) {
		List<Part> parts = new ArrayList<>();
		for (Map.Entry<String, CorpseCount> e : counts.entrySet()) {
			CorpseCount count = e.getValue();
			char color = count.looted() > 0 ? CorpseType.color(e.getKey()).charAt(1) : '8';
			parts.add(new Part(color, label.apply(count, e.getKey().charAt(0))));
		}
		return parts;
	}
}
