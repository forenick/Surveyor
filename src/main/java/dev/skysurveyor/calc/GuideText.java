package dev.skysurveyor.calc;

// small labels of the guide tabs table, § coded. plain java
public final class GuideText {
	private GuideText() {
	}

	// lapis corpses looted the way players write it: 2l (nick, 2026-11-26)
	public static String lapis(int count) {
		return count + "l";
	}

	// from that many up: "Always", 3l+, and 4l bc 4 is the most
	public static String from(int count) {
		return count == 0 ? "Always" : count >= ShaftModel.MAX_LAPIS ? lapis(count) : lapis(count) + "+";
	}

	// the first count where a campfire is green. none green = the first close call in yellow, same rule as the cells
	public static String campfire(ShaftModel.Row row, double band) {
		Integer from = row.campfireFrom(band);
		if (from != null) return "§a" + from(from);
		for (int k = 0; k < row.lapis().size(); k++) {
			if (row.lapis().get(k).campfire() > -band) return "§e" + from(k);
		}
		return "§cNo";
	}

	// green, yellow inside the band either way, red
	public static String colour(double gain, double band) {
		return gain >= band ? "§a" : gain > -band ? "§e" : "§c";
	}
}
