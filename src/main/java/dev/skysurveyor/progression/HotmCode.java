package dev.skysurveyor.progression;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

// two letters a perk and its level (none = 1): fits in one chat line and survives a perk moving in the menu
public final class HotmCode {
	private static final int VERSION = 1;
	private static final Pattern CODE = Pattern.compile("(?<kind>SV[A-Z]+)(\\d{1,3})-(?:((?:[A-Z]{2}(?:[1-9]\\d{0,2})?)+)-([0-9A-F]{4})(?![A-Z0-9]))?");
	private static final Pattern PERK = Pattern.compile("([A-Z]{2})(\\d{0,3})");

	public enum State {
		READ,
		NONE,
		CUT_OFF,
		NEWER
	}

	public record Read(State state, Map<String, Integer> levels) {
	}

	private HotmCode() {
	}

	public static String write(HotmTree table, Map<String, Integer> levels) {
		StringBuilder out = new StringBuilder();
		for (HotmTree.Perk p : table.perks()) {
			int level = levels.getOrDefault(p.name(), 0);
			if (level <= 0 || p.kind() == HotmTree.Kind.CORE) continue;
			out.append(p.code());
			if (level > 1) out.append(level);
		}
		return table.kind().codeStart() + VERSION + "-" + out + "-" + check(out.toString());
	}

	public static Read read(HotmTree table, String text) {
		Matcher code = CODE.matcher(text);
		if (!code.find() || !code.group("kind").equals(table.kind().codeStart())) return new Read(State.NONE, Map.of());
		if (Integer.parseInt(code.group(2)) > VERSION) return new Read(State.NEWER, Map.of());
		String perks = code.group(3);
		if (perks == null || !check(perks).equals(code.group(4))) return new Read(State.CUT_OFF, Map.of());
		Map<String, String> names = new LinkedHashMap<>();
		for (HotmTree.Perk p : table.perks()) names.put(p.code(), p.name());
		Map<String, Integer> levels = new LinkedHashMap<>();
		Matcher perk = PERK.matcher(perks);
		while (perk.find()) {
			String name = names.get(perk.group(1));
			if (name == null) return new Read(State.NEWER, Map.of());
			if (levels.put(name, perk.group(2).isEmpty() ? 1 : Integer.parseInt(perk.group(2))) != null) return new Read(State.CUT_OFF, Map.of());
		}
		return new Read(State.READ, levels);
	}

	private static String check(String perks) {
		CRC32 sum = new CRC32();
		sum.update(perks.getBytes(StandardCharsets.UTF_8));
		return String.format(Locale.ROOT, "%04X", sum.getValue() & 0xFFFF);
	}
}
