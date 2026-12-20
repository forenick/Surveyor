package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

public final class SackText {
	public record Slot(String name, List<String> lore) {
	}

	public record Tier(String item, long count) {
	}

	public record SellLine(String item, long count, double coins) {
	}

	public record SellSacks(List<SellLine> lines, long otherCount, double otherCoins, double earn) {
		public double before() {
			double sum = otherCoins;
			for (SellLine line : lines) sum += line.coins();
			return sum;
		}

		public Double tax() {
			double before = before();
			return before > 0 && earn > 0 ? earn / before : null;
		}
	}

	public record Ignore(String item, boolean ignored) {
	}

	public record Instantly(String item, long count, Double total) {
	}

	public enum Button {
		SELL_SACKS, SELL_INVENTORY, SELL_INSTANTLY
	}

	private final TextPatterns patterns;

	public SackText(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public static String item(String legacy) {
		return TextPatterns.strip(legacy).replaceAll("[\\ue000-\\uf8ff]", "").replaceAll("\\s+", " ").strip();
	}

	public boolean gemSack(String title) {
		return patterns.matches("sell.gem_sack", TextPatterns.clean(title));
	}

	public List<Tier> gemSack(List<Slot> slots) {
		List<Tier> tiers = new ArrayList<>();
		for (Slot slot : slots) {
			Matcher gem = patterns.match("sell.gem_sack_gem", item(slot.name()));
			if (gem == null) continue;
			for (String line : slot.lore()) {
				Matcher m = patterns.match("sell.gem_sack_tier", TextPatterns.clean(line));
				if (m != null) tiers.add(new Tier(m.group("tier") + " " + gem.group("gem") + " Gemstone", TextPatterns.number(m.group("count"))));
			}
		}
		return tiers;
	}

	public boolean bazaar(List<Slot> slots) {
		boolean orders = false;
		boolean sell = false;
		for (Slot slot : slots) {
			orders |= patterns.matches("sell.bazaar", item(slot.name()));
			sell |= button(slot.name()) != null;
		}
		return orders && sell;
	}

	public Button button(String name) {
		String plain = item(name);
		if (patterns.matches("sell.sell_sacks", plain)) return Button.SELL_SACKS;
		if (patterns.matches("sell.sell_inventory", plain)) return Button.SELL_INVENTORY;
		if (patterns.matches("sell.sell_instantly", plain)) return Button.SELL_INSTANTLY;
		return null;
	}

	public SellSacks sellSacks(List<Slot> slots) {
		for (Slot slot : slots) {
			if (button(slot.name()) != Button.SELL_SACKS) continue;
			return sellLore(slot.lore());
		}
		return null;
	}

	public SellSacks sellLore(List<String> lore) {
		List<SellLine> lines = new ArrayList<>();
		long otherCount = 0;
		double otherCoins = 0;
		Double earn = null;
		for (String raw : lore) {
			String line = TextPatterns.clean(raw);
			Matcher m;
			if ((m = patterns.match("sell.sell_sacks_other", line)) != null) {
				otherCount = TextPatterns.number(m.group("count"));
				otherCoins = coins(m.group("coins"));
			} else if ((m = patterns.match("sell.sell_sacks_line", line)) != null) {
				lines.add(new SellLine(item(m.group("item")), TextPatterns.number(m.group("count")), coins(m.group("coins"))));
			} else if ((m = patterns.match("sell.sell_sacks_earn", line)) != null) {
				earn = coins(m.group("coins"));
			}
		}
		return earn == null ? null : new SellSacks(List.copyOf(lines), otherCount, otherCoins, earn);
	}

	public Instantly instantly(List<String> lore) {
		if (lore.isEmpty()) return null;
		long count = 0;
		Double total = null;
		for (String raw : lore) {
			String line = TextPatterns.clean(raw);
			Matcher m;
			if ((m = patterns.match("sell.instantly_count", line)) != null) count = TextPatterns.number(m.group("count"));
			else if ((m = patterns.match("sell.instantly_total", line)) != null) total = coins(m.group("coins"));
		}
		return new Instantly(item(lore.getFirst()), count, total);
	}

	public Ignore ignore(List<Slot> slots) {
		Boolean ignored = null;
		String product = null;
		for (Slot slot : slots) {
			String name = item(slot.name());
			if (patterns.matches("sell.ignore", name)) {
				for (String line : slot.lore()) {
					Matcher m = patterns.match("sell.ignore_state", TextPatterns.clean(line));
					if (m != null) ignored = m.group("state").equals("Ignored");
				}
			} else if (product == null && patterns.matches("sell.product", name) && !slot.lore().isEmpty()) {
				product = item(slot.lore().getFirst());
			}
		}
		return ignored == null || product == null || product.isEmpty() ? null : new Ignore(product, ignored);
	}

	private static double coins(String text) {
		return Double.parseDouble(text.replace(",", ""));
	}
}
