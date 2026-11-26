package dev.skysurveyor.calc;

import java.util.List;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftId;
import dev.skysurveyor.money.Coins;

// calculator-design.md slice 4
public record Verdict(State state, double gain) {
	public enum State {
		MINE,
		CLOSE,
		SKIP
	}

	// null = no gem shaft, no price or pace not tracked. lapis = every lapis corpse, looted first
	// id = the shaft u are in, its layouts own efficiency
	public static Verdict of(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses) {
		if (guide == null || numbers == null || !numbers.ownPace() || id == null || id.type() == null || corpses.isEmpty()) return null;
		ShaftModel.Row row = guide.row(id.type(), id.variant());
		if (row == null || row.perFine() == null) return null;
		double gain = row.lapis().get(lapis(corpses)).gain();
		// same rule as GuideText.colour
		State state = gain >= guide.band() ? State.MINE : gain >= 0 ? State.CLOSE : State.SKIP;
		return new Verdict(state, gain);
	}

	// coins vs leaving, null = nothing to say. placed = used already, next adds less
	public static Double campfire(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses, int placed) {
		if (guide == null || numbers == null || !numbers.ownPace() || id == null || id.type() == null || corpses.isEmpty()) return null;
		ShaftModel.Row row = guide.row(id.type(), id.variant());
		if (row == null || row.perFine() == null) return null;
		ShaftModel.Shaft shaft = row.lapis().get(lapis(corpses));
		double perCold = ColdModel.exposure(guide.freeze()) / ColdModel.FREEZE_COLD;
		int cold = ColdModel.FREEZE_COLD + ColdModel.CAMPFIRE_COLD * placed;
		double extra = ColdModel.secondsUntil(cold + ColdModel.CAMPFIRE_COLD, perCold) - ColdModel.secondsUntil(cold, perCold);
		return extra * shaft.extraSecond() - guide.campfireCost();
	}

	// unlooted key corpse looted now. left = share of mining time ahead
	public static Double key(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses, String corpseType, double left) {
		if (guide == null || numbers == null || !numbers.ownPace() || id == null || id.type() == null || corpses.isEmpty()) return null;
		ShaftModel.Row row = guide.row(id.type(), id.variant());
		if (row == null) return null;
		int lapis = lapis(corpses);
		Double atStart = guide.keyGain(row, lapis, corpseType);
		if (atStart == null) return null;
		double pristine = row.lapis().get(lapis).pristine();
		return atStart - pristine * (1 - Math.max(0, Math.min(1, left)));
	}

	// setup left out
	public static double left(ShaftModel.Guide guide, YourNumbers numbers, long insideMillis) {
		return left(guide, numbers, insideMillis, 0);
	}

	// placed campfires' minutes are mining too. vs no-campfire shaft, so can pass 1
	public static double left(ShaftModel.Guide guide, YourNumbers numbers, long insideMillis, int placed) {
		double setup = Math.min(numbers.get(NumberId.SETUP), guide.freeze());
		double mining = guide.freeze() - setup;
		if (mining <= 0) return 0;
		double done = Math.max(0, insideMillis / 1000.0 - setup);
		return Math.max(0, (mining + campfireSeconds(guide, placed) - done) / mining);
	}

	// each adds less than the one before
	private static double campfireSeconds(ShaftModel.Guide guide, int placed) {
		if (placed <= 0) return 0;
		double perCold = ColdModel.exposure(guide.freeze()) / ColdModel.FREEZE_COLD;
		return ColdModel.secondsUntil(ColdModel.FREEZE_COLD + ColdModel.CAMPFIRE_COLD * placed, perCold) - guide.freeze();
	}

	private static int lapis(List<Corpse> corpses) {
		return (int) Math.min(ShaftModel.MAX_LAPIS, corpses.stream().filter(c -> c.type().equals(CorpseType.LAPIS.label())).count());
	}

	private static final String OVER = " §7over leaving";

	public String text() {
		return switch (state) {
			// titles have no hover, so say what it is
			case MINE -> "§aMine: " + Coins.signed(gain) + OVER;
			case CLOSE -> "§eClose call: " + Coins.signed(gain) + OVER;
			case SKIP -> "§cSkip: " + Coins.signed(gain) + OVER;
		};
	}
}
