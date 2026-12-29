package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Matcher;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ItemRules.Sell;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.SackText.SellLine;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.settings.MoneySettings;

public final class SellPlan {
	public static final int FLAWLESS = 3;
	public static final long FRESH = 5 * 60_000L;
	static final double OFFER_UNDERCUT = 0.1;
	private static final double HOURS_A_WEEK = 7 * 24;
	private static final double FULL_INVENTORY = 36 * SellAdvice.STACK;

	public enum Way {
		SACKS, INSTA, NPC, OFFER
	}

	public record Ways(boolean npc, boolean offer, double offerHours, double minGain, boolean bazaar, boolean insta) {
		public Ways(boolean npc, boolean offer, double offerHours, double minGain) {
			this(npc, offer, offerHours, minGain, true);
		}

		public Ways(boolean npc, boolean offer, double offerHours, double minGain, boolean bazaar) {
			this(npc, offer, offerHours, minGain, bazaar, bazaar);
		}

		public static Ways ironman(double minGain) {
			return new Ways(true, false, 0, minGain, false);
		}

		public static Ways of(MoneySettings money) {
			if (money.isIronman()) return ironman(money.minGain());
			return new Ways(money.npcOn(), money.offerOn(), money.offersWithin().hours(), money.minGain());
		}

		Ways anyGain() {
			return new Ways(npc, offer, offerHours, 0, bazaar, insta);
		}

		public Ways with(Sell rule) {
			if (rule == null || !bazaar) return this;
			return switch (rule) {
				case INSTA_SELL -> new Ways(false, false, offerHours, minGain, true);
				case SELL_OFFER -> new Ways(false, true, offerHours, minGain, true);
				case BEST -> new Ways(true, false, offerHours, minGain, true);
				case NPC -> new Ways(true, false, offerHours, minGain, true, false);
				case NPC_AND_OFFER -> new Ways(true, true, offerHours, minGain, true);
			};
		}
	}

	public record Market(Function<String, OrderBook> orders, Function<String, Double> npc, Function<String, Double> weekly, Function<String, String> ids) {
		public static Market of(PriceBook book, Map<String, Double> weekly) {
			return of(book, weekly, ItemIds.bundled(Map.of()));
		}

		public static Market of(PriceBook book, Map<String, Double> weekly, ItemIds ids) {
			return new Market(book::orders, book::npc, weekly::get, ids::id);
		}

		public static Market of(PriceBook book, ItemIds ids) {
			return new Market(book::orders, book::npc, book::weekly, ids::id);
		}
	}

	public record Craft(String item, long count) {
	}

	public record Option(Way way, int tier, String item, long count, double coins, double rest, Map<String, Long> left, List<Craft> crafts, Double hours,
			boolean slow) {
	}

	public record Row(String gem, Map<String, Long> held, double baseline, Option best, List<Option> options, double inInventory, double inventoryGain,
			boolean npcOnly) {
		public double gain() {
			return best.coins() - baseline;
		}

		public boolean flawless() {
			return best.tier() == FLAWLESS && best.way() != Way.SACKS;
		}

		public boolean tiered() {
			return !held.containsKey(gem);
		}

		public boolean leavesSacks() {
			return flawless() || best.way() == Way.NPC || best.way() == Way.OFFER;
		}

		public long toCraft() {
			return flawless() ? Math.max(0, best.count() - held.getOrDefault(best.item(), 0L)) : 0;
		}
	}

	public record Plan(List<Row> rows, List<Row> all, double sacks, double inventory, boolean loreSeen) {
		public double gain() {
			return rows.stream().mapToDouble(Row::gain).sum();
		}

		public double total() {
			return sacks + inventory + gain();
		}

		public double sacksAfter() {
			double after = sacks;
			for (Row row : rows) after += row.leavesSacks() ? row.best().rest() - (row.baseline() - row.inInventory()) : row.best().coins() - row.baseline();
			return after;
		}

		public boolean soldOut() {
			return loreSeen && rows.isEmpty() && Math.round(total()) <= 0;
		}
	}

	private final TextPatterns patterns;
	private final Ladder ladder = Ladder.gem();

	public SellPlan(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public static double tax(SellSacks lore, double setting) {
		Double own = lore == null ? null : lore.tax();
		return own != null ? own : setting;
	}

	public static boolean fresh(long loreAt, long pricesAt) {
		return loreAt > 0 && pricesAt > 0 && Math.abs(loreAt - pricesAt) <= FRESH;
	}

	public Plan plan(Map<String, Long> held, SellSacks lore, boolean fresh, Market market, double tax, Ways ways, ItemRules rules) {
		return plan(held, Map.of(), Set.of(), lore, held, fresh, market, tax, ways, rules);
	}

	public Plan plan(Map<String, Long> sacks, Map<String, Long> inventory, Set<String> started, SellSacks lore, Map<String, Long> atLore, boolean fresh,
			Market market, double tax, Ways ways, ItemRules rules) {
		Map<String, long[][]> gems = new TreeMap<>();
		count(gems, sacks, 0);
		count(gems, inventory, 1);
		Map<String, SellLine> lines = new LinkedHashMap<>();
		if (lore != null) for (SellLine line : lore.lines()) lines.put(line.item(), line);
		List<Row> all = new ArrayList<>();
		List<Row> crafted = new ArrayList<>();
		double inSacks = lore == null ? 0 : sacksNow(lore, lines, atLore, sacks, fresh, market, tax);
		double inInventory = 0;
		for (Map.Entry<String, long[][]> entry : gems.entrySet()) {
			String gem = entry.getKey();
			long[][] counts = entry.getValue();
			Ways own = ways.with(rules.sell(null, ItemRules.gem(gem)));
			boolean going = started.contains(ladder.name(FLAWLESS, gem));
			Row row = row(gem, counts[0], counts[1], lines, fresh, market, tax, going ? own.anyGain() : own);
			if (row == null) continue;
			all.add(row);
			if (going) crafted.add(row);
			inInventory += row.inInventory();
			if (lore == null) inSacks += row.baseline() - row.inInventory();
		}
		Map<String, Long> held = new LinkedHashMap<>(sacks);
		inventory.forEach((item, count) -> held.merge(item, count, Long::sum));
		for (SellLine line : lines.values()) {
			if (patterns.matches("gem.any_tier", line.item()) || line.count() <= 0) continue;
			String id = market.ids().apply(line.item());
			if (id == null) continue;
			Ways own = ways.with(rules.sell(null, id));
			Row row = other(line, held.getOrDefault(line.item(), line.count()), id, fresh, market, tax, own);
			if (row == null) continue;
			all.add(row);
			inSacks += row.baseline() - line.coins() * tax;
		}
		all.sort(Comparator.comparingDouble(Row::gain).reversed());
		List<Row> shown = all.stream().filter(row -> row.best().way() != Way.SACKS && (row.gain() >= ways.minGain() || crafted.contains(row))).toList();
		return new Plan(shown, List.copyOf(all), inSacks, inInventory, lore != null);
	}

	private double sacksNow(SellSacks lore, Map<String, SellLine> lines, Map<String, Long> atLore, Map<String, Long> sacks, boolean fresh, Market market,
			double tax) {
		double coins = lore.earn();
		for (Map.Entry<String, Long> then : atLore.entrySet()) {
			String item = then.getKey();
			Matcher m = patterns.match("gem.any_tier", item);
			Integer tier = m == null ? null : ladder.anyTier(item, m.group("gem"));
			if (tier == null) continue;
			String id = id(m.group("gem"), tier);
			SellLine line = lines.get(item);
			Double before = line == null ? baseline(id, then.getValue(), null, fresh, market, tax) : Double.valueOf(line.coins() * tax);
			Double after = baseline(id, sacks.getOrDefault(item, 0L), line, fresh, market, tax);
			if (before != null && after != null) coins += after - before;
		}
		return coins;
	}

	private void count(Map<String, long[][]> gems, Map<String, Long> items, int where) {
		for (Map.Entry<String, Long> item : items.entrySet()) {
			Matcher m = patterns.match("gem.any_tier", item.getKey());
			if (m == null || item.getValue() <= 0) continue;
			String gem = m.group("gem");
			Integer tier = ladder.anyTier(item.getKey(), gem);
			if (tier == null) continue;
			gems.computeIfAbsent(gem, g -> new long[2][ladder.tiers()])[where][tier] += item.getValue();
		}
	}

	private Row row(String gem, long[] sacks, long[] inventory, Map<String, SellLine> lines, boolean fresh, Market market, double tax, Ways ways) {
		int low = -1, high = -1;
		Map<String, Long> held = new LinkedHashMap<>();
		long[] counts = new long[sacks.length];
		double baseline = 0;
		double inInventory = 0;
		for (int t = 0; t < counts.length; t++) {
			if (sacks[t] + inventory[t] == 0) continue;
			Double coins = tierBaseline(gem, t, sacks[t], lines.get(ladder.name(t, gem)), fresh, market, tax, ways.bazaar());
			Double after = inventoryBaseline(gem, t, sacks[t], inventory[t], market, tax, ways.bazaar());
			// no price for this tier, the others can still be sold
			if (coins == null || after == null) continue;
			counts[t] = sacks[t] + inventory[t];
			if (low < 0) low = t;
			high = t;
			held.put(ladder.name(t, gem), counts[t]);
			baseline += coins + after;
			inInventory += after;
		}
		if (low < 0) return null;
		List<Option> options = new ArrayList<>();
		options.add(new Option(Way.SACKS, -1, null, 0, baseline, baseline, Map.of(), List.of(), null, false));
		for (int t = high; t < counts.length; t++) options(options, gem, counts, t, t > low, market, tax, ways);
		Option best = best(options, ways.minGain());
		return new Row(gem, Map.copyOf(held), baseline, best, List.copyOf(options), inInventory, inventoryGain(gem, sacks, inventory, best, baseline, market, tax, ways),
				ways.bazaar() && !ways.insta());
	}

	// what the inventory still gains when the sacks are sold first
	private double inventoryGain(String gem, long[] sacks, long[] inventory, Option best, double baseline, Market market, double tax, Ways ways) {
		if (Arrays.stream(inventory).sum() == 0) return 0;
		if (Arrays.stream(sacks).sum() == 0) return best.coins() - baseline;
		Row alone = row(gem, new long[sacks.length], inventory, Map.of(), false, market, tax, ways.anyGain());
		return alone == null ? 0 : alone.gain();
	}

	// every way to sell the gem once it's crafted up to this tier
	private void options(List<Option> options, String gem, long[] counts, int tier, boolean crafted, Market market, double tax, Ways ways) {
		Target target = target(gem, counts, tier, Long.MAX_VALUE);
		if (target.count() == 0) return;
		Double rest = rest(gem, target.left(), market, tax, ways.bazaar());
		if (rest == null) return;
		String item = ladder.name(tier, gem);
		String id = id(gem, tier);
		OrderBook book = market.orders().apply(id);
		if (ways.insta() && crafted && book != null) {
			Target bought = target.count() <= book.buyers() ? target : target(gem, counts, tier, book.buyers());
			Double left = rest(gem, bought.left(), market, tax, ways.bazaar());
			boolean crafts = bought == target || bought.count() > counts[tier];
			if (crafts && left != null) options.add(option(Way.INSTA, tier, item, bought, book.walk(bought.count()) * tax + left, left));
		}
		if (tier != FLAWLESS) return;
		Double npc = market.npc().apply(id);
		if (ways.npc() && npc != null) options.add(option(Way.NPC, tier, item, target, target.count() * npc + rest, rest));
		if (!ways.bazaar() || !ways.offer()) return;
		Double weekly = market.weekly().apply(id);
		if (book == null || book.offer() == null || weekly == null || weekly <= 0) return;
		double hours = target.count() / (weekly / HOURS_A_WEEK);
		double coins = target.count() * (book.offer() - OFFER_UNDERCUT) * tax + rest;
		options.add(new Option(Way.OFFER, tier, item, target.count(), coins, rest, target.left(), target.crafts(), hours, hours > ways.offerHours()));
	}

	private Row other(SellLine line, long count, String id, boolean fresh, Market market, double tax, Ways ways) {
		if (!ways.bazaar() || !ways.npc()) return null;
		Double npc = market.npc().apply(id);
		Double baseline = baseline(id, count, line, fresh, market, tax);
		if (npc == null || baseline == null) return null;
		List<Option> options = new ArrayList<>();
		options.add(new Option(Way.SACKS, -1, null, 0, baseline, baseline, Map.of(), List.of(), null, false));
		options.add(new Option(Way.NPC, -1, line.item(), count, count * npc, 0, Map.of(), List.of(), null, false));
		double trips = Math.ceil(count / FULL_INVENTORY);
		return new Row(line.item(), Map.of(line.item(), count), baseline, best(options, ways.minGain() * trips), List.copyOf(options), 0, 0, !ways.insta());
	}

	private static Option best(List<Option> options, double minGain) {
		Option best = options.getFirst();
		for (Option option : options) if (!option.slow() && option.coins() > best.coins()) best = option;
		for (Way way : Way.values()) {
			if (way == best.way()) break;
			Option top = null;
			for (Option option : options) if (!option.slow() && option.way() == way && (top == null || option.coins() > top.coins())) top = option;
			boolean worthIt = way == Way.SACKS || top != null && top.coins() - options.getFirst().coins() >= minGain;
			if (top != null && worthIt && best.coins() - top.coins() < minGain) return top;
		}
		return best;
	}

	private static Option option(Way way, int tier, String item, Target target, double coins, double rest) {
		return new Option(way, tier, item, target.count(), coins, rest, target.left(), target.crafts(), null, false);
	}

	private record Target(long count, Map<String, Long> left, List<Craft> crafts) {
	}

	// most = how many of the last tier are worth having, the rest stays uncrafted
	private Target target(String gem, long[] counts, int tier, long most) {
		Map<String, Long> left = new LinkedHashMap<>();
		List<Craft> crafts = new ArrayList<>();
		long carry = 0;
		for (int t = 0; t < tier; t++) {
			long have = counts[t] + carry;
			long per = ladder.base(t + 1) / ladder.base(t);
			carry = have / per;
			if (t == tier - 1) carry = Math.min(carry, Math.max(0, most - counts[tier]));
			long over = have - carry * per;
			if (over > 0) left.put(ladder.name(t, gem), over);
			if (carry > 0) crafts.add(new Craft(ladder.name(t + 1, gem), carry));
		}
		return new Target(counts[tier] + carry, left, List.copyOf(crafts));
	}

	private Double rest(String gem, Map<String, Long> left, Market market, double tax, boolean bazaar) {
		double coins = 0;
		for (Map.Entry<String, Long> item : left.entrySet()) {
			Integer tier = ladder.anyTier(item.getKey(), gem);
			Double tierCoins = tierBaseline(gem, tier, item.getValue(), null, false, market, tax, bazaar);
			if (tierCoins == null) return null;
			coins += tierCoins;
		}
		return coins;
	}

	private Double tierBaseline(String gem, int tier, long count, SellLine line, boolean fresh, Market market, double tax, boolean bazaar) {
		if (count <= 0) return 0.0;
		String id = id(gem, tier);
		if (!bazaar) {
			Double npc = market.npc().apply(id);
			return npc == null ? null : count * npc;
		}
		return baseline(id, count, line, fresh, market, tax);
	}

	private Double inventoryBaseline(String gem, int tier, long inSacks, long count, Market market, double tax, boolean bazaar) {
		if (count <= 0) return 0.0;
		String id = id(gem, tier);
		if (!bazaar) {
			Double npc = market.npc().apply(id);
			return npc == null ? null : count * npc;
		}
		OrderBook book = market.orders().apply(id);
		Double all = book == null ? null : book.walk(inSacks + count);
		Double before = book == null ? null : book.walk(inSacks);
		return all == null || before == null ? null : (all - before) * tax;
	}

	private static Double baseline(String id, long count, SellLine line, boolean fresh, Market market, double tax) {
		if (count <= 0) return 0.0;
		OrderBook book = market.orders().apply(id);
		if (fresh && line != null && line.count() > 0) {
			if (count == line.count()) return line.coins() * tax;
			Double all = book == null ? null : book.walk(count);
			Double shown = book == null ? null : book.walk(line.count());
			if (all == null || shown == null) return count > line.count() ? null : line.coins() * count / line.count() * tax;
			return Math.max(0, line.coins() + all - shown) * tax;
		}
		Double walk = book == null ? null : book.walk(count);
		return walk == null ? null : walk * tax;
	}

	private String id(String gem, int tier) {
		String word = ladder.name(tier, gem).split(" ")[0];
		return (word + "_" + gem + "_GEM").toUpperCase(Locale.ROOT);
	}
}
