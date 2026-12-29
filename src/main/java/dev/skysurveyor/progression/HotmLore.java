package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.skysurveyor.util.Resources;

public final class HotmLore {
	private static final String FILE = "/skysurveyor/hotm_lore.txt";
	private static final Pattern HEAD = Pattern.compile("= (?<name>.+?)(?: @ (?<at>\\d+))?(?: < (?<needs>.+))?");
	private static final Pattern NUMBER = Pattern.compile("\\{(\\S+) (\\S+)}");

	private record Entry(int onlyAt, String needs, List<String> lines) {
	}

	private static Map<String, Entry> entries;

	private HotmLore() {
	}

	static void load() {
		entries();
	}

	private static synchronized Map<String, Entry> entries() {
		if (entries != null) return entries;
		Map<String, Entry> out = new LinkedHashMap<>();
		List<String> lines = List.of();
		for (String line : Resources.lines(FILE)) {
			if (line.startsWith("#")) continue;
			Matcher head = HEAD.matcher(line);
			if (!head.matches()) {
				lines.add(line);
				continue;
			}
			lines = new ArrayList<>();
			out.put(head.group("name"), new Entry(head.group("at") == null ? 0 : Integer.parseInt(head.group("at")), head.group("needs"), lines));
		}
		return entries = out;
	}

	public static String needs(String perk) {
		return entries().get(perk).needs();
	}

	public static List<String> text(String perk, int level) {
		Entry e = entries().get(perk);
		if (e.onlyAt() != 0 && e.onlyAt() != level) return List.of();
		return e.lines().stream().map(line -> NUMBER.matcher(line)
				.replaceAll(m -> number(Double.parseDouble(m.group(1)) + Double.parseDouble(m.group(2)) * level))).toList();
	}

	private static String number(double x) {
		String text = String.format(Locale.ROOT, "%,.2f", x);
		return text.replaceAll("\\.?0+$", "");
	}
}
