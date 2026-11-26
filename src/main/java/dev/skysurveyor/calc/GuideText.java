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

	// mine it from this many lapis: the first count that beats leaving at all, like the "worth mining" share counts them.
	// yellow when thats only a small gain
	public static String mineFrom(ShaftModel.Row row, double band) {
		Integer from = row.gainFrom(0);
		return from == null ? "§cSkip" : colour(row.lapis().get(from).gain(), band) + from(from);
	}

	// same rule for one campfire
	public static String campfire(ShaftModel.Row row, double band) {
		Integer from = row.campfireFrom(0);
		return from == null ? "§cNever" : colour(row.lapis().get(from).campfire(), band) + from(from);
	}

	// red under 0, yellow from 0 up to the band, green from the band (nick, 2026-11-26: a loss is never a close call)
	public static String colour(double gain, double band) {
		return gain >= band ? "§a" : gain >= 0 ? "§e" : "§c";
	}
}
