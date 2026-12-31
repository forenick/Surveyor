package dev.skysurveyor.chat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

// which of Hypixel's mining lines calm chat may touch, and the one line the Pristine drops fold into
public final class CalmChat {
	public enum Line {
		OTHER, PRISTINE, COMPACT, STASH_COUNT, STASH_TYPES, STASH_CLICK, STASH_BLANK
	}

	// Hypixel ends a stash message with this one
	private static final String BLANK = "  ";

	private final TextPatterns patterns;
	private final Map<String, Long> gems = new LinkedHashMap<>();
	private int drops;
	private Line last = Line.OTHER;

	public CalmChat(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public Line read(String legacy) {
		last = read(TextPatterns.strip(legacy), last);
		return last;
	}

	// the item stash has the same click line, so that one only counts right under the materials
	private Line read(String text, Line before) {
		if (patterns.matches("calm.pristine", text)) return Line.PRISTINE;
		if (patterns.matches("calm.compact", text)) return Line.COMPACT;
		if (patterns.matches("calm.stash_count", text)) return Line.STASH_COUNT;
		if (patterns.matches("calm.stash_types", text)) return Line.STASH_TYPES;
		if (before == Line.STASH_TYPES && patterns.matches("calm.stash_click", text)) return Line.STASH_CLICK;
		return before == Line.STASH_CLICK && text.equals(BLANK) ? Line.STASH_BLANK : Line.OTHER;
	}

	public void add(String legacy) {
		Matcher m = patterns.match("calm.pristine", TextPatterns.strip(legacy));
		gems.merge(m.group("item"), TextPatterns.number(m.group("count")), Long::sum);
		drops++;
	}

	public void clear() {
		gems.clear();
		drops = 0;
		last = Line.OTHER;
	}

	// perFine = coins for a Fine gem of that name, 0 when there is no price
	public String text(ToDoubleFunction<String> perFine) {
		String item = gems.size() == 1 ? gems.keySet().iterator().next() : "Flawed Gemstones";
		long count = gems.values().stream().mapToLong(n -> n).sum();
		double coins = gems.entrySet().stream().mapToDouble(e -> e.getValue() * perFine.applyAsDouble(name(e.getKey())) / GemYield.RECIPE).sum();
		return "§d§lPRISTINE! §a" + item + " §8x" + Format.number(count) + " §7in " + Format.number(drops) + (drops == 1 ? " drop" : " drops")
				+ (coins > 0 ? "§7, §6" + Coins.format(coins) + " coins" : "");
	}

	// null with one kind of gem, the line itself says it then
	public String hover() {
		if (gems.size() < 2) return null;
		StringJoiner lines = new StringJoiner("\n");
		gems.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
				.forEach(e -> lines.add("§a" + e.getKey() + " §8x" + Format.number(e.getValue())));
		return lines.toString();
	}

	private String name(String item) {
		Matcher m = patterns.match("gem.item", item.replaceAll("^\\p{Co} ", ""));
		return m == null ? "" : m.group("gem");
	}
}
