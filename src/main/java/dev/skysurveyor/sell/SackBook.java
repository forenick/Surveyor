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
	private Map<String, Long> offers = Map.of();
	private SellSacks sellSacks;
	private SellSacks soldFrom;
	private long sellSacksAt;
	private String profile;
	private int changes;

	public void gemSack(List<Tier> tiers, long now) {
		for (Tier tier : tiers) sacks.put(tier.item(), new Count(tier.count(), false, Source.GEM_SACK, now));
		changes++;
	}

	public void sellSacks(SellSacks lore, long now) {
		// hypixel shows it once more
		if (lore.equals(soldFrom)) return;
		soldFrom = null;
		if (!lore.equals(sellSacks)) changes++;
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
		changes++;
	}

	public void crafted(SackText.Crafted craft, long now) {
		if (craft.from() == null) return;
		Count from = sacks.get(craft.from());
		if (from == null) return;
		sacks.put(craft.from(), new Count(Math.max(0, from.count() - craft.count() * craft.per()), from.atLeast(), from.source(), now));
		Count into = sacks.get(craft.item());
		if (craft.toInventory()) inventory = plus(inventory, craft.item(), craft.count());
		else if (into != null) sacks.put(craft.item(), new Count(into.count() + craft.count(), into.atLeast(), into.source(), now));
		changes++;
	}

	public void npcSold(String item, long count) {
		if (inventory(item) <= 0) return;
		inventory = plus(inventory, item, -count);
		changes++;
	}

	public void bazaarSold(String item, long count, long now) {
		Count sack = sacks.get(item);
		boolean fromSacks = sack != null && (inventory(item) < count || shownInSellSacks(item, count));
		if (!fromSacks) {
			npcSold(item, count);
			return;
		}
		sacks.put(item, new Count(Math.max(0, sack.count() - count), sack.atLeast(), sack.source(), now));
		if (sellSacks != null) soldFrom = sellSacks;
		changes++;
	}

	public void offer(SackText.Offer offer) {
		switch (offer.change()) {
			case SETUP -> {
				offers = plus(offers, offer.item(), offer.count());
				inventory = plus(inventory, offer.item(), -offer.count());
			}
			case CLAIMED -> offers = plus(offers, offer.item(), -offer.count());
			case CANCELLED -> {
				offers = plus(offers, offer.item(), -offer.count());
				inventory = plus(inventory, offer.item(), offer.count());
			}
		}
		changes++;
	}

	public Map<String, Long> offers() {
		return offers;
	}

	private boolean shownInSellSacks(String item, long count) {
		if (sellSacks == null) return false;
		for (SackText.SellLine line : sellSacks.lines()) if (line.item().equals(item) && line.count() == count) return true;
		return false;
	}

	public boolean profile(String id) {
		boolean switched = profile != null && !profile.equals(id);
		profile = id;
		if (switched) clear();
		return switched;
	}

	public void clear() {
		sacks.clear();
		ignored.clear();
		inventory = Map.of();
		offers = Map.of();
		sellSacks = null;
		soldFrom = null;
		sellSacksAt = 0;
		changes++;
	}

	private static Map<String, Long> plus(Map<String, Long> counts, String item, long delta) {
		Map<String, Long> out = new HashMap<>(counts);
		long now = Math.max(0, out.getOrDefault(item, 0L) + delta);
		if (now == 0) out.remove(item);
		else out.put(item, now);
		return Map.copyOf(out);
	}

	public void inventory(Map<String, Long> counts) {
		if (counts.equals(inventory)) return;
		inventory = Map.copyOf(counts);
		changes++;
	}

	public void ignored(String item, boolean ignore) {
		if (!Boolean.valueOf(ignore).equals(ignored.put(item, ignore))) changes++;
	}

	public int changes() {
		return changes;
	}

	public boolean counted() {
		boolean sackSeen = false;
		for (Count count : sacks.values()) {
			if (count.atLeast()) return false;
			sackSeen |= count.source() == Source.GEM_SACK;
		}
		return sackSeen;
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
