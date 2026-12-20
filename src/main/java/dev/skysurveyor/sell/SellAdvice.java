package dev.skysurveyor.sell;

import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.sell.SackText.SellLine;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SellPlan.Craft;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Row;

public final class SellAdvice {
	public enum Kind {
		OPEN_SACK, SUPERCRAFT, FREE_SLOTS, SELL_NPC, SELL_INVENTORY, SELL_OFFER, CRAFT_IN_SACKS, SELL_SACKS
	}

	public record Step(Kind kind, long count, long of, String item) {
		public String text() {
			return switch (kind) {
				case OPEN_SACK -> "Open your Gemstones Sack";
				case SUPERCRAFT -> count < of ? "Supercraft " + count + " of " + of + " Flawless" : "Supercraft " + count + " Flawless";
				case FREE_SLOTS -> "Free inventory slots";
				case SELL_NPC -> "Sell " + count + " to an NPC";
				case SELL_INVENTORY -> "Sell Inventory Now";
				case SELL_OFFER -> "Sell offer " + count + " Flawless";
				case CRAFT_IN_SACKS -> "Supercraft " + Coins.whole(count) + " " + shortName(item);
				case SELL_SACKS -> "Sell Sacks Now";
			};
		}
	}

	public record Line(String text, boolean good) {
	}

	private final TextPatterns patterns;

	public SellAdvice(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public static String shortName(String item) {
		return item.endsWith(" Gemstone") ? item.substring(0, item.length() - " Gemstone".length()) : item;
	}

	public static Step next(Plan plan, Function<String, Long> inventory, int freeSlots, boolean counted) {
		if (!counted) return new Step(Kind.OPEN_SACK, 0, 0, null);
		long toCraft = 0;
		long npc = 0;
		long insta = 0;
		long offer = 0;
		for (Row row : plan.rows()) {
			if (!row.flawless()) continue;
			toCraft += row.toCraft();
			long held = Math.min(inventory.apply(row.best().item()), row.best().count());
			switch (row.best().way()) {
				case NPC -> npc += held;
				case INSTA -> insta += held;
				case OFFER -> offer += held;
				default -> {
				}
			}
		}
		if (toCraft > 0 && freeSlots > 0) return new Step(Kind.SUPERCRAFT, Math.min((long) freeSlots * SellPlan.FLAWLESS_PER_SLOT, toCraft), toCraft, null);
		if (npc > 0) return new Step(Kind.SELL_NPC, npc, 0, null);
		if (insta > 0) return new Step(Kind.SELL_INVENTORY, insta, 0, null);
		if (offer > 0) return new Step(Kind.SELL_OFFER, offer, 0, null);
		if (toCraft > 0) return new Step(Kind.FREE_SLOTS, toCraft, 0, null);
		for (Row row : plan.rows()) {
			if (row.flawless() || row.best().crafts().isEmpty()) continue;
			Craft last = row.best().crafts().getLast();
			return new Step(Kind.CRAFT_IN_SACKS, last.count(), 0, last.item());
		}
		return new Step(Kind.SELL_SACKS, 0, 0, null);
	}

	public static double sacksLoss(Plan plan) {
		double lost = 0;
		for (Row row : plan.rows()) {
			if (row.flawless()) {
				if (row.best().count() > 0) lost += row.gain() * row.toCraft() / row.best().count();
			} else if (!row.best().crafts().isEmpty()) {
				lost += row.gain();
			}
		}
		return Math.max(0, lost);
	}

	public static Line sacksLine(Plan plan, Step next) {
		if (plan.rows().isEmpty()) return null;
		double lost = sacksLoss(plan);
		if (Math.round(lost) > 0) return new Line(Coins.format(lost) + " less if you click now", false);
		return next.kind() == Kind.SELL_SACKS ? new Line("last step", true) : null;
	}

	public double inventoryLoss(SellSacks lore, double settingTax, Function<String, Double> npc) {
		if (lore == null) return 0;
		double tax = SellPlan.tax(lore, settingTax);
		double lost = 0;
		for (SellLine line : lore.lines()) {
			String id = flawlessId(line.item());
			Double each = id == null ? null : npc.apply(id);
			if (each == null || line.count() == 0) continue;
			lost += Math.max(0, line.count() * each - line.coins() * tax);
		}
		return lost;
	}

	public double instantlyLoss(SackText.Instantly page, double tax, Function<String, OrderBook> orders, Function<String, Double> npc) {
		if (page == null || page.count() <= 0) return 0;
		String id = flawlessId(page.item());
		if (id == null) return 0;
		Double each = npc.apply(id);
		OrderBook book = orders.apply(id);
		Double walk = book == null ? null : book.walk(page.count());
		Double earn = page.total() != null ? page.total() : walk == null ? null : walk * tax;
		if (each == null || earn == null) return 0;
		return Math.max(0, page.count() * each - earn);
	}

	public static Line npcLine(double lost) {
		return Math.round(lost) > 0 ? new Line("NPC pays " + Coins.format(lost) + " more", false) : null;
	}

	public String flawlessId(String item) {
		Matcher m = patterns.match("gem.any_tier", item);
		if (m == null || !m.group("quality").equals("Flawless")) return null;
		return ("FLAWLESS_" + m.group("gem") + "_GEM").toUpperCase(Locale.ROOT);
	}
}
