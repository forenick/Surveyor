package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

// Hypixel's Worth line keeps counting what sold and was claimed, this only counts what's left
public record BazaarOrders(List<Offer> offers, double toClaim, double buying, double bought) {
	// slot = this item's first offer in the menu, each = its lowest price still waiting, 0 = all sold
	public record Offer(String item, int slot, long left, double each, double coins, double toClaim) {
		// offers differ by 0.1 at least, half of that is left for rounding
		public boolean undercut(Double lowest) {
			return left > 0 && lowest != null && lowest < each - 0.05;
		}

		private Offer plus(Offer other) {
			double lower = each == 0 || other.each == 0 ? Math.max(each, other.each) : Math.min(each, other.each);
			return new Offer(item, slot, left + other.left, lower, coins + other.coins, toClaim + other.toClaim);
		}
	}

	private record Order(long amount, long filled, double each, double coins, long items) {
		long left() {
			return amount - filled;
		}
	}

	public double ifAllSells() {
		double sum = 0;
		for (Offer offer : offers) sum += offer.coins();
		return sum;
	}

	public double inBuyOrders() {
		return buying + bought;
	}

	public boolean isEmpty() {
		return offers.isEmpty() && inBuyOrders() == 0;
	}

	public static boolean isMenu(TextPatterns patterns, String title) {
		return patterns.matches("sell.orders_screen", TextPatterns.clean(title));
	}

	// null = an order it can't read, no total is better than one that misses it
	public static BazaarOrders read(TextPatterns patterns, List<SackText.Slot> slots, double tax) {
		Map<String, Offer> offers = new LinkedHashMap<>();
		double toClaim = 0;
		double buying = 0;
		double bought = 0;
		for (int i = 0; i < slots.size(); i++) {
			Matcher name = patterns.match("sell.order", SackText.item(slots.get(i).name()));
			if (name == null) continue;
			Order order = order(patterns, slots.get(i).lore());
			if (order == null) return null;
			if (name.group("side").equals("BUY")) {
				buying += order.left() * order.each();
				bought += order.items() * order.each();
				continue;
			}
			toClaim += order.coins();
			double coins = order.left() * order.each() * tax + order.coins();
			if (coins <= 0) continue;
			String item = name.group("item");
			offers.merge(item, new Offer(item, i, order.left(), order.left() > 0 ? order.each() : 0, coins, order.coins()), Offer::plus);
		}
		List<Offer> sorted = new ArrayList<>(offers.values());
		sorted.sort(Comparator.comparingDouble(Offer::coins).reversed());
		return new BazaarOrders(List.copyOf(sorted), toClaim, buying, bought);
	}

	private static Order order(TextPatterns patterns, List<String> lore) {
		Long amount = null;
		Double each = null;
		Matcher filled = null;
		double coins = 0;
		long items = 0;
		for (String raw : lore) {
			String line = TextPatterns.clean(raw);
			Matcher m;
			if ((m = patterns.match("sell.order_amount", line)) != null) amount = TextPatterns.number(m.group("count"));
			else if ((m = patterns.match("sell.offer_each", line)) != null) each = coins(m);
			else if ((m = patterns.match("sell.order_filled", line)) != null) filled = m;
			else if ((m = patterns.match("sell.orders_claim", line)) != null) coins = coins(m);
			else if ((m = patterns.match("sell.order_items", line)) != null) items = TextPatterns.number(m.group("count"));
			else if (patterns.matches("sell.order_unread", line)) return null;
		}
		if (amount == null || each == null) return null;
		// a rounded count can come out under what's ready to claim
		long done = filled == null ? 0 : Math.max(items, filled(filled, amount));
		return new Order(amount, done, each, coins, items);
	}

	// from 1,000 on Hypixel writes 1.3k, its percentage is closer then
	private static long filled(Matcher m, long amount) {
		if (m.group("percent") == null) return amount;
		String count = m.group("filled");
		if (Character.isDigit(count.charAt(count.length() - 1))) return Math.min(amount, TextPatterns.number(count));
		return Math.round(amount * Double.parseDouble(m.group("percent")) / 100);
	}

	private static double coins(Matcher m) {
		return Double.parseDouble(m.group("coins").replace(",", ""));
	}
}
