package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;

// the guide tabs mining fiesta tile, § coded. plain java
public final class FiestaText {
	private FiestaText() {
	}

	// flaskLeft = ms on the flask timer, null = not running
	public static String tile(Fiesta.Reading reading, Long flaskLeft) {
		if (reading.on() == null) return "§eUnknown";
		if (!reading.on()) return "§7Off";
		return flaskLeft == null ? "§aCole" : "§aCole + flask §7" + minutes(flaskLeft);
	}

	public static List<String> tip(Fiesta.Reading reading, Long flaskLeft, long now) {
		List<String> lines = new ArrayList<>();
		lines.add("§fMining Fiesta " + (reading.on() == null ? "unknown" : reading.on() ? "on" : "off"));
		lines.add("§7Cole's perk. Gems per block, Other drops and");
		lines.add("§7Coins per spawn are kept apart for it");
		if (reading.on() == null) {
			lines.add("");
			lines.add("§8Read with the prices when you enter a shaft,");
			lines.add("§8or from the Election widget in the tab list");
			return lines;
		}
		if (reading.on() && flaskLeft != null) lines.add("§7Fiesta Flask §f" + minutes(flaskLeft) + " §7left");
		lines.add("");
		lines.add("§8" + switch (reading.source()) {
			case ELECTION -> "From Hypixel's election data, " + ago(now - reading.at());
			case DROP -> "From a Glossy Gemstone or Refined Mineral, " + ago(now - reading.at());
			case TAB_LIST -> (reading.on() ? "Cole is in office (tab list), " : "No Cole in the tab list, ") + ago(now - reading.at());
		});
		return lines;
	}

	// for copy debug info
	public static String debug(Fiesta.Reading reading, Long flaskLeft, long now) {
		if (reading.on() == null) return "unknown";
		return (reading.on() ? "on" : "off") + " (" + reading.source().name().toLowerCase(java.util.Locale.ROOT) + ", " + ago(now - reading.at())
				+ ")" + (flaskLeft == null ? "" : ", flask " + minutes(flaskLeft));
	}

	private static String minutes(long millis) {
		long minutes = Math.max(0, millis) / 60_000;
		return minutes < 1 ? "<1m" : minutes + "m";
	}

	private static String ago(long millis) {
		long minutes = Math.max(0, millis) / 60_000;
		return minutes < 1 ? "just now" : minutes < 60 ? minutes + "m ago" : minutes / 60 + "h ago";
	}
}
