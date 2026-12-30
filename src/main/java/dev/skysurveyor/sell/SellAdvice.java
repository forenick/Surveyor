package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.sell.SackBook.Round;
import dev.skysurveyor.sell.SackText.SellLine;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SellPlan.Craft;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Option;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Row;
import dev.skysurveyor.sell.SellPlan.Way;
import dev.skysurveyor.sell.SellPlan.Ways;
import dev.skysurveyor.util.Format;

public final class SellAdvice {
	public enum Kind {
		OPEN_SACK, SUPERCRAFT, FREE_SLOTS, SELL_NPC, SELL_HERE, SELL_INVENTORY, SELL_OFFER, CRAFT_IN_SACKS, TAKE_OUT, SELL_SACKS, CLAIM, SELL_INSTANTLY, DONE
	}

	static final long STACK = 64;

	public record Step(Kind kind, long count, long of, String item) {
		public static Step of(Kind kind) {
			return new Step(kind, 0, 0, null);
		}

		public String text() {
			return switch (kind) {
				case OPEN_SACK -> "Open your Gemstones Sack";
				case SUPERCRAFT -> "Supercraft " + (count < of ? count + " of " + of : Coins.whole(count)) + " " + shortName(item);
				case FREE_SLOTS -> "Free inventory slots";
				case SELL_NPC -> "Sell " + Format.number(count) + " to an NPC";
				case SELL_HERE -> "Sell the " + count + " green here";
				case SELL_INVENTORY -> "Sell Inventory Now";
				case SELL_OFFER -> "Sell offer " + Format.number(count) + " " + shortName(item);
				case CRAFT_IN_SACKS -> "Supercraft " + Coins.whole(count) + " " + shortName(item);
				case TAKE_OUT -> "Take " + Format.number(count) + " " + item + " out of your sacks";
				case SELL_SACKS -> "Sell Sacks Now";
				case DONE -> "Nothing left to sell";
				case CLAIM -> item == null ? "Claim your sell offers" : "Claim the " + shortName(item) + " offer";
				case SELL_INSTANTLY -> "Sell " + Format.number(count) + " " + shortName(item) + " with Sell Instantly";
			};
		}

		public String shortText() {
			return switch (kind) {
				case SELL_OFFER -> "Offer " + Format.number(count) + " " + shortName(item);
				case CLAIM, SELL_INSTANTLY, SUPERCRAFT -> text().replace("Flawless ", "");
				case OPEN_SACK -> "Gemstones Sack";
				case TAKE_OUT -> "Take " + Format.number(count) + " " + item;
				default -> text();
			};
		}
	}

	public record Line(String text, boolean good) {
	}

	public record Shop(boolean sell, double more, String better) {
		public Shop(boolean sell, double more) {
			this(sell, more, "Bazaar pays");
		}

		public Line line() {
			return sell ? new Line("sell here", true) : new Line(better + " " + Coins.format(more) + " more", false);
		}
	}

	public record Recipe(Row row, String text, boolean edge) {
	}

	private SellAdvice() {
	}

	public static String shortName(String item) {
		return item.endsWith(" Gemstone") ? item.substring(0, item.length() - " Gemstone".length()) : item;
	}

	public static Step next(Plan plan, Function<String, Long> inventory, int freeSlots, boolean counted, Map<String, Long> offers, Predicate<String> ignored,
			Round round) {
		if (!counted) return Step.of(Kind.OPEN_SACK);
		Held held = new Held(inventory, ignored);
		for (Row row : plan.rows()) held.planned(row);
		for (Row row : plan.all()) if (row.tiered() && !plan.rows().contains(row)) held.unplanned(row);
		boolean craftOn = switch (round) {
			case CRAFTING -> true;
			case SELLING -> held.ready == 0;
			case NONE -> held.ready <= freeSlots;
		};
		if (held.toCraft > 0 && freeSlots > 0 && craftOn) return supercraft(craftFirst(plan, true, null), freeSlots);
		if (held.npc > 0) return new Step(Kind.SELL_NPC, held.npc, 0, null);
		// Sell Inventory Now would sell the offer gems too
		if (held.offer != null) return held.offer;
		if (held.insta > 0) return new Step(Kind.SELL_INVENTORY, held.insta, 0, null);
		if (held.instantly != null) return held.instantly;
		if (held.toCraft > 0) return new Step(Kind.FREE_SLOTS, held.toCraft, 0, null);
		Step sacks = inSacks(plan, inventory, freeSlots);
		if (sacks != null) return sacks;
		if (plan.rows().isEmpty() && !offers.isEmpty()) return claim(offers);
		return Step.of(plan.soldOut() ? Kind.DONE : Kind.SELL_SACKS);
	}

	private static Step supercraft(Row row, int freeSlots) {
		Craft first = row.best().crafts().getFirst();
		if (!TierGroup.top(first.item())) return new Step(Kind.SUPERCRAFT, first.count(), first.count(), first.item());
		return new Step(Kind.SUPERCRAFT, Math.min(freeSlots, row.toCraft()), row.toCraft(), first.item());
	}

	// page = the recipe that's open, its gem goes first
	static Row craftFirst(Plan plan, boolean flawless, String page) {
		TierGroup.Part open = page == null ? null : TierGroup.of(page);
		Row first = null;
		for (Row row : plan.rows()) {
			if (!row.tiered() || row.flawless() != flawless || row.best().crafts().isEmpty()) continue;
			if (flawless && row.toCraft() <= 0) continue;
			if (open != null && open.of().equals(row.material())) return row;
			if (first == null) first = row;
		}
		return first;
	}

	private static Step claim(Map<String, Long> offers) {
		if (offers.size() > 1) return new Step(Kind.CLAIM, offers.size(), 0, null);
		Map.Entry<String, Long> only = offers.entrySet().iterator().next();
		return new Step(Kind.CLAIM, only.getValue(), 0, only.getKey());
	}

	private static Step inSacks(Plan plan, Function<String, Long> inventory, int freeSlots) {
		for (Row row : plan.rows()) {
			if (row.flawless() || row.best().crafts().isEmpty()) continue;
			Craft first = row.best().crafts().getFirst();
			return new Step(Kind.CRAFT_IN_SACKS, first.count(), 0, first.item());
		}
		for (Row row : plan.rows()) {
			long left = row.best().count() - inventory.apply(row.gem());
			if (row.tiered() || row.best().way() != Way.NPC || left <= 0) continue;
			if (freeSlots == 0) return Step.of(Kind.FREE_SLOTS);
			return new Step(Kind.TAKE_OUT, Math.min(left, freeSlots * STACK), 0, row.gem());
		}
		return null;
	}

	// what the inventory holds, by the way it sells
	private static final class Held {
		private final Function<String, Long> inventory;
		private final Predicate<String> ignored;
		private long toCraft;
		private long ready;
		private long npc;
		private long insta;
		private Step offer;
		private Step instantly;

		Held(Function<String, Long> inventory, Predicate<String> ignored) {
			this.inventory = inventory;
			this.ignored = ignored;
		}

		void planned(Row row) {
			Option best = row.best();
			if (!row.tiered() && best.way() == Way.NPC) npc += Math.min(inventory.apply(row.gem()), best.count());
			if (!row.flawless()) return;
			toCraft += row.toCraft();
			long count = Math.min(inventory.apply(best.item()), best.count());
			ready += count;
			if (best.way() == Way.NPC) npc += count;
			else if (best.way() == Way.INSTA) insta(best.item(), count);
			else if (offer == null && count > 0) offer = new Step(Kind.SELL_OFFER, count, 0, best.item());
		}

		void unplanned(Row row) {
			for (String item : row.held().keySet()) {
				long count = inventory.apply(item);
				// nobody buys it, Sell Inventory Now would stay the next step for good
				if (!row.npcOnly() && row.inInventory() <= 0) continue;
				if (TierGroup.top(item)) ready += count;
				if (row.npcOnly()) npc += count;
				else insta(item, count);
			}
		}

		// Sell Inventory Now skips an item on Instasell Ignore, only its own page sells it
		private void insta(String item, long count) {
			if (!ignored.test(item)) insta += count;
			else if (instantly == null && count > 0) instantly = new Step(Kind.SELL_INSTANTLY, count, 0, item);
		}
	}

	public static double sacksLoss(Plan plan, Function<String, Long> inventory) {
		double lost = 0;
		for (Row row : plan.rows()) {
			long count = row.best().count();
			if (row.tiered()) lost += Math.max(0, row.gain() - row.inventoryGain());
			else if (count > 0) lost += row.gain() * Math.max(0, count - inventory.apply(row.gem())) / count;
		}
		return Math.max(0, lost);
	}

	public static Line sacksLine(Plan plan, Step next, Function<String, Long> inventory) {
		if (plan.rows().isEmpty()) return null;
		double lost = sacksLoss(plan, inventory);
		if (Math.round(lost) > 0) return new Line(Coins.format(lost) + " less if you click now", false);
		return next.kind() == Kind.SELL_SACKS ? new Line("last step", true) : null;
	}

	public static double inventoryLoss(SellSacks lore, double settingTax, Function<String, Double> npc, Predicate<String> npcFor) {
		if (lore == null) return 0;
		double tax = SellPlan.tax(lore, settingTax);
		double lost = 0;
		for (SellLine line : lore.lines()) {
			String id = topId(line.item());
			Double each = id == null || !npcFor.test(line.item()) ? null : npc.apply(id);
			if (each == null || line.count() == 0) continue;
			lost += Math.max(0, line.count() * each - line.coins() * tax);
		}
		return lost;
	}

	public static double instantlyLoss(SackText.Instantly page, double tax, Function<String, OrderBook> orders, Function<String, Double> npc, Predicate<String> npcFor) {
		if (page == null || page.count() <= 0 || !npcFor.test(page.item())) return 0;
		String id = topId(page.item());
		if (id == null) return 0;
		Double each = npc.apply(id);
		OrderBook book = orders.apply(id);
		Double earn = page.total() != null ? page.total() : book == null ? null : (Double) (book.walk(page.count()) * tax);
		if (each == null || earn == null) return 0;
		return Math.max(0, page.count() * each - earn);
	}

	public static Recipe recipe(Plan plan, String item, int freeSlots) {
		TierGroup.Part part = TierGroup.of(item);
		if (part == null) return null;
		Row row = null;
		for (Row r : plan.rows()) if (part.of().equals(r.material())) row = r;
		if (row == null || row.best().crafts().isEmpty()) return row == null ? null : new Recipe(row, null, false);
		List<String> parts = new ArrayList<>();
		String first = null;
		for (Craft craft : row.best().crafts()) {
			long count = craft.count();
			String tier = craft.item().split(" ")[0];
			if (row.flawless() && craft == row.best().crafts().getLast()) {
				count = row.toCraft();
				if (count <= 0) continue;
				long now = Math.min(count, freeSlots);
				if (now <= 0) {
					if (parts.isEmpty()) return new Recipe(row, Step.of(Kind.FREE_SLOTS).text(), false);
					break;
				}
				parts.add(now < count ? Format.number(now) + " of " + Format.number(count) + " " + tier : Format.number(count) + " " + tier);
			} else {
				parts.add(Format.number(count) + " " + tier);
			}
			if (first == null) first = craft.item();
		}
		if (parts.isEmpty()) return new Recipe(row, null, false);
		return new Recipe(row, "Supercraft " + String.join(", then ", parts), item.equals(first));
	}

	public static Shop shop(String item, long count, double tax, Market market, Ways ways) {
		if (count <= 0) return null;
		String id = market.ids().apply(item);
		if (id == null) id = id(item);
		Double npc = id == null ? null : market.npc().apply(id);
		if (!ways.bazaar()) return npc == null ? null : new Shop(true, count * npc);
		if (!ways.insta()) return npc == null ? null : new Shop(true, 0);
		OrderBook book = id == null ? null : market.orders().apply(id);
		if (npc == null || book == null) return null;
		double more = book.walk(count) * tax - count * npc;
		if (Math.round(more) > 0) return new Shop(false, more);
		return ways.npc() ? new Shop(true, -more) : null;
	}

	public static Shop shop(Plan plan, String item, long count, double tax, Market market, Ways ways) {
		Shop here = shop(item, count, tax, market, ways);
		TierGroup.Part part = TierGroup.of(item);
		if (part == null || !part.crafts()) return here;
		// one gem can pay more on the Bazaar while the round it belongs to doesn't, or have no Bazaar price at all
		if (here == null || !here.sell()) return plan.rows().stream().anyMatch(row -> row.best().way() == Way.NPC && item.equals(row.best().item())) ? new Shop(true, 0) : here;
		for (Row row : plan.rows()) {
			Option best = row.best();
			if (!row.held().containsKey(item) || best.count() == 0) continue;
			Ladder ladder = part.of().group().ladder();
			double each = (best.coins() - best.rest()) / best.count() * ladder.base(part.tier()) / ladder.base(best.tier());
			double more = count * (each - market.npc().apply(part.id()));
			if (Math.round(more) <= 0) return here;
			return new Shop(false, more, !item.equals(best.item()) ? "Crafting it up pays" : best.way() == Way.OFFER ? "Sell offer pays" : "Bazaar pays");
		}
		return here;
	}

	public static Ways ways(String item, Ways base, ItemRules rules, Market market) {
		TierGroup.Part part = TierGroup.of(item);
		String key = part != null ? part.of().rule() : market.ids().apply(item);
		return key == null ? base : base.with(rules.sell(null, key));
	}

	public static List<Tip> rowTip(Row row) {
		List<Tip> tip = new ArrayList<>();
		Option best = row.best();
		Character color = ShaftNames.defaults().hudColorByName(row.gem());
		tip.add(Tip.text(row.tiered() ? "§" + (color == null ? 'f' : color) + row.gem() : ItemNames.current().styled(row.gem())));
		if (row.tiered()) tip.add(heldTip(row));
		tip.add(Tip.GAP);
		int step = 1;
		if (!best.crafts().isEmpty()) {
			List<String> crafts = new ArrayList<>();
			for (Craft craft : best.crafts()) crafts.add(Format.number(craft.count()) + " " + tier(craft.item()));
			tip.add(Tip.text("§7" + step++ + " §fSupercraft " + String.join(", then ", crafts)));
		}
		String what = Format.number(best.count()) + " " + (row.tiered() ? tier(best.item()) : row.gem());
		String where = switch (best.way()) {
			case NPC -> "to an NPC";
			case OFFER -> "as a sell offer";
			case INSTA -> row.flawless() ? "with Sell Inventory Now" : "with Sell Sacks Now";
			case SACKS -> null;
		};
		if (where != null) tip.add(Tip.text("§7" + step + " §fSell " + what + " " + where));
		List<String> left = new ArrayList<>();
		for (Map.Entry<String, Long> item : best.left().entrySet()) left.addFirst(Format.number(item.getValue()) + " " + tier(item.getKey()));
		if (!left.isEmpty()) tip.add(Tip.text("§7" + String.join(", ", left) + " left for Sell Sacks Now"));
		tip.add(Tip.GAP);
		waysTip(row, tip);
		return List.copyOf(tip);
	}

	private static Tip heldTip(Row row) {
		List<Map.Entry<String, Long>> items = new ArrayList<>(row.held().entrySet());
		items.sort(Comparator.comparing((Map.Entry<String, Long> item) -> TierGroup.of(item.getKey()).tier()).reversed());
		List<String> held = new ArrayList<>();
		for (Map.Entry<String, Long> item : items) held.add(Format.number(item.getValue()) + " " + tier(item.getKey()));
		return Tip.text("§7" + String.join(", ", held));
	}

	private static void waysTip(Row row, List<Tip> tip) {
		Option best = row.best();
		Map<String, Option> ways = new LinkedHashMap<>();
		for (Option option : row.options()) ways.merge(label(row, option), option, (a, b) -> b.coins() > a.coins() || b == best ? b : a);
		List<Map.Entry<String, Option>> sorted = new ArrayList<>(ways.entrySet());
		sorted.sort((a, b) -> Double.compare(b.getValue().coins(), a.getValue().coins()));
		for (Map.Entry<String, Option> way : sorted) {
			Option option = way.getValue();
			boolean pick = option == best;
			String hours = option.hours() == null ? "" : (option.slow() ? " " : " §7") + about(option.hours());
			if (option.slow()) tip.add(new Tip("§8" + way.getKey() + hours, "§8" + Coins.format(option.coins())));
			else tip.add(new Tip((pick ? "§e" : "§7") + way.getKey() + hours, (pick ? "§6" : "§f") + Coins.format(option.coins())));
		}
	}

	public static String about(double hours) {
		if (hours < 1) return "about " + Math.max(1, Math.round(hours * 60)) + " min";
		if (hours < 48) return "about " + Math.round(hours) + " h";
		return "about " + Math.round(hours / 24) + " days";
	}

	public static List<Tip> moreTip(List<Row> rows) {
		List<Tip> tip = new ArrayList<>();
		for (Row row : rows) tip.add(new Tip("§f" + row.gem(), "§a" + Coins.signed(row.gain())));
		return List.copyOf(tip);
	}

	public record Tip(String left, String right) {
		public static final Tip GAP = new Tip("", null);

		static Tip text(String text) {
			return new Tip(text, null);
		}

		public boolean gap() {
			return left.isEmpty() && right == null;
		}
	}

	private static String label(Row row, Option option) {
		String as = option.item() == null || !row.tiered() ? "" : " as " + tier(option.item());
		return switch (option.way()) {
			case SACKS -> "Sell Sacks Now";
			case INSTA -> "Insta-sell" + as;
			case NPC -> "NPC" + as;
			case OFFER -> "Sell offer" + as;
		};
	}

	private static String tier(String item) {
		int space = item.indexOf(' ');
		return space < 0 ? item : item.substring(0, space);
	}

	public static Step shopStep(long green) {
		return new Step(Kind.SELL_HERE, green, 0, null);
	}

	public static Line npcLine(double lost) {
		return Math.round(lost) > 0 ? new Line("NPC pays " + Coins.format(lost) + " more", false) : null;
	}

	// null = not an item with tiers
	public static String id(String item) {
		TierGroup.Part part = TierGroup.of(item);
		return part == null ? null : part.id();
	}

	public static String topId(String item) {
		return TierGroup.top(item) ? id(item) : null;
	}
}
