package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HotmLore {
	private static final Pattern HEAD = Pattern.compile("= (?<name>.+?)(?: @ (?<at>\\d+))?(?: < (?<needs>.+))?");
	private static final Pattern NUMBER = Pattern.compile("\\{(\\S+) (\\S+)}");

	private record Entry(int onlyAt, String needs, List<String> lines) {
	}

	private static final Map<TreeKind, Map<String, Entry>> KINDS = new HashMap<>();

	private HotmLore() {
	}

	static void load(TreeKind kind) {
		entries(kind);
	}

	private static synchronized Map<String, Entry> entries(TreeKind kind) {
		return KINDS.computeIfAbsent(kind, HotmLore::read);
	}

	private static Map<String, Entry> read(TreeKind kind) {
		Map<String, Entry> out = new LinkedHashMap<>();
		List<String> lines = List.of();
		for (String line : kind.lines("lore")) {
			if (line.startsWith("#")) continue;
			Matcher head = HEAD.matcher(line);
			if (!head.matches()) {
				lines.add(line);
				continue;
			}
			lines = new ArrayList<>();
			out.put(head.group("name"), new Entry(head.group("at") == null ? 0 : Integer.parseInt(head.group("at")), head.group("needs"), lines));
		}
		return out;
	}

	public static String needs(TreeKind kind, String perk) {
		return entries(kind).get(perk).needs();
	}

	public static List<String> text(TreeKind kind, String perk, int level) {
		Entry e = entries(kind).get(perk);
		if (e.onlyAt() != 0 && e.onlyAt() != level) return List.of();
		return e.lines().stream().map(line -> NUMBER.matcher(line)
				.replaceAll(m -> number(Double.parseDouble(m.group(1)) + Double.parseDouble(m.group(2)) * level))).toList();
	}

	private static String number(double x) {
		String text = String.format(Locale.ROOT, "%,.2f", x);
		return text.replaceAll("\\.?0+$", "");
	}
}
