package dev.skysurveyor.calc;

import dev.skysurveyor.calc.Fiesta.State;

public final class FiestaScale {
	private FiestaScale() {
	}

	public static double fortune(State state, GameData data) {
		return switch (state) {
			case NONE -> 1;
			case COLE -> data.value("fiesta_fortune");
			// the whole factor, Cole's is already in it
			case FLASK -> data.value("flask_fortune");
		};
	}

	// unconfirmed: Gemstone Fortune probably isn't multiplied, so this is a bit high going up, low going down
	public static double byFortune(double value, State from, State to, GameData data) {
		return value * fortune(to, data) / fortune(from, data);
	}

	public record Perks(double refinedMind, double glossyFortune) {
		public static final Perks NONE = new Perks(0, 0);
	}

	public static double glossyBonus(State state, Perks perks, GameData data) {
		boolean flask = state == State.FLASK;
		return (flask ? data.value("flask_glossy_bonus") : 0) + perks.refinedMind() * data.value("refined_mind_glossy")
				+ perks.glossyFortune() * data.value("glossy_fortune_glossy") * (flask ? data.value("flask_glossy_fortune") : 1);
	}

	static final String MINERAL = "Refined Mineral";

	static double coinsPerSpawn(double value, double glossy, double mineral, State from, State to, Perks perks, GameData data) {
		double rest = value - glossy - mineral;
		if (Math.round(rest) < 0) return Double.NaN;
		Perks mind = new Perks(perks.refinedMind(), 0);
		return byFortune(Math.max(0, rest), from, to, data) + glossy * chance(from, to, perks, data) + mineral * chance(from, to, mind, data);
	}

	// Glossy and Refined Minerals go by their own chance, not Mining Fortune. No Fiesta has none to scale from,
	// so coins per spawn worked out from there stay too low
	private static double chance(State from, State to, Perks perks, GameData data) {
		return from == State.NONE || to == State.NONE ? 0 : (1 + glossyBonus(to, perks, data)) / (1 + glossyBonus(from, perks, data));
	}

	public static double glossyPerBlock(GameData.Gem gem, State state, Perks perks, GameData data) {
		if (state == State.NONE) return 0;
		return gem.breakingPower() * data.value("glossy_per_power") * (1 + glossyBonus(state, perks, data));
	}
}
