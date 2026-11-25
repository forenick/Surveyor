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
		int lapis = (int) Math.min(ShaftModel.MAX_LAPIS, corpses.stream().filter(c -> c.type().equals(CorpseType.LAPIS.label())).count());
		double gain = row.lapis().get(lapis).gain();
		State state = gain >= guide.band() ? State.MINE : gain > -guide.band() ? State.CLOSE : State.SKIP;
		return new Verdict(state, gain);
	}

	public String text() {
		return switch (state) {
			case MINE -> "§aMine: " + Coins.signed(gain);
			case CLOSE -> "§eClose call: " + Coins.signed(gain);
			case SKIP -> "§cSkip: " + Coins.signed(gain);
		};
	}
}
