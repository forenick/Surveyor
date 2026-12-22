package dev.skysurveyor.money;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;

// you can't trade in a shaft, so buyers pay after you left: coins traded in that window count
// not a ShaftEvent: older game logs never had one, and their replay would no longer match
public final class VanguardSales {
	static final long LINES_MILLIS = 2_000;

	public record Item(int slot, String name, List<String> lore) {
	}

	record Menu(String name, Double yours, Double theirs) {
	}

	private record Window(long shaft, long session, long left) {
	}

	private record Trade(long at, String name, Menu menu, boolean gave) {
	}

	private final TextPatterns patterns;
	private Window window;
	private Menu menu;
	private Trade trade;

	public VanguardSales(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public static boolean hasVanguard(JournalEntry entry) {
		if (entry.corpses() == null) return false;
		for (Corpse corpse : entry.corpses()) if (CorpseType.VANGUARD.label().equals(corpse.type())) return true;
		return false;
	}

	public void onShaftLeft(JournalEntry entry) {
		if (hasVanguard(entry)) window = new Window(entry.enteredAt(), entry.sessionId(), entry.endedAt());
	}

	public boolean isMenu(String title) {
		return patterns.matches("trade.menu", TextPatterns.clean(title));
	}

	public boolean onMenu(String title, List<Item> items) {
		Matcher m = patterns.match("trade.menu", TextPatterns.clean(title));
		if (m == null) return false;
		Double yours = null;
		Double theirs = null;
		for (Item item : items) {
			Double coins = coins(item);
			if (coins == null) continue;
			int column = item.slot() % 9;
			if (column < 4) yours = coins;
			else if (column > 4) theirs = coins;
		}
		menu = new Menu(m.group("name"), yours, theirs);
		return true;
	}

	private Double coins(Item item) {
		Matcher name = patterns.match("trade.menu_coins", TextPatterns.clean(item.name()));
		if (name == null) return null;
		for (String line : item.lore()) {
			Matcher exact = patterns.match("trade.menu_exact", TextPatterns.clean(line));
			if (exact != null) return (double) TextPatterns.number(exact.group("coins"));
		}
		return amount(name.group("amount"));
	}

	public Sale onChat(String legacy, long at, int minutes, Function<String, Double> price) {
		String text = TextPatterns.clean(legacy);
		Matcher done = patterns.match("trade.done", text);
		if (done != null) {
			String name = done.group("name");
			trade = new Trade(at, name, menu != null && menu.name().equalsIgnoreCase(name) ? menu : null, false);
			menu = null;
			return null;
		}
		if (trade == null || at - trade.at() > LINES_MILLIS) return null;
		Matcher in = patterns.match("trade.coins_in", text);
		Matcher out = in == null ? patterns.match("trade.coins_out", text) : null;
		if (in == null && out == null && patterns.matches("trade.items_out", text)) {
			trade = new Trade(trade.at(), trade.name(), trade.menu(), true);
			return null;
		}
		Matcher items = in == null && out == null && !trade.gave() ? patterns.match("trade.items_in", text) : null;
		if (in == null && out == null && items == null) return null;
		Window open = window;
		if (minutes <= 0 || open == null || trade.at() < open.left() || trade.at() - open.left() > minutes * 60_000L) return null;
		if (items != null) {
			String name = items.group("item").replaceFirst("^[^A-Za-z]+", "").strip();
			Double each = name.isEmpty() ? null : price.apply(name);
			if (each == null || each <= 0) return null;
			double coins = each * TextPatterns.number(items.group("count"));
			return new Sale(at, open.shaft(), coins, open.session());
		}
		String shown = (in != null ? in : out).group("amount");
		Double chat = amount(shown);
		if (chat == null) return null;
		Double side = trade.menu() == null ? null : in != null ? trade.menu().theirs() : trade.menu().yours();
		// chat rounds the coins, the trade menu has the exact number
		double coins = side != null && Math.abs(side - chat) <= step(shown) ? side : chat;
		return new Sale(at, open.shaft(), in != null ? coins : -coins, open.session());
	}

	static Double amount(String shown) {
		String digits = shown.replace(",", "");
		double times = times(digits);
		if (times != 1) digits = digits.substring(0, digits.length() - 1);
		try {
			return new BigDecimal(digits).doubleValue() * times;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	static double step(String shown) {
		String digits = shown.replace(",", "");
		double times = times(digits);
		if (times != 1) digits = digits.substring(0, digits.length() - 1);
		int dot = digits.indexOf('.');
		int decimals = dot < 0 ? 0 : digits.length() - dot - 1;
		return times / Math.pow(10, decimals);
	}

	private static double times(String digits) {
		return switch (Character.toLowerCase(digits.charAt(digits.length() - 1))) {
			case 'k' -> 1e3;
			case 'm' -> 1e6;
			case 'b' -> 1e9;
			default -> 1;
		};
	}
}
