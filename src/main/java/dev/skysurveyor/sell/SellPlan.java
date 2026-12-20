package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
	public static final int ROUGH = 0;
	public static final int FLAWLESS = 3;
	// unconfirmed
	public static final int FLAWLESS_PER_SLOT = 1;
	public static final long FRESH = 5 * 60_000L;
	static final double OFFER_UNDERCUT = 0.1;
	private static final double HOURS_A_WEEK = 7 * 24;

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
			if (money.isIronman()) return ironman(money.minGainUsed());
			return new Ways(money.npcOn(), money.offerOn(), money.offersWithinUsed().hours(), money.minGainUsed());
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

	public record Row(String gem, Map<String, Long> held, double baseline, Option best, List<Option> options, double inInventory) {
		public double gain() {
			return best.coins() - baseline;
		}

		public long heldFlawless() {
			return held.getOrDefault(Ladder.gem().name(FLAWLESS, gem), 0L);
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
			return flawless() ? Math.max(0, best.count() - heldFlawless()) : 0;
		}
	}

	public record Part(Row row, long craft, long sell) {
	}

	public record Round(List<Part> parts, long craft, long toCraft, Map<Way, Long> sells) {
	}

	public record Plan(List<Row> rows, List<Row> all, double sacks, double inventory) {
		public double gain() {
			return rows.stream().mapToDouble(Row::gain).sum();
		}

		public double total() {
			return sacks + inventory + gain();
		}

		public long flawless() {
			return rows.stream().filter(Row::flawless).mapToLong(row -> row.best().count()).sum();
		}

		public double sacksAfter() {
			double after = sacks;
			for (Row row : rows) after += row.leavesSacks() ? row.best().rest() - (row.baseline() - row.inInventory()) : row.best().coins() - row.baseline();
			return after;
		}

		public Round round(int freeSlots) {
			List<Round> rounds = rounds(freeSlots);
			return rounds.isEmpty() ? null : rounds.getFirst();
		}

		public List<Round> rounds(int freeSlots) {
			int room = freeSlots * FLAWLESS_PER_SLOT;
			List<Row> flawless = rows.stream().filter(Row::flawless).toList();
			long total = flawless.stream().mapToLong(Row::toCraft).sum();
			Map<Row, Long> crafted = new LinkedHashMap<>();
			Map<Row, Boolean> sold = new LinkedHashMap<>();
			List<Round> rounds = new ArrayList<>();
			while (true) {
				long free = room;
				List<Part> parts = new ArrayList<>();
				Map<Way, Long> sells = new EnumMap<>(Way.class);
				long craft = 0;
				for (Row row : flawless) {
					long done = crafted.getOrDefault(row, 0L);
					long craftNow = Math.min(row.toCraft() - done, Math.max(0, free));
					long sell = craftNow + (sold.containsKey(row) ? 0 : Math.min(row.heldFlawless(), row.best().count()));
					if (sell == 0) continue;
					free -= craftNow;
					crafted.put(row, done + craftNow);
					sold.put(row, true);
					craft += craftNow;
					parts.add(new Part(row, craftNow, sell));
					sells.merge(row.best().way(), sell, Long::sum);
				}
				if (parts.isEmpty()) break;
				rounds.add(new Round(List.copyOf(parts), craft, total, Map.copyOf(sells)));
				if (room <= 0) break;
			}
			return List.copyOf(rounds);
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
		return plan(held, Map.of(), lore, fresh, market, tax, ways, rules);
	}

	public Plan plan(Map<String, Long> sacks, Map<String, Long> inventory, SellSacks lore, boolean fresh, Market market, double tax, Ways ways, ItemRules rules) {
		Map<String, long[][]> gems = new TreeMap<>();
		count(gems, sacks, 0);
		count(gems, inventory, 1);
		Map<String, SellLine> lines = new LinkedHashMap<>();
		if (lore != null) for (SellLine line : lore.lines()) lines.put(line.item(), line);
		List<Row> all = new ArrayList<>();
		double inSacks = lore == null ? 0 : lore.earn();
		double inInventory = 0;
		for (Map.Entry<String, long[][]> entry : gems.entrySet()) {
			String gem = entry.getKey();
			long[][] counts = entry.getValue();
			Ways own = ways.with(rules == null ? null : rules.sell(null, ItemRules.gem(gem)));
			Row row = row(gem, counts[0], counts[1], lines, fresh, market, tax, own);
			if (row == null) continue;
			all.add(row);
			inInventory += row.inInventory();
			if (lore == null) inSacks += row.baseline() - row.inInventory();
			else for (int t = 0; t < counts[0].length; t++) {
				SellLine line = lines.get(ladder.name(t, gem));
				Double coins = line == null ? null : tierBaseline(gem, t, counts[0][t], line, fresh, market, tax, ways.bazaar());
				if (coins != null) inSacks += coins - line.coins() * tax;
			}
		}
		Map<String, Long> held = new LinkedHashMap<>(sacks);
		inventory.forEach((item, count) -> held.merge(item, count, Long::sum));
		for (SellLine line : lines.values()) {
			if (patterns.matches("gem.any_tier", line.item()) || line.count() <= 0) continue;
			String id = market.ids().apply(line.item());
			if (id == null) continue;
			Ways own = ways.with(rules == null ? null : rules.sell(null, id));
			Row row = other(line, held.getOrDefault(line.item(), line.count()), id, fresh, market, tax, own);
			if (row == null) continue;
			all.add(row);
			if (lore != null) inSacks += row.baseline() - line.coins() * tax;
		}
		all.sort(Comparator.comparingDouble(Row::gain).reversed());
		List<Row> shown = all.stream().filter(row -> row.best().way() != Way.SACKS && row.gain() >= ways.minGain()).toList();
		return new Plan(shown, List.copyOf(all), inSacks, inInventory);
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
			counts[t] = sacks[t] + inventory[t];
			if (counts[t] == 0) continue;
			if (low < 0) low = t;
			high = t;
			held.put(ladder.name(t, gem), counts[t]);
			Double coins = tierBaseline(gem, t, sacks[t], lines.get(ladder.name(t, gem)), fresh, market, tax, ways.bazaar());
			Double after = inventoryBaseline(gem, t, sacks[t], inventory[t], market, tax, ways.bazaar());
			if (coins == null || after == null) return null;
			baseline += coins + after;
			inInventory += after;
		}
		if (low < 0) return null;
		List<Option> options = new ArrayList<>();
		options.add(new Option(Way.SACKS, -1, null, 0, baseline, baseline, Map.of(), List.of(), null, false));
		for (int t = high; t < counts.length; t++) {
			Target target = target(gem, counts, t);
			if (target.count() == 0) continue;
			Double rest = rest(gem, target.left(), market, tax, ways.bazaar());
			if (rest == null) continue;
			String item = ladder.name(t, gem);
			String id = id(gem, t);
			if (ways.insta() && t > low) {
				OrderBook book = market.orders().apply(id);
				Double walk = book == null ? null : book.walk(target.count());
				if (walk != null) options.add(option(Way.INSTA, t, item, target, walk * tax + rest, rest));
			}
			if (t != FLAWLESS) continue;
			Double npc = market.npc().apply(id);
			if (ways.npc() && npc != null) options.add(option(Way.NPC, t, item, target, target.count() * npc + rest, rest));
			if (ways.bazaar() && ways.offer()) {
				OrderBook book = market.orders().apply(id);
				Double weekly = market.weekly().apply(id);
				if (book != null && book.offer() != null && weekly != null && weekly > 0) {
					double hours = target.count() / (weekly / HOURS_A_WEEK);
					double coins = target.count() * (book.offer() - OFFER_UNDERCUT) * tax + rest;
					options.add(new Option(Way.OFFER, t, item, target.count(), coins, rest, target.left(), target.crafts(), hours, hours > ways.offerHours()));
				}
			}
		}
		return new Row(gem, Map.copyOf(held), baseline, best(options, ways.minGain()), List.copyOf(options), inInventory);
	}

	private Row other(SellLine line, long count, String id, boolean fresh, Market market, double tax, Ways ways) {
		if (!ways.bazaar() || !ways.npc()) return null;
		Double npc = market.npc().apply(id);
		Double baseline = baseline(id, count, line, fresh, market, tax);
		if (npc == null || baseline == null) return null;
		List<Option> options = new ArrayList<>();
		options.add(new Option(Way.SACKS, -1, null, 0, baseline, baseline, Map.of(), List.of(), null, false));
		options.add(new Option(Way.NPC, -1, line.item(), count, count * npc, 0, Map.of(), List.of(), null, false));
		return new Row(line.item(), Map.of(line.item(), count), baseline, best(options, ways.minGain()), List.copyOf(options), 0);
	}

	private static Option best(List<Option> options, double minGain) {
		Option best = options.getFirst();
		for (Option option : options) if (!option.slow() && option.coins() > best.coins()) best = option;
		for (Way way : Way.values()) {
			if (way == best.way()) break;
			Option top = null;
			for (Option option : options) if (!option.slow() && option.way() == way && (top == null || option.coins() > top.coins())) top = option;
			if (top != null && best.coins() - top.coins() < minGain) return top;
		}
		return best;
	}

	private static Option option(Way way, int tier, String item, Target target, double coins, double rest) {
		return new Option(way, tier, item, target.count(), coins, rest, target.left(), target.crafts(), null, false);
	}

	private record Target(long count, Map<String, Long> left, List<Craft> crafts) {
	}

	private Target target(String gem, long[] counts, int tier) {
		Map<String, Long> left = new LinkedHashMap<>();
		List<Craft> crafts = new ArrayList<>();
		long carry = 0;
		for (int t = 0; t < tier; t++) {
			long have = counts[t] + carry;
			long per = ladder.base(t + 1) / ladder.base(t);
			carry = have / per;
			if (have % per > 0) left.put(ladder.name(t, gem), have % per);
			if (carry > 0) crafts.add(new Craft(ladder.name(t + 1, gem), carry));
		}
		return new Target(counts[tier] + carry, left, List.copyOf(crafts));
	}

	private Double rest(String gem, Map<String, Long> left, Market market, double tax, boolean bazaar) {
		double coins = 0;
		for (Map.Entry<String, Long> item : left.entrySet()) {
			Integer tier = ladder.anyTier(item.getKey(), gem);
			Double each = bazaar ? top(market, id(gem, tier)) : market.npc().apply(id(gem, tier));
			if (each == null) return null;
			coins += item.getValue() * each * (bazaar ? tax : 1);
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

	private static Double top(Market market, String id) {
		OrderBook book = market.orders().apply(id);
		return book == null ? null : book.top();
	}

	private String id(String gem, int tier) {
		String word = ladder.name(tier, gem).split(" ")[0];
		return (word + "_" + gem + "_GEM").toUpperCase(Locale.ROOT);
	}
}
