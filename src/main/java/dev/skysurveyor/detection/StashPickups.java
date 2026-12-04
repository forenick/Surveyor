package dev.skysurveyor.detection;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import dev.skysurveyor.detection.ShaftEvent.SacksChanged;

// material stash pickup shows up in the next sacks msg as a gain, count only
// unconfirmed: rec 11-21 only shows one going to the inventory
// only items new to the sacks msgs, net of compaction, own gem + metal last
// pickup before the msgs window = went to the inventory (sacks full, rec 11-21)
public final class StashPickups {
	// msg lags its window, same as outside mining
	private static final long SLACK_MILLIS = 2_000L;
	// unconfirmed: msg right before the chat line may already hold it
	private static final long MSG_FIRST_MILLIS = 1_000L;

	private long pending;
	private long pickedAt = -1;
	private long lastSacksAt = Long.MIN_VALUE / 2;
	private final Set<String> seen = new HashSet<>();

	// next shaft gets the pickup, not what the last one saw
	public StashPickups carry() {
		StashPickups next = new StashPickups();
		next.pending = pending;
		next.pickedAt = pickedAt;
		next.lastSacksAt = lastSacksAt;
		return next;
	}

	public void picked(long count, long now) {
		pending += count;
		pickedAt = now;
	}

	// what of this msg came from the stash. crafted = supercraft results since the last msg
	public Map<String, Long> onSacks(SacksChanged sacks, Map<String, Long> crafted, long now, Predicate<String> own) {
		Map<String, Long> taken = new LinkedHashMap<>();
		boolean inWindow = pickedAt >= now - sacks.windowSeconds() * 1000L - SLACK_MILLIS;
		if (pending > 0 && inWindow && lastSacksAt < pickedAt - MSG_FIRST_MILLIS) {
			Map<String, Long> added = new LinkedHashMap<>();
			sacks.added().forEach(item -> added.merge(item.item(), item.count(), Long::sum));
			Map<String, Long> net = new Compaction().net(added, Compaction.of(sacks, crafted));
			for (boolean ownPass : new boolean[] {false, true}) {
				for (Map.Entry<String, Long> e : net.entrySet()) {
					String item = e.getKey();
					if (pending <= 0 || seen.contains(item) || own.test(item) != ownPass) continue;
					long count = e.getValue() - crafted.getOrDefault(item, 0L);
					if (count <= 0) continue;
					long take = Math.min(pending, count);
					taken.merge(item, take, Long::sum);
					pending -= take;
				}
			}
		}
		// rest went to the inventory
		pending = 0;
		lastSacksAt = now;
		sacks.added().forEach(item -> seen.add(item.item()));
		return taken;
	}
}
