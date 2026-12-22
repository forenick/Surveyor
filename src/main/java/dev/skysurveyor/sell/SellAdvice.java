package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TextPatterns;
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
		OPEN_SACK, SUPERCRAFT, FREE_SLOTS, SELL_NPC, SELL_HERE, SELL_INVENTORY, SELL_OFFER, CRAFT_IN_SACKS, SELL_SACKS, CLAIM, SELL_INSTANTLY
	}

	public record Step(Kind kind, long count, long of, String item) {
		public static Step of(Kind kind) {
			return new Step(kind, 0, 0, null);
		}

		public String text() {
			return switch (kind) {
				case OPEN_SACK -> "Open your Gemstones Sack";
				case SUPERCRAFT -> count < of ? "Supercraft " + count + " of " + of + " Flawless" : "Supercraft " + count + " Flawless";
				case FREE_SLOTS -> "Free inventory slots";
				case SELL_NPC -> item == null ? "Sell " + count + " to an NPC" : "Sell " + Format.number(count) + " " + item + " to an NPC";
				case SELL_HERE -> "Sell the " + count + " green here";
				case SELL_INVENTORY -> "Sell Inventory Now";
				case SELL_OFFER -> "Sell offer " + Format.number(count) + " " + shortName(item);
				case CRAFT_IN_SACKS -> "Supercraft " + Coins.whole(count) + " " + shortName(item);
				case SELL_SACKS -> "Sell Sacks Now";
				case CLAIM -> item == null ? "Claim your sell offers" : "Claim the " + shortName(item) + " offer";
				case SELL_INSTANTLY -> "Sell " + Format.number(count) + " " + shortName(item) + " with Sell Instantly";
			};
		}

		public String shortText() {
			return switch (kind) {
				case SELL_OFFER, CLAIM, SELL_INSTANTLY -> text().replace("Flawless ", "");
				case SUPERCRAFT -> text().replace(" Flawless", "");
				case OPEN_SACK -> "Gemstones Sack";
				default -> text();
			};
		}
	}

	public record Line(String text, boolean good) {
	}

	public record Shop(boolean sell, double more) {
		public Line line() {
			return sell ? new Line("sell here", true) : new Line("Bazaar pays " + Coins.format(more) + " more", false);
		}
	}

	public record Recipe(Row row, String text, boolean edge) {
	}

	private final TextPatterns patterns;

	public SellAdvice(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public static String shortName(String item) {
		return item.endsWith(" Gemstone") ? item.substring(0, item.length() - " Gemstone".length()) : item;
	}

	public static Step next(Plan plan, Function<String, Long> inventory, int freeSlots, boolean counted) {
		return next(plan, inventory, freeSlots, counted, Map.of());
	}

	public static Step next(Plan plan, Function<String, Long> inventory, int freeSlots, boolean counted, Map<String, Long> offers) {
		return next(plan, inventory, freeSlots, counted, offers, item -> false);
	}

	public static Step next(Plan plan, Function<String, Long> inventory, int freeSlots, boolean counted, Map<String, Long> offers, Predicate<String> ignored) {
		return next(plan, inventory, freeSlots, counted, offers, ignored, Round.NONE);
	}

	public static Step next(Plan plan, Function<String, Long> inventory, int freeSlots, boolean counted, Map<String, Long> offers, Predicate<String> ignored,
			Round round) {
		if (!counted) return new Step(Kind.OPEN_SACK, 0, 0, null);
		long toCraft = 0;
		long ready = 0;
		long npc = 0;
		long insta = 0;
		Step offer = null;
		Step instantly = null;
		for (Row row : plan.rows()) {
			if (!row.tiered() && row.best().way() == Way.NPC) npc += Math.min(inventory.apply(row.gem()), row.best().count());
			if (!row.flawless()) continue;
			toCraft += row.toCraft();
			long held = Math.min(inventory.apply(row.best().item()), row.best().count());
			ready += held;
			switch (row.best().way()) {
				case NPC -> npc += held;
				case INSTA -> {
					if (!ignored.test(row.best().item())) insta += held;
					else if (instantly == null && held > 0) instantly = new Step(Kind.SELL_INSTANTLY, held, 0, row.best().item());
				}
				case OFFER -> {
					if (offer == null && held > 0) offer = new Step(Kind.SELL_OFFER, held, 0, row.best().item());
				}
				default -> {
				}
			}
		}
		for (Row row : plan.all()) {
			if (!row.tiered() || plan.rows().contains(row)) continue;
			for (String item : row.held().keySet()) {
				long held = inventory.apply(item);
				if (!ignored.test(item)) insta += held;
				else if (instantly == null && held > 0) instantly = new Step(Kind.SELL_INSTANTLY, held, 0, item);
			}
		}
		boolean craftOn = switch (round) {
			case CRAFTING -> true;
			case SELLING -> ready == 0;
			case NONE -> ready <= freeSlots;
		};
		if (toCraft > 0 && freeSlots > 0 && craftOn) return new Step(Kind.SUPERCRAFT, Math.min((long) freeSlots * SellPlan.FLAWLESS_PER_SLOT, toCraft), toCraft, null);
		if (npc > 0) return new Step(Kind.SELL_NPC, npc, 0, null);
		// before sell inventory now
		if (offer != null) return offer;
		if (insta > 0) return new Step(Kind.SELL_INVENTORY, insta, 0, null);
		if (instantly != null) return instantly;
		if (toCraft > 0) return new Step(Kind.FREE_SLOTS, toCraft, 0, null);
		for (Row row : plan.rows()) {
			if (row.flawless() || row.best().crafts().isEmpty()) continue;
			Craft last = row.best().crafts().getLast();
			return new Step(Kind.CRAFT_IN_SACKS, last.count(), 0, last.item());
		}
		for (Row row : plan.rows()) {
			long inSacks = row.best().count() - inventory.apply(row.gem());
			if (!row.tiered() && row.best().way() == Way.NPC && inSacks > 0) return new Step(Kind.SELL_NPC, inSacks, 0, row.gem());
		}
		if (plan.rows().isEmpty() && offers.size() == 1) return new Step(Kind.CLAIM, offers.values().iterator().next(), 0, offers.keySet().iterator().next());
		if (plan.rows().isEmpty() && offers.size() > 1) return new Step(Kind.CLAIM, offers.size(), 0, null);
		return new Step(Kind.SELL_SACKS, 0, 0, null);
	}

	public static double sacksLoss(Plan plan, Function<String, Long> inventory) {
		double lost = 0;
		for (Row row : plan.rows()) {
			long count = row.best().count();
			if (row.flawless()) {
				if (count > 0) lost += row.gain() * row.toCraft() / count;
			} else if (!row.tiered()) {
				if (count > 0) lost += row.gain() * Math.max(0, count - inventory.apply(row.gem())) / count;
			} else if (!row.best().crafts().isEmpty()) {
				lost += row.gain();
			}
		}
		return Math.max(0, lost);
	}

	public static Line sacksLine(Plan plan, Step next, Function<String, Long> inventory) {
		if (plan.rows().isEmpty()) return null;
		double lost = sacksLoss(plan, inventory);
		if (Math.round(lost) > 0) return new Line(Coins.format(lost) + " less if you click now", false);
		return next.kind() == Kind.SELL_SACKS ? new Line("last step", true) : null;
	}

	public double inventoryLoss(SellSacks lore, double settingTax, Function<String, Double> npc) {
		return inventoryLoss(lore, settingTax, npc, item -> true);
	}

	public double inventoryLoss(SellSacks lore, double settingTax, Function<String, Double> npc, Predicate<String> npcFor) {
		if (lore == null) return 0;
		double tax = SellPlan.tax(lore, settingTax);
		double lost = 0;
		for (SellLine line : lore.lines()) {
			String id = flawlessId(line.item());
			Double each = id == null || !npcFor.test(line.item()) ? null : npc.apply(id);
			if (each == null || line.count() == 0) continue;
			lost += Math.max(0, line.count() * each - line.coins() * tax);
		}
		return lost;
	}

	public double instantlyLoss(SackText.Instantly page, double tax, Function<String, OrderBook> orders, Function<String, Double> npc) {
		return instantlyLoss(page, tax, orders, npc, item -> true);
	}

	public double instantlyLoss(SackText.Instantly page, double tax, Function<String, OrderBook> orders, Function<String, Double> npc, Predicate<String> npcFor) {
		if (page == null || page.count() <= 0 || !npcFor.test(page.item())) return 0;
		String id = flawlessId(page.item());
		if (id == null) return 0;
		Double each = npc.apply(id);
		OrderBook book = orders.apply(id);
		Double walk = book == null ? null : book.walk(page.count());
		Double earn = page.total() != null ? page.total() : walk == null ? null : walk * tax;
		if (each == null || earn == null) return 0;
		return Math.max(0, page.count() * each - earn);
	}

	public Recipe recipe(Plan plan, String item, int freeSlots) {
		Matcher m = patterns.match("gem.any_tier", item);
		if (m == null) return null;
		Row row = null;
		for (Row r : plan.rows()) if (r.tiered() && r.gem().equals(m.group("gem"))) row = r;
		if (row == null || row.best().crafts().isEmpty()) return row == null ? null : new Recipe(row, null, false);
		List<String> parts = new ArrayList<>();
		String first = null;
		for (Craft craft : row.best().crafts()) {
			long count = craft.count();
			String tier = craft.item().split(" ")[0];
			if (row.flawless() && craft == row.best().crafts().getLast()) {
				count = row.toCraft();
				if (count <= 0) continue;
				long now = Math.min(count, (long) freeSlots * SellPlan.FLAWLESS_PER_SLOT);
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

	public Shop shop(String item, long count, double tax, Market market, boolean npcOn) {
		return shop(item, count, tax, market, npcOn, true);
	}

	public Shop shop(String item, long count, double tax, Market market, boolean npcOn, boolean bazaar) {
		return shop(item, count, tax, market, bazaar ? new Ways(npcOn, false, 0, 0) : Ways.ironman(0));
	}

	public Shop shop(String item, long count, double tax, Market market, Ways ways) {
		if (count <= 0) return null;
		String id = market.ids().apply(item);
		if (id == null) id = gemId(item);
		Double npc = id == null ? null : market.npc().apply(id);
		if (!ways.bazaar()) return npc == null ? null : new Shop(true, count * npc);
		if (!ways.insta()) return npc == null ? null : new Shop(true, 0);
		OrderBook book = id == null ? null : market.orders().apply(id);
		Double walk = book == null ? null : book.walk(count);
		if (npc == null || walk == null) return null;
		double more = walk * tax - count * npc;
		if (Math.round(more) > 0) return new Shop(false, more);
		return ways.npc() ? new Shop(true, -more) : null;
	}

	public Ways ways(String item, Ways base, ItemRules rules, Market market) {
		if (rules == null) return base;
		Matcher m = patterns.match("gem.any_tier", item);
		String key = m != null ? ItemRules.gem(m.group("gem")) : market.ids().apply(item);
		return key == null ? base : base.with(rules.sell(null, key));
	}

	public static List<Tip> rowTip(Row row) {
		List<Tip> tip = new ArrayList<>();
		Option best = row.best();
		Character color = ShaftNames.defaults().hudColorByName(row.gem());
		tip.add(Tip.text(row.tiered() ? "§" + (color == null ? 'f' : color) + row.gem() : ItemNames.current().styled(row.gem())));
		if (row.tiered()) {
			Ladder ladder = Ladder.gem();
			List<Map.Entry<String, Long>> items = new ArrayList<>(row.held().entrySet());
			items.sort(Comparator.comparing((Map.Entry<String, Long> item) -> ladder.anyTier(item.getKey(), row.gem()), Comparator.nullsFirst(Comparator.reverseOrder())));
			List<String> held = new ArrayList<>();
			for (Map.Entry<String, Long> item : items) held.add(Format.number(item.getValue()) + " " + tier(item.getKey()));
			tip.add(Tip.text("§7" + String.join(", ", held)));
		}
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
		return List.copyOf(tip);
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

	public String gemId(String item) {
		Matcher m = patterns.match("gem.any_tier", item);
		return m == null ? null : (m.group("quality") + "_" + m.group("gem") + "_GEM").toUpperCase(Locale.ROOT);
	}

	public String flawlessId(String item) {
		Matcher m = patterns.match("gem.any_tier", item);
		if (m == null || !m.group("quality").equals("Flawless")) return null;
		return ("FLAWLESS_" + m.group("gem") + "_GEM").toUpperCase(Locale.ROOT);
	}
}
