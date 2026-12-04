package dev.skysurveyor.detection;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.detection.ShaftEvent.SacksChanged;

// material stash pickup shows up in the next sacks msg as a gain, count only
// items new to the sacks msgs go first, mined ones show up in every msg
// pickup before the msgs window = went to the inventory (sacks full, rec 11-21)
public final class StashPickups {
	// msg lags its window, same as outside mining
	private static final long SLACK_MILLIS = 2_000L;

	private long pending;
	private long pickedAt = -1;
	private final Set<String> seen = new HashSet<>();

	public void picked(long count, long now) {
		pending += count;
		pickedAt = now;
	}

	// what of this msg came from the stash
	public Map<String, Long> onSacks(SacksChanged sacks, long now) {
		Map<String, Long> taken = new LinkedHashMap<>();
		if (pending > 0 && pickedAt >= now - sacks.windowSeconds() * 1000L - SLACK_MILLIS) {
			for (boolean old : new boolean[] {false, true}) {
				for (ItemCount item : sacks.added()) {
					if (pending <= 0 || seen.contains(item.item()) != old) continue;
					long take = Math.min(pending, item.count());
					taken.merge(item.item(), take, Long::sum);
					pending -= take;
				}
			}
		}
		// rest went to the inventory
		pending = 0;
		sacks.added().forEach(item -> seen.add(item.item()));
		return taken;
	}
}
