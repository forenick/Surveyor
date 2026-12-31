package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SackText.Tier;

public final class SackBook {
	public static final long SELL_SACKS_CAP = 71_680;
	static final long WINDOW_SLACK = 1_000;
	static final long PENDING_SLACK = 5_000;
	static final long SETTLE_MS = 1_000;
	// the inventory is read once a second and can be a moment behind chat
	static final long SURE_MS = 1_500;
	static final long DROP_MS = 2_000;
	// the inventory is read once a second, so a message is at most that much ahead of it
	private static final long TOLD_MS = 2_000;
	// a guess: longer than one round of selling between two crafts of the same gem
	static final long STARTED_MS = 10 * 60_000;
	// longer than prices are kept
	static final long SOLD_MS = 15 * 60_000;
	// Hypixel's old lore was seen for about 4 s, the rest is a guess to be safe
	static final long STALE_MS = 10_000;
	private static final SellSacks SOLD_OUT = new SellSacks(List.of(), 0, 0, 0, true);

	public enum Source {
		GEM_SACK, SELL_SACKS, RECIPE
	}

	public enum Round {
		NONE, CRAFTING, SELLING
	}

	public record Count(long count, boolean atLeast, Source source, long at) {
		boolean exact() {
			return source != Source.SELL_SACKS;
		}

		Count plus(long delta) {
			return new Count(Math.max(0, count + delta), atLeast, source, at);
		}
	}

	private record Pending(String item, long delta, long at) {
	}

	private record Sale(String item, long count, long at) {
	}

	// from = the earliest it can have happened, a [Sacks] message is about the seconds before it
	private record Gain(String item, long delta, long from, long at) {
	}

	public record Saved(String profile, Map<String, Count> sacks, Set<String> gemSack, Map<String, Boolean> ignored, Map<String, Long> offers) {
	}

	private final Map<String, Count> sacks = new HashMap<>();
	private final Map<String, Long> atLore = new HashMap<>();
	private final Map<String, Boolean> ignored = new HashMap<>();
	private final Set<String> gemSackItems = new HashSet<>();
	private final List<Pending> pending = new ArrayList<>();
	// taken out by a [Sacks] message, the inventory is only read after it
	private final List<Sale> told = new ArrayList<>();
	// chat is the same for a sale from the sacks and from the inventory, these wait for the next inventory
	private final List<Sale> unsure = new ArrayList<>();
	private final Map<String, Sale> dropped = new HashMap<>();
	// changes to items without a count yet, for when the saved counts come in
	private final List<Sale> sold = new ArrayList<>();
	private final Map<String, Long> unseen = new HashMap<>();
	private final List<Gain> gains = new ArrayList<>();
	private final Map<String, Long> crafted = new HashMap<>();
	private Map<String, Long> inventory = Map.of();
	private Map<String, Long> offers = Map.of();
	private SellSacks sellSacks;
	private SellSacks soldFrom;
	private long soldAt;
	private long sellSacksAt;
	private String profile;
	private Round round = Round.NONE;
	private boolean toClaim;
	private int changes;

	public void gemSack(List<Tier> tiers, long now) {
		for (Tier tier : tiers) {
			read(tier.item(), new Count(tier.count(), false, Source.GEM_SACK, now));
			gemSackItems.add(tier.item());
		}
		changes++;
	}

	public void sellSacks(SellSacks lore, long now) {
		// Hypixel shows the lore from before the sale for a few seconds after it
		if (lore.equals(soldFrom) && now - soldAt < STALE_MS) return;
		soldFrom = null;
		Map<String, Long> was = sackCounts();
		Map<String, Long> wasAtLore = Map.copyOf(atLore);
		boolean changed = !lore.equals(sellSacks);
		sellSacks = lore;
		sellSacksAt = now;
		for (SackText.SellLine line : lore.lines()) {
			// a red 0x line only means nobody buys it, the sack can still hold it
			if (line.count() == 0) continue;
			boolean capped = line.count() >= SELL_SACKS_CAP;
			Count known = sacks.get(line.item());
			boolean exact = known != null && known.exact();
			if (known != null && known.count() >= line.count() && (capped || exact && lore.shortOfOrders())) continue;
			if (exact && known.count() == line.count() || justChanged(line.item(), now)) continue;
			sacks.put(line.item(), new Count(line.count(), capped, exact ? known.source() : Source.SELL_SACKS, now));
			unseen.remove(line.item());
		}
		atLore.clear();
		atLore.putAll(sackCounts());
		if (changed || !was.equals(sackCounts()) || !wasAtLore.equals(atLore)) changes++;
	}

	public void ingredient(Tier shown, long now) {
		String item = shown.item();
		Count known = sacks.get(item);
		if (inventory(item) > 0 || justChanged(item, now)) return;
		boolean exact = known != null && known.exact();
		if (exact && known.count() == shown.count() && !known.atLeast()) return;
		read(item, new Count(shown.count(), false, exact ? known.source() : Source.RECIPE, now));
		changes++;
	}

	private void read(String item, Count count) {
		unseen.remove(item);
		Count old = sacks.put(item, count);
		atLore.put(item, old == null ? count.count() : atLore.getOrDefault(item, old.count()) + count.count() - old.count());
	}

	private boolean justChanged(String item, long now) {
		return pending.stream().anyMatch(p -> p.item().equals(item) && now - p.at() < SETTLE_MS);
	}

	public void sacksMessage(int windowSeconds, List<ItemCount> added, List<ItemCount> removed, long now) {
		long since = now - windowSeconds * 1000L - WINDOW_SLACK;
		pending.removeIf(p -> p.at() < since - PENDING_SLACK);
		gains.removeIf(gain -> now - gain.at() > SackKeeper.UNSURE_MS);
		for (ItemCount item : removed) settle(SackText.item(item.item()));
		for (ItemCount item : added) change(item, item.count(), since, now);
		for (ItemCount item : removed) {
			long left = change(item, -item.count(), since, now);
			if (left < 0) told.add(new Sale(SackText.item(item.item()), -left, now));
		}
	}

	// returns what nothing before the message explained
	// 0 when a screen may have it already, or the inventory would not take it off either
	private long change(ItemCount item, long delta, long since, long now) {
		String key = SackText.item(item.item());
		Count known = sacks.get(key);
		long left = unexplained(key, delta);
		// a screen read inside the message's window already has this change, it would count twice
		if (known == null) unseen.merge(key, left, Long::sum);
		if (left != 0 && (known == null || known.at() < since)) gains.add(new Gain(key, left, since, now));
		if (known == null || left == 0) return left;
		if (known.at() >= since) return 0;
		sacks.put(key, known.plus(left));
		changes++;
		return left;
	}

	private long unexplained(String item, long delta) {
		long left = delta;
		for (int i = 0; i < pending.size() && left != 0; i++) {
			Pending p = pending.get(i);
			if (!p.item().equals(item) || Long.signum(p.delta()) != Long.signum(left)) continue;
			long take = Math.abs(p.delta()) < Math.abs(left) ? p.delta() : left;
			left -= take;
			pending.set(i, new Pending(item, p.delta() - take, p.at()));
		}
		return left;
	}

	public void crafted(SackText.Crafted craft, long now) {
		if (craft.from() == null) return;
		if (craft.toInventory()) round = Round.CRAFTING;
		TierGroup.Part part = TierGroup.of(craft.item());
		crafted.put(part.of().item(part.of().group().top()), now);
		Count from = sacks.get(craft.from());
		if (from == null) return;
		long used = craft.count() * craft.per();
		sacks.put(craft.from(), from.plus(-used));
		pending.add(new Pending(craft.from(), -used, now));
		Count into = sacks.get(craft.item());
		if (craft.toInventory()) inventory = plus(inventory, craft.item(), craft.count());
		else if (into != null) {
			sacks.put(craft.item(), into.plus(craft.count()));
			pending.add(new Pending(craft.item(), craft.count(), now));
		}
		changes++;
	}

	public void npcSold(String item, long count) {
		if (inventory(item) <= 0) return;
		if (TierGroup.top(item)) round = Round.SELLING;
		inventory = plus(inventory, item, -count);
		changes++;
	}

	public void bazaarSold(String item, long count, long now) {
		sold.removeIf(sale -> now - sale.at() > SOLD_MS);
		sold.add(new Sale(item, count, now));
		Sale drop = dropped.remove(item);
		if (drop != null && drop.count() >= count && now - drop.at() <= DROP_MS) return;
		boolean inInventory = inventory(item) >= count;
		if (!sacks.containsKey(item) || inInventory && lineOf(item, count) == null) npcSold(item, count);
		else if (inInventory) unsure.add(new Sale(item, count, now));
		else soldFromSacks(new Sale(item, count, now));
	}

	public Map<String, Long> soldAfter(long at) {
		Map<String, Long> out = new HashMap<>();
		for (Sale sale : sold) if (sale.at() > at) out.merge(sale.item(), sale.count(), Long::sum);
		return out;
	}

	private void soldFromSacks(Sale sale) {
		String item = sale.item();
		Count sack = sacks.get(item);
		// a screen read after the sale already has it
		if (sack == null || sack.at() > sale.at()) return;
		SackText.SellLine line = lineOf(item, sale.count());
		sacks.put(item, sack.plus(-sale.count()));
		pending.add(new Pending(item, -sale.count(), sale.at()));
		if (soldFrom == null) {
			soldFrom = sellSacks;
			soldAt = sale.at();
		}
		if (line != null && sellSacks != SOLD_OUT) soldOut(soldFrom);
		// one click sells no more than the cap, what's over it can still be sold
		if (sellSacks == SOLD_OUT) atLore.put(item, line != null && line.count() >= SELL_SACKS_CAP ? 0 : sacks.get(item).count());
		changes++;
	}

	private void soldOut(SellSacks lore) {
		sellSacks = SOLD_OUT;
		atLore.clear();
		atLore.putAll(sackCounts());
		for (SackText.SellLine line : lore.lines()) {
			if (line.count() >= SELL_SACKS_CAP) atLore.computeIfPresent(line.item(), (item, count) -> Math.min(count, line.count()));
		}
	}

	private void settle(String item) {
		for (Sale sale : List.copyOf(unsure)) {
			if (!sale.item().equals(item)) continue;
			unsure.remove(sale);
			soldFromSacks(sale);
		}
	}

	public void offer(SackText.Offer offer) {
		switch (offer.change()) {
			case SETUP -> {
				offers = plus(offers, offer.item(), offer.count());
				inventory = plus(inventory, offer.item(), -offer.count());
				round = Round.SELLING;
			}
			case FILLED -> toClaim |= offers.containsKey(offer.item());
			case CLAIMED -> {
				offers = plus(offers, offer.item(), -offer.count());
				toClaim = false;
			}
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

	public void toClaim(boolean claim) {
		if (claim == toClaim) return;
		toClaim = claim;
		changes++;
	}

	public boolean toClaim() {
		return toClaim;
	}

	public Round round() {
		return round;
	}

	private SackText.SellLine lineOf(String item, long count) {
		SellSacks lore = soldFrom != null ? soldFrom : sellSacks;
		if (lore == null) return null;
		for (SackText.SellLine line : lore.lines()) if (line.item().equals(item) && line.count() == count) return line;
		return null;
	}

	// gems you're crafting up: the plan finishes them, also when the last few aren't worth starting for
	public Set<String> started() {
		return Set.copyOf(crafted.keySet());
	}

	public boolean profile(String id) {
		boolean switched = profile != null && !profile.equals(id);
		profile = id;
		if (switched) clear();
		return switched;
	}

	Map<String, Count> readSince(long at) {
		Map<String, Count> out = new HashMap<>(sacks);
		out.values().removeIf(count -> count.at() < at);
		return out;
	}

	// what came in after this moment. a message that's partly about the time before it can be another profile's
	Map<String, Long> gainedSince(long at) {
		Map<String, Long> out = new HashMap<>();
		for (Gain gain : gains) if (gain.from() >= at) out.merge(gain.item(), gain.delta(), Long::sum);
		return out;
	}

	void seen(Map<String, Count> counts, Map<String, Long> gained) {
		gained.forEach((item, delta) -> {
			if (!counts.containsKey(item)) unseen.merge(item, delta, Long::sum);
		});
		sacks.putAll(counts);
		counts.forEach((item, count) -> {
			if (count.source() == Source.GEM_SACK) gemSackItems.add(item);
		});
		atLore.putAll(sackCounts());
		changes++;
	}

	public String profile() {
		return profile;
	}

	public Saved saved() {
		return new Saved(profile, Map.copyOf(sacks), Set.copyOf(gemSackItems), Map.copyOf(ignored), offers);
	}

	public void restore(Saved saved) {
		Map<String, Count> counts = withUnseen(saved.sacks());
		clear();
		profile = saved.profile();
		sacks.putAll(counts);
		gemSackItems.addAll(saved.gemSack());
		ignored.putAll(saved.ignored());
		offers = Map.copyOf(saved.offers());
	}

	private Map<String, Count> withUnseen(Map<String, Count> saved) {
		Map<String, Count> out = new HashMap<>(saved);
		unseen.forEach((item, delta) -> out.computeIfPresent(item,
				(i, was) -> was.plus(delta)));
		unseen.clear();
		return out;
	}

	public void fill(Saved saved) {
		boolean shortOfOrders = sellSacks != null && sellSacks.shortOfOrders();
		withUnseen(saved.sacks()).forEach((item, old) -> sacks.merge(item, old, (now, was) -> {
			boolean floor = now.atLeast() || shortOfOrders && !now.exact() && was.exact();
			return floor && was.count() > now.count() ? was : now;
		}));
		atLore.clear();
		atLore.putAll(sackCounts());
		gemSackItems.addAll(saved.gemSack());
		saved.ignored().forEach(ignored::putIfAbsent);
		if (offers.isEmpty()) offers = Map.copyOf(saved.offers());
		changes++;
	}

	public void clear() {
		sacks.clear();
		ignored.clear();
		gemSackItems.clear();
		pending.clear();
		told.clear();
		unsure.clear();
		dropped.clear();
		unseen.clear();
		crafted.clear();
		atLore.clear();
		inventory = Map.of();
		offers = Map.of();
		sellSacks = null;
		soldFrom = null;
		sellSacksAt = 0;
		round = Round.NONE;
		toClaim = false;
		changes++;
	}

	private static Map<String, Long> plus(Map<String, Long> counts, String item, long delta) {
		Map<String, Long> out = new HashMap<>(counts);
		long now = Math.max(0, out.getOrDefault(item, 0L) + delta);
		if (now == 0) out.remove(item);
		else out.put(item, now);
		return Map.copyOf(out);
	}

	public void inventory(Map<String, Long> counts, long now) {
		inventory(counts, Set.of(), now);
	}

	// fromSack = the items of a sack that was open since the last time, its screen doesn't say how many are in it
	public void inventory(Map<String, Long> counts, Set<String> fromSack, long now) {
		told.removeIf(out -> now - out.at() > TOLD_MS);
		for (String item : fromSack) takenOut(item, counts.getOrDefault(item, 0L) - inventory(item), now);
		for (Map.Entry<String, Long> was : inventory.entrySet()) {
			long fell = was.getValue() - counts.getOrDefault(was.getKey(), 0L);
			if (fell > 0) dropped.put(was.getKey(), new Sale(was.getKey(), fell, now));
		}
		for (Sale sale : List.copyOf(unsure)) {
			Sale drop = dropped.get(sale.item());
			boolean fromInventory = drop != null && drop.at() >= sale.at() && drop.count() >= sale.count();
			if (!fromInventory && now - sale.at() < SURE_MS) continue;
			unsure.remove(sale);
			if (fromInventory) dropped.remove(sale.item());
			else soldFromSacks(sale);
		}
		if (crafted.entrySet().removeIf(craft -> !counts.containsKey(craft.getKey()) && now - craft.getValue() > STARTED_MS)) changes++;
		if (counts.equals(inventory)) return;
		inventory = Map.copyOf(counts);
		changes++;
	}

	private void takenOut(String item, long count, long now) {
		long left = count;
		for (Sale out : told) if (out.item().equals(item)) left -= out.count();
		Count sack = sacks.get(item);
		if (left <= 0 || sack == null) return;
		sacks.put(item, sack.plus(-left));
		pending.add(new Pending(item, -left, now));
	}

	public void ignored(String item, boolean ignore) {
		if (!Boolean.valueOf(ignore).equals(ignored.put(item, ignore))) changes++;
	}

	public int changes() {
		return changes;
	}

	public boolean counted() {
		boolean sackSeen = false;
		for (Map.Entry<String, Count> count : sacks.entrySet()) {
			if (count.getValue().atLeast() && gemSackItems.contains(count.getKey())) return false;
			sackSeen |= count.getValue().source() == Source.GEM_SACK;
		}
		return sackSeen || noGems();
	}

	// a player without a Gemstones Sack can't open one
	private boolean noGems() {
		return sellSacks != null && sacks.keySet().stream().allMatch(item -> TierGroup.of(item) == null)
				&& sellSacks.lines().stream().allMatch(line -> TierGroup.of(line.item()) == null);
	}

	public Count sack(String item) {
		return sacks.get(item);
	}

	public Map<String, Count> sacks() {
		return Map.copyOf(sacks);
	}

	public Map<String, Long> inventory() {
		return inventory;
	}

	public Map<String, Long> sackCounts() {
		Map<String, Long> all = new HashMap<>();
		sacks.forEach((item, count) -> all.put(item, count.count()));
		return Map.copyOf(all);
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
		return held().getOrDefault(item, 0L);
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

	public Map<String, Long> atLore() {
		return Map.copyOf(atLore);
	}
}
