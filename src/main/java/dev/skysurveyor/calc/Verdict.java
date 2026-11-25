package dev.skysurveyor.calc;

import java.util.List;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.money.Coins;

// mine or skip for the shaft u entered, from the guide (Docs/calculator-design.md slice 4)
public record Verdict(State state, double gain) {
	public enum State {
		MINE,
		CLOSE,
		SKIP
	}

	// null = not a gem shaft, no price, or ur pace isnt tracked yet. lapis = every lapis corpse in it, u loot them first
	public static Verdict of(ShaftModel.Guide guide, YourNumbers numbers, String type, List<Corpse> corpses) {
		if (guide == null || numbers == null || !numbers.ownPace() || type == null || corpses.isEmpty()) return null;
		ShaftModel.Row row = guide.row(type);
		if (row == null || row.perFine() == null) return null;
		double gain = row.lapis().get(lapis(corpses)).gain();
		State state = gain >= guide.band() ? State.MINE : gain > -guide.band() ? State.CLOSE : State.SKIP;
		return new Verdict(state, gain);
	}

	// coins one more campfire adds over leaving, null = nothing to say. placed = campfires used already, the next adds less
	public static Double campfire(ShaftModel.Guide guide, YourNumbers numbers, String type, List<Corpse> corpses, int placed) {
		if (guide == null || numbers == null || !numbers.ownPace() || type == null || corpses.isEmpty()) return null;
		ShaftModel.Row row = guide.row(type);
		if (row == null || row.perFine() == null) return null;
		ShaftModel.Shaft shaft = row.lapis().get(lapis(corpses));
		double perCold = ColdModel.exposure(guide.freeze()) / ColdModel.FREEZE_COLD;
		int cold = ColdModel.FREEZE_COLD + ColdModel.CAMPFIRE_COLD * placed;
		double extra = ColdModel.secondsUntil(cold + ColdModel.CAMPFIRE_COLD, perCold) - ColdModel.secondsUntil(cold, perCold);
		return extra * shaft.extraSecond() - guide.campfireCost();
	}

	private static int lapis(List<Corpse> corpses) {
		return (int) Math.min(ShaftModel.MAX_LAPIS, corpses.stream().filter(c -> c.type().equals(CorpseType.LAPIS.label())).count());
	}

	public String text() {
		return switch (state) {
			case MINE -> "§aMine: " + Coins.signed(gain);
			case CLOSE -> "§eClose call: " + Coins.signed(gain);
			case SKIP -> "§cSkip: " + Coins.signed(gain);
		};
	}
}
