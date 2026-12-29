package dev.skysurveyor.calc;

import java.util.List;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftId;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.money.Coins;

public record Verdict(State state, double gain) {
	public enum State {
		MINE("§a", "Mine"),
		CLOSE("§e", "Your call"),
		SKIP("§c", "Skip");

		private final String colour;
		private final String label;

		State(String colour, String label) {
			this.colour = colour;
			this.label = label;
		}

		public static State of(double gain, double band) {
			return gain >= band ? MINE : gain >= 0 ? CLOSE : SKIP;
		}

		public String colour() {
			return colour;
		}

		public String label() {
			return label;
		}
	}

	private static ShaftModel.Row row(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses) {
		if (guide == null || numbers == null || !numbers.own() || id == null || id.type() == null || corpses.isEmpty()) return null;
		return guide.row(id.type(), id.variant());
	}

	// the table has the usual number of metal corpses, a shaft has its own
	static ShaftModel.Opened opened(ShaftModel.Guide guide, ShaftModel.Row row, List<Corpse> corpses) {
		List<String> metal = guide.metal().in(corpses);
		return row.with(lapis(corpses), metal.size(), guide.metal().of(metal));
	}

	public static Verdict of(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses) {
		ShaftModel.Row row = row(guide, numbers, id, corpses);
		if (row == null || row.perFine() == null) return null;
		ShaftModel.Opened shaft = opened(guide, row, corpses);
		return new Verdict(State.of(shaft.gain(), guide.band(shaft.coins())), shaft.gain());
	}

	public static Double band(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses) {
		ShaftModel.Row row = row(guide, numbers, id, corpses);
		return row == null || row.perFine() == null ? null : guide.band(opened(guide, row, corpses).coins());
	}

	public static String waiting(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses) {
		if (guide == null || numbers == null || numbers.own() || id == null || id.type() == null || corpses.isEmpty()) return null;
		if (guide.row(id.type(), id.variant()) == null) return null;
		String spawns = Learner.MIN_SPAWNS + " spawns";
		String minutes = Efficiency.RECORD_MILLIS / 60_000 + " minutes";
		if (numbers.ownPace()) return WAITING + spawns;
		if (numbers.ownSpawns()) return WAITING + "you mine a shaft for " + minutes;
		return WAITING + spawns + " and a shaft mined for " + minutes;
	}

	public static String line(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses) {
		Verdict verdict = of(guide, numbers, id, corpses);
		return verdict != null ? verdict.text() : waiting(guide, numbers, id, corpses);
	}

	public static Double campfire(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses, int placed) {
		ShaftModel.Row row = row(guide, numbers, id, corpses);
		if (row == null || row.perFine() == null || guide.campfireCost() == null) return null;
		ShaftModel.Shaft shaft = row.lapis().get(lapis(corpses));
		double after = Math.max(0, shaft.route() - mining(guide, numbers));
		double extra = Math.min(ColdModel.campfireSeconds(guide.freeze(), placed + 1), after) - Math.min(ColdModel.campfireSeconds(guide.freeze(), placed), after);
		return extra * opened(guide, row, corpses).extraSecond() - guide.campfireCost();
	}

	public static Double key(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses, String corpseType, double left) {
		ShaftModel.Row row = row(guide, numbers, id, corpses);
		if (row == null) return null;
		int lapis = lapis(corpses);
		Double atStart = guide.keyGain(row, lapis, corpseType);
		if (atStart == null) return null;
		double pristine = row.lapis().get(lapis).pristine();
		return atStart - pristine * (1 - Math.max(0, left));
	}

	public static boolean leaving(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses, int placed, boolean mining) {
		Verdict verdict = of(guide, numbers, id, corpses);
		// you leave a red shaft after its corpses, so looting one earns no Pristine there
		return verdict != null && verdict.state() == State.SKIP && placed == 0 && !mining;
	}

	public static Double keyNow(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, List<Corpse> corpses, String corpseType, long insideMillis,
			int placed, boolean mining) {
		if (leaving(guide, numbers, id, corpses, placed, mining)) return guide.keyGainSkipped(corpseType);
		return key(guide, numbers, id, corpses, corpseType, left(guide, numbers, id, insideMillis, placed));
	}

	public static double left(ShaftModel.Guide guide, YourNumbers numbers, ShaftId id, long insideMillis, int placed) {
		ShaftModel.Row row = guide == null || id == null || id.type() == null ? null : guide.row(id.type(), id.variant());
		return left(guide, numbers, insideMillis, placed, row == null ? Double.POSITIVE_INFINITY : row.lapis().getFirst().route());
	}

	// share of the mining time without campfires, so over 1 is fine once one is placed
	private static double left(ShaftModel.Guide guide, YourNumbers numbers, long insideMillis, int placed, double route) {
		double setup = setup(guide, numbers);
		double freezeMining = mining(guide, numbers);
		double mining = Math.min(freezeMining, route);
		if (mining <= 0) return 0;
		double done = Math.max(0, insideMillis / 1000.0 - setup);
		double until = Math.min(freezeMining + ColdModel.campfireSeconds(guide.freeze(), placed), route);
		return Math.max(0, (until - done) / mining);
	}

	private static double setup(ShaftModel.Guide guide, YourNumbers numbers) {
		return Math.min(numbers.get(NumberId.SETUP), guide.freeze());
	}

	private static double mining(ShaftModel.Guide guide, YourNumbers numbers) {
		return guide.freeze() - setup(guide, numbers);
	}

	public static int lapis(List<Corpse> corpses) {
		return (int) Math.min(ShaftModel.MAX_LAPIS, corpses.stream().filter(c -> c.type().equals(CorpseType.LAPIS.label())).count());
	}

	private static final String OVER = " §7over leaving";
	private static final String WAITING = "§7Mine or skip: after ";

	public String text() {
		return state.colour + state.label + ": " + Coins.signed(gain) + OVER;
	}
}
