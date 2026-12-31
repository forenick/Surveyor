package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ItemRules.Sell;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.SackText.SellLine;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.TierGroup.Material;
import dev.skysurveyor.sell.TierGroup.Part;
import dev.skysurveyor.settings.MoneySettings;

public final class SellPlan {
	public static final long FRESH = 5 * 60_000L;
	static final double OFFER_UNDERCUT = 0.1;
	private static final double HOURS_A_WEEK = 7 * 24;
	private static final double INVENTORY = 36;
	// how long selling a gem takes, measured over real rounds: its menus, one Supercraft, one sale to an NPC
	private static final double PAGES_SECONDS = 8;
	private static final double CRAFT_SECONDS = 0.15;
	private static final double NPC_SECONDS = 0.25;
	// unconfirmed: the menus of one sell offer
	private static final double OFFER_SECONDS = 8;
	// a guess for players the calculator has no numbers of yet
	private static final double COINS_A_SECOND = 10_000;

	public enum Way {
		SACKS, INSTA, NPC, OFFER
	}

	public record Ways(boolean npc, boolean offer, double offerHours, double second, boolean bazaar, boolean insta) {
		public Ways(boolean npc, boolean offer, double offerHours, double second) {
			this(npc, offer, offerHours, second, true);
		}

		public Ways(boolean npc, boolean offer, double offerHours, double second, boolean bazaar) {
			this(npc, offer, offerHours, second, bazaar, bazaar);
		}

		public static Ways ironman(double second) {
			return new Ways(true, false, 0, second, false);
		}

		// second = the coins you'd mine in it, null = not known yet
		public static Ways of(MoneySettings money, Double second) {
			double each = second == null ? COINS_A_SECOND : Math.max(0, second);
			if (money.isIronman()) return ironman(each);
			return new Ways(money.npcOn(), money.offerOn(), money.offersWithin().hours(), each);
		}

		Ways noTime() {
			return new Ways(npc, offer, offerHours, 0, bazaar, insta);
		}

		boolean npcOnly() {
			return bazaar && !insta;
		}

		public Ways with(Sell rule) {
			if (rule == null || !bazaar) return this;
			return new Ways(rule.npc(), rule.offer(), offerHours, second, true, rule != Sell.NPC);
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

		// the prices are minutes old, a buyer you sold to since is still in them
		public Market without(Map<String, Long> sold) {
			if (sold.isEmpty()) return this;
			Map<String, Long> gone = new HashMap<>();
			sold.forEach((item, count) -> {
				String id = TierGroup.of(item) != null ? SellAdvice.id(item) : ids.apply(item);
				if (id != null) gone.merge(id, count, Long::sum);
			});
			return new Market(id -> {
				OrderBook book = orders.apply(id);
				return book == null || !gone.containsKey(id) ? book : book.without(gone.get(id));
			}, npc, weekly, ids);
		}
	}

	private record Prices(Map<String, SellLine> lines, boolean fresh, Market market, double tax) {
	}

	public record Craft(String item, long count) {
	}

	public record Option(Way way, int tier, String item, long count, double coins, double rest, Map<String, Long> left, List<Craft> crafts, Double hours,
			boolean slow) {
		static Option keep(double coins) {
			return new Option(Way.SACKS, -1, null, 0, coins, coins, Map.of(), List.of(), null, false);
		}
	}

	// material null = an item with no tiers
	public record Row(String gem, Material material, Map<String, Long> held, double baseline, Option best, List<Option> options, double inInventory, double inventoryGain,
			boolean npcOnly) {
		public double gain() {
			return best.coins() - baseline;
		}

		public boolean flawless() {
			return tiered() && best.tier() == material.group().top() && best.way() != Way.SACKS;
		}

		public boolean tiered() {
			return material != null;
		}

		public boolean leavesSacks() {
			return flawless() || best.way() == Way.NPC || best.way() == Way.OFFER;
		}

		// each = what the open sell offer asks, the plan's own price can be minutes old
		public boolean offerPays(double each, double tax) {
			if (best.way() != Way.OFFER) return true;
			double coins = best.count() * each * tax + best.rest();
			return options.stream().allMatch(option -> option.way() == Way.OFFER || option.coins() <= coins);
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
		Map<Material, long[][]> gems = new TreeMap<>(Comparator.comparing(Material::name));
		count(gems, sacks, 0);
		count(gems, inventory, 1);
		Map<String, SellLine> lines = new LinkedHashMap<>();
		// 0x with some in the sack = nobody buys it, 0x without any says nothing
		if (lore != null) for (SellLine line : lore.lines()) if (line.count() > 0 || atLore.getOrDefault(line.item(), 0L) > 0) lines.put(line.item(), line);
		Prices prices = new Prices(lines, fresh, market, tax);
		List<Row> all = new ArrayList<>();
		double inSacks = lore == null ? 0 : sacksNow(lore, atLore, sacks, prices);
		double inInventory = 0;
		for (Map.Entry<Material, long[][]> entry : gems.entrySet()) {
			Material gem = entry.getKey();
			long[][] counts = entry.getValue();
			Ways own = ways.with(rules.sell(null, gem.rule()));
			boolean going = started.contains(gem.item(gem.group().top()));
			Row row = row(gem, counts[0], counts[1], prices, going ? own.noTime() : own);
			if (row == null) continue;
			all.add(row);
			inInventory += row.inInventory();
			if (lore == null) inSacks += row.baseline() - row.inInventory();
		}
		Map<String, Long> held = new LinkedHashMap<>(sacks);
		inventory.forEach((item, count) -> held.merge(item, count, Long::sum));
		for (SellLine line : lines.values()) {
			if (TierGroup.of(line.item()) != null || line.count() <= 0) continue;
			String id = market.ids().apply(line.item());
			if (id == null) continue;
			Ways own = ways.with(rules.sell(null, id));
			Row row = other(line, held.getOrDefault(line.item(), line.count()), id, prices, own);
			if (row == null) continue;
			all.add(row);
			inSacks += row.baseline() - line.coins() * tax;
		}
		all.sort(Comparator.comparingDouble(Row::gain).reversed());
		List<Row> shown = all.stream().filter(row -> row.best().way() != Way.SACKS).toList();
		return new Plan(shown, List.copyOf(all), inSacks, inInventory, lore != null);
	}

	private double sacksNow(SellSacks lore, Map<String, Long> atLore, Map<String, Long> sacks, Prices prices) {
		double coins = lore.earn();
		for (Map.Entry<String, Long> then : atLore.entrySet()) {
			String item = then.getKey();
			Part part = TierGroup.of(item);
			if (part == null || !part.crafts()) continue;
			String id = part.id();
			SellLine line = prices.lines().get(item);
			Double before = line == null ? baseline(id, then.getValue(), null, prices) : Double.valueOf(line.coins() * prices.tax());
			Double after = baseline(id, sacks.getOrDefault(item, 0L), line, prices);
			if (before != null && after != null) coins += after - before;
		}
		return coins;
	}

	private static void count(Map<Material, long[][]> gems, Map<String, Long> items, int where) {
		for (Map.Entry<String, Long> item : items.entrySet()) {
			Part part = TierGroup.of(item.getKey());
			if (part == null || !part.crafts() || item.getValue() <= 0) continue;
			gems.computeIfAbsent(part.of(), g -> new long[2][g.group().ladder().tiers()])[where][part.tier()] += item.getValue();
		}
	}

	private Row row(Material gem, long[] sacks, long[] inventory, Prices prices, Ways ways) {
		int low = -1, high = -1;
		Map<String, Long> held = new LinkedHashMap<>();
		long[] counts = new long[sacks.length];
		double baseline = 0;
		double inInventory = 0;
		for (int t = 0; t < counts.length; t++) {
			if (sacks[t] + inventory[t] == 0) continue;
			Double coins = tierBaseline(gem, t, sacks[t], prices, ways.bazaar());
			Double after = inventoryBaseline(gem, t, sacks[t], inventory[t], prices, ways);
			if (coins == null || after == null) {
				// no price for this tier, the others can still be sold and an NPC still buys a Flawless
				if (t != gem.group().top() || !ways.npc() || prices.market().npc().apply(gem.id(t)) == null) continue;
				coins = 0.0;
				after = 0.0;
			}
			counts[t] = sacks[t] + inventory[t];
			if (low < 0) low = t;
			high = t;
			held.put(gem.item(t), counts[t]);
			baseline += coins + after;
			inInventory += after;
		}
		if (low < 0) return null;
		List<Option> options = new ArrayList<>();
		options.add(Option.keep(baseline));
		for (int t = high; t < counts.length; t++) options(options, gem, counts, t, t > low, prices, ways);
		Option best = best(options, gem.group().top(), counts, ways.second());
		return new Row(gem.name(), gem, Map.copyOf(held), baseline, best, List.copyOf(options), inInventory, inventoryGain(gem, sacks, inventory, best, baseline, prices, ways),
				ways.npcOnly());
	}

	// what the inventory still gains when the sacks are sold first
	private double inventoryGain(Material gem, long[] sacks, long[] inventory, Option best, double baseline, Prices prices, Ways ways) {
		if (Arrays.stream(inventory).sum() == 0) return 0;
		if (Arrays.stream(sacks).sum() == 0) return best.coins() - baseline;
		Row alone = row(gem, new long[sacks.length], inventory, new Prices(Map.of(), false, prices.market(), prices.tax()), ways.noTime());
		return alone == null ? 0 : alone.gain();
	}

	// every way to sell the gem once it's crafted up to this tier
	private void options(List<Option> options, Material gem, long[] counts, int tier, boolean crafted, Prices prices, Ways ways) {
		Market market = prices.market();
		double tax = prices.tax();
		Target target = target(gem, counts, tier, Long.MAX_VALUE, false);
		if (target.count() == 0) return;
		Double rest = rest(gem, target.left(), prices, ways.bazaar());
		if (rest == null) return;
		String item = gem.item(tier);
		String id = gem.id(tier);
		OrderBook book = market.orders().apply(id);
		if (ways.insta() && crafted && book != null) {
			Option insta = insta(gem, counts, tier, book, prices, ways);
			if (insta != null) options.add(insta);
		}
		if (tier != gem.group().top()) return;
		Double npc = market.npc().apply(id);
		if (ways.npc() && npc != null) options.add(option(Way.NPC, tier, item, target, target.count() * npc + rest, rest));
		if (!ways.bazaar() || !ways.offer()) return;
		Double weekly = market.weekly().apply(id);
		if (book == null || book.offer() == null || weekly == null || weekly <= 0) return;
		double hours = target.count() / (weekly / HOURS_A_WEEK);
		double coins = target.count() * (book.offer() - OFFER_UNDERCUT) * tax + rest;
		options.add(new Option(Way.OFFER, tier, item, target.count(), coins, rest, target.left(), target.crafts(), hours, hours > ways.offerHours()));
	}

	// each order pays less than the one before it, so crafting can pay up to one of them and not further
	private Option insta(Material gem, long[] counts, int tier, OrderBook book, Prices prices, Ways ways) {
		Option best = null;
		int top = gem.group().top();
		for (long most : book.steps()) {
			for (boolean lean : new boolean[] { false, true }) {
				Target target = target(gem, counts, tier, most, lean);
				if (target.crafts().isEmpty()) continue;
				Double coins = tierBaseline(gem, tier, target.count(), prices, true);
				Double left = rest(gem, target.left(), prices, ways.bazaar());
				if (coins == null || left == null) continue;
				Option option = option(Way.INSTA, tier, gem.item(tier), target, coins + left, left);
				if (best == null || worth(option, top, counts, ways.second()) > worth(best, top, counts, ways.second())) best = option;
			}
		}
		return best;
	}

	private Row other(SellLine line, long count, String id, Prices prices, Ways ways) {
		if (!ways.bazaar() || !ways.npc()) return null;
		Double npc = prices.market().npc().apply(id);
		Double baseline = baseline(id, count, line, prices);
		if (npc == null || baseline == null) return null;
		List<Option> options = new ArrayList<>();
		options.add(Option.keep(baseline));
		options.add(new Option(Way.NPC, -1, line.item(), count, count * npc, 0, Map.of(), List.of(), null, false));
		double stacks = Math.ceil((double) count / SellAdvice.STACK);
		double seconds = PAGES_SECONDS * Math.ceil(stacks / INVENTORY) + NPC_SECONDS * stacks;
		Option best = options.getLast().coins() - seconds * ways.second() > baseline ? options.getLast() : options.getFirst();
		return new Row(line.item(), null, Map.of(line.item(), count), baseline, best, List.copyOf(options), 0, 0, !ways.insta());
	}

	private static Option best(List<Option> options, int top, long[] counts, double second) {
		Option best = options.getFirst();
		for (Option option : options) {
			if (!option.slow() && worth(option, top, counts, second) > worth(best, top, counts, second)) best = option;
		}
		return best;
	}

	private static double worth(Option option, int top, long[] counts, double second) {
		return option.coins() - seconds(option, top, counts) * second;
	}

	private static double seconds(Option option, int top, long[] counts) {
		if (option.way() == Way.SACKS) return 0;
		// the tiers under it are one Supercraft for all of them
		double crafts = option.tier() == top ? CRAFT_SECONDS * Math.max(0, option.count() - counts[top]) : 0;
		return PAGES_SECONDS + crafts + switch (option.way()) {
			case NPC -> NPC_SECONDS * option.count();
			case OFFER -> OFFER_SECONDS;
			default -> 0;
		};
	}

	private static Option option(Way way, int tier, String item, Target target, double coins, double rest) {
		return new Option(way, tier, item, target.count(), coins, rest, target.left(), target.crafts(), null, false);
	}

	private record Target(long count, Map<String, Long> left, List<Craft> crafts) {
	}

	// most = how many of the last tier are worth having, the rest stays uncrafted
	// lean = the tiers under it only go up as far as the last one needs
	private Target target(Material gem, long[] counts, int tier, long most, boolean lean) {
		Ladder ladder = gem.group().ladder();
		long[] made = new long[tier + 1];
		for (int t = 1; t <= tier; t++) made[t] = (counts[t - 1] + made[t - 1]) / per(ladder, t);
		made[tier] = Math.min(made[tier], Math.max(0, most - counts[tier]));
		for (int t = tier - 1; lean && t > 0; t--) made[t] = Math.min(made[t], Math.max(0, made[t + 1] * per(ladder, t + 1) - counts[t]));
		Map<String, Long> left = new LinkedHashMap<>();
		List<Craft> crafts = new ArrayList<>();
		for (int t = 0; t < tier; t++) {
			long over = counts[t] + made[t] - made[t + 1] * per(ladder, t + 1);
			if (over > 0) left.put(gem.item(t), over);
			if (made[t + 1] > 0) crafts.add(new Craft(gem.item(t + 1), made[t + 1]));
		}
		return new Target(counts[tier] + made[tier], left, List.copyOf(crafts));
	}

	private static long per(Ladder ladder, int tier) {
		return ladder.base(tier) / ladder.base(tier - 1);
	}

	private Double rest(Material gem, Map<String, Long> left, Prices prices, boolean bazaar) {
		double coins = 0;
		for (Map.Entry<String, Long> item : left.entrySet()) {
			Double tierCoins = tierBaseline(gem, TierGroup.of(item.getKey()).tier(), item.getValue(), prices, bazaar);
			if (tierCoins == null) return null;
			coins += tierCoins;
		}
		return coins;
	}

	private static Double toNpc(String id, long count, Market market) {
		Double npc = market.npc().apply(id);
		return npc == null ? null : count * npc;
	}

	private static Double tierBaseline(Material gem, int tier, long count, Prices prices, boolean bazaar) {
		if (count <= 0) return 0.0;
		String id = gem.id(tier);
		if (!bazaar) return toNpc(id, count, prices.market());
		return baseline(id, count, prices.lines().get(gem.item(tier)), prices);
	}

	private static Double inventoryBaseline(Material gem, int tier, long inSacks, long count, Prices prices, Ways ways) {
		if (count <= 0) return 0.0;
		String id = gem.id(tier);
		Double npc = toNpc(id, count, prices.market());
		if (!ways.bazaar() || ways.npcOnly() && npc != null) return npc;
		OrderBook book = prices.market().orders().apply(id);
		Double all = book == null ? null : book.walk(inSacks + count);
		Double before = book == null ? null : book.walk(inSacks);
		return all == null || before == null ? null : (all - before) * prices.tax();
	}

	private static Double baseline(String id, long count, SellLine line, Prices prices) {
		if (count <= 0) return 0.0;
		double tax = prices.tax();
		OrderBook book = prices.market().orders().apply(id);
		if (prices.fresh() && line != null) {
			if (line.count() == 0) return 0.0;
			if (count == line.count()) return line.coins() * tax;
			Double all = book == null ? null : book.walk(count);
			Double shown = book == null ? null : book.walk(line.count());
			if (all == null || shown == null) return count > line.count() ? null : line.coins() * count / line.count() * tax;
			// the lore is newer than the order book, so its price counts for a part of it too
			if (count < line.count() && shown > 0) return line.coins() * all / shown * tax;
			return Math.max(0, line.coins() + all - shown) * tax;
		}
		Double walk = book == null ? null : book.walk(count);
		return walk == null ? null : walk * tax;
	}
}
