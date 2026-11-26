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

	// the first count where a campfire is green. none green = the first one above 0 in yellow, same rule as the cells
	public static String campfire(ShaftModel.Row row, double band) {
		Integer from = row.campfireFrom(band);
		if (from != null) return "§a" + from(from);
		for (int k = 0; k < row.lapis().size(); k++) {
			if (row.lapis().get(k).campfire() >= 0) return "§e" + from(k);
		}
		return "§cNever";
	}

	// red under 0, yellow from 0 up to the band, green from the band (nick, 2026-11-26: a loss is never a close call)
	public static String colour(double gain, double band) {
		return gain >= band ? "§a" : gain >= 0 ? "§e" : "§c";
	}
}
