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
		// same rule as the guide tab (GuideText.colour)
		State state = gain >= guide.band() ? State.MINE : gain >= 0 ? State.CLOSE : State.SKIP;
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

	// a key corpse not looted yet, its gain if u loot it now. left = share of the mining time still ahead
	public static Double key(ShaftModel.Guide guide, YourNumbers numbers, String type, List<Corpse> corpses, String corpseType, double left) {
		if (guide == null || numbers == null || !numbers.ownPace() || type == null || corpses.isEmpty()) return null;
		ShaftModel.Row row = guide.row(type);
		if (row == null) return null;
		int lapis = lapis(corpses);
		Double atStart = guide.keyGain(row, lapis, corpseType);
		if (atStart == null) return null;
		double pristine = row.lapis().get(lapis).pristine();
		return atStart - pristine * (1 - Math.max(0, Math.min(1, left)));
	}

	// share of the mining time still ahead, setup left out
	public static double left(ShaftModel.Guide guide, YourNumbers numbers, long insideMillis) {
		return left(guide, numbers, insideMillis, 0);
	}

	// placed = campfires used, their minutes are mining too. against the no campfire shaft, so can go past 1
	public static double left(ShaftModel.Guide guide, YourNumbers numbers, long insideMillis, int placed) {
		double setup = Math.min(numbers.get(NumberId.SETUP), guide.freeze());
		double mining = guide.freeze() - setup;
		if (mining <= 0) return 0;
		double done = Math.max(0, insideMillis / 1000.0 - setup);
		return Math.max(0, (mining + campfireSeconds(guide, placed) - done) / mining);
	}

	// time the campfires placed add, each less than the one before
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
			// a title has no hover, so it says what the number is
			case MINE -> "§aMine: " + Coins.signed(gain) + OVER;
			case CLOSE -> "§eClose call: " + Coins.signed(gain) + OVER;
			case SKIP -> "§cSkip: " + Coins.signed(gain) + OVER;
		};
	}
}
