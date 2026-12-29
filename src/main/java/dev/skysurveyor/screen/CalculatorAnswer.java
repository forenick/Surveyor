package dev.skysurveyor.screen;

import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.Verdict;
import dev.skysurveyor.money.Coins;

// what the Calculator page says in one line: a cell of its table, or what the whole table makes an hour
final class CalculatorAnswer {
	private static final String GREEN_ONES = "Mining the green ones";

	private CalculatorAnswer() {
	}

	// grey: no verdict before your own numbers are in
	static Answer cell(String gem, int lapis, double gain, double band, boolean grey, boolean unsure) {
		String title = gem + " §fwith " + GuideText.lapis(lapis);
		String under = gem + " §7with " + GuideText.lapis(lapis);
		Verdict.State state = Verdict.State.of(gain, band);
		String coins = Coins.signed(gain) + (unsure ? "?" : "");
		if (grey) return new Answer(title, "", GuideText.GREY + coins, "§7over leaving", "").strip("§7over leaving", under);
		String line = state.colour() + coins + " §fover leaving";
		return new Answer(title, "", state.colour() + state.label(), line, "").strip(line, under);
	}

	static Answer noPrice(String gem, int lapis) {
		return new Answer(gem + " §fwith " + GuideText.lapis(lapis), "", "", GuideSide.NO_PRICE, "").strip(GuideSide.NO_PRICE, gem + " §7with " + GuideText.lapis(lapis));
	}

	static Answer hourly(Double perHour, Double made) {
		return new Answer("§f" + GREEN_ONES, "", perHour == null ? "§7-" : "§6" + Coins.format(perHour) + " / h", made == null ? "" : "§fYou made " + Coins.format(made) + " / h", "");
	}
}
