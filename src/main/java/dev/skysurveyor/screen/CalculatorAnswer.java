package dev.skysurveyor.screen;

import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.MetalCorpses;
import dev.skysurveyor.calc.Verdict;
import dev.skysurveyor.money.Coins;

// what the Calculator page says in one line: a cell of its table, or what the whole table makes an hour
final class CalculatorAnswer {
	private static final String GREEN_ONES = "Mining the green ones";

	private CalculatorAnswer() {
	}

	// grey: no verdict before your own numbers are in
	static Answer cell(String gem, String corpses, double gain, double band, MetalCorpses metal, boolean grey, boolean unsure) {
		String title = gem + " §fwith " + corpses;
		String under = gem + " §7with " + corpses;
		Verdict.State state = Verdict.State.of(gain, band);
		String coins = Coins.signed(gain) + (unsure ? "?" : "");
		if (grey) return new Answer(title, "", GuideText.GREY + coins, "§7over leaving", "").strip("§7over leaving", under);
		String line = state.colour() + coins + " §fover leaving";
		return new Answer(title, "", state.colour() + state.label(metal), line, "").strip(line, under);
	}

	static Answer noPrice(String gem, String corpses) {
		return new Answer(gem + " §fwith " + corpses, "", "", GuideSide.NO_PRICE, "").strip(GuideSide.NO_PRICE, gem + " §7with " + corpses);
	}

	static Answer hourly(Double perHour, Double made) {
		return new Answer("§f" + GREEN_ONES, "", perHour == null ? "§7-" : "§6" + Coins.format(perHour) + " / h", made == null ? "" : "§fYou made " + Coins.format(made) + " / h", "");
	}
}
