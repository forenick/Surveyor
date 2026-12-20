package dev.skysurveyor.sell;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SackText.Tier;

public final class SackBook {
	public static final long SELL_SACKS_CAP = 71_680;

	public enum Source {
		GEM_SACK, SELL_SACKS
	}

	public record Count(long count, boolean atLeast, Source source, long at) {
	}

	private final Map<String, Count> sacks = new HashMap<>();
	private final Map<String, Boolean> ignored = new HashMap<>();
	private Map<String, Long> inventory = Map.of();
	private SellSacks sellSacks;
	private long sellSacksAt;

	public void gemSack(List<Tier> tiers, long now) {
		for (Tier tier : tiers) sacks.put(tier.item(), new Count(tier.count(), false, Source.GEM_SACK, now));
	}

	public void sellSacks(SellSacks lore, long now) {
		sellSacks = lore;
		sellSacksAt = now;
		for (SackText.SellLine line : lore.lines()) {
			// red 0x, nothing sells
			if (line.count() == 0) continue;
			boolean capped = line.count() >= SELL_SACKS_CAP;
			Count known = sacks.get(line.item());
			boolean floor = capped || known != null && known.source() == Source.GEM_SACK;
			if (floor && known != null && known.count() >= line.count()) continue;
			sacks.put(line.item(), new Count(line.count(), capped, Source.SELL_SACKS, now));
		}
	}

	public void sacksMessage(int windowSeconds, List<ItemCount> added, List<ItemCount> removed, long now) {
		long since = now - windowSeconds * 1000L;
		for (ItemCount item : added) change(item, item.count(), since);
		for (ItemCount item : removed) change(item, -item.count(), since);
	}

	private void change(ItemCount item, long delta, long since) {
		String key = SackText.item(item.item());
		Count known = sacks.get(key);
		// else counts twice
		if (known == null || known.at() > since) return;
		sacks.put(key, new Count(Math.max(0, known.count() + delta), known.atLeast(), known.source(), known.at()));
	}

	public void inventory(Map<String, Long> counts) {
		inventory = Map.copyOf(counts);
	}

	public void ignored(String item, boolean ignore) {
		ignored.put(item, ignore);
	}

	public Count sack(String item) {
		return sacks.get(item);
	}

	public Map<String, Count> sacks() {
		return Map.copyOf(sacks);
	}

	public long inventory(String item) {
		return inventory.getOrDefault(item, 0L);
	}

	public Map<String, Long> held() {
		Map<String, Long> all = new HashMap<>(inventory);
		sacks.forEach((item, count) -> all.merge(item, count.count(), Long::sum));
		return Map.copyOf(all);
	}

	public long held(String item) {
		Count sack = sacks.get(item);
		return (sack == null ? 0 : sack.count()) + inventory(item);
	}

	public Boolean ignored(String item) {
		return ignored.get(item);
	}

	public SellSacks sellSacks() {
		return sellSacks;
	}

	public long sellSacksAt() {
		return sellSacksAt;
	}

	public Double tax() {
		return sellSacks == null ? null : sellSacks.tax();
	}
}
