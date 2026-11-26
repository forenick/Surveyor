package dev.skysurveyor.calc;

public final class GuideText {
	private GuideText() {
	}

	// how players write it: 2l (nick 11-26)
	public static String lapis(int count) {
		return count + "l";
	}

	// "Always", 3l+, 4l bc 4 is max
	public static String from(int count) {
		return count == 0 ? "Always" : count >= ShaftModel.MAX_LAPIS ? lapis(count) : lapis(count) + "+";
	}

	// first count that beats leaving, like the "worth mining" share
	// yellow = small gain
	public static String mineFrom(ShaftModel.Row row, double band) {
		Integer from = row.gainFrom(0);
		return from == null ? "§cSkip" : colour(row.lapis().get(from).gain(), band) + from(from);
	}

	// same for one campfire
	public static String campfire(ShaftModel.Row row, double band) {
		Integer from = row.campfireFrom(0);
		return from == null ? "§cNever" : colour(row.lapis().get(from).campfire(), band) + from(from);
	}

	// red < 0, yellow 0 to band, green from band (nick 11-26: a loss is never close)
	public static String colour(double gain, double band) {
		return gain >= band ? "§a" : gain >= 0 ? "§e" : "§c";
	}
}
