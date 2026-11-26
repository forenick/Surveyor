package dev.skysurveyor.calc;

import dev.skysurveyor.calc.Fiesta.State;

// a number tracked in one fiesta state moved to another (Docs/calculator-design.md, research/11 sections 12 to 14)
// same maths in Docs/research/calc-prototype/guide_model.py, FiestaScaleTest checks them against each other
public final class FiestaScale {
	private FiestaScale() {
	}

	// mining fortune factor: cole x1.25, + a flask x1.5 (CW Mining_Fiesta, Fiesta_Flask)
	public static double fortune(State state, GameData data) {
		return switch (state) {
			case NONE -> 1;
			case COLE -> data.value("fiesta_fortune");
			case FLASK -> data.value("flask_fortune");
		};
	}

	// gems per block + coins per spawn. gemstone fortune isnt multiplied (unconfirmed), so this is 3 to 5% off for nick:
	// too high going up, too low going down
	public static double byFortune(double value, State from, State to, GameData data) {
		return value * fortune(to, data) / fortune(from, data);
	}

	// glossy gemstones per gem block, spread blocks too. refined mind + the scatha shard arent known here
	public static double glossyPerBlock(GameData.Gem gem, State state, GameData data) {
		if (state == State.NONE) return 0;
		double chance = gem.breakingPower() * data.value("glossy_per_power");
		return state == State.FLASK ? chance * data.value("flask_glossy") : chance;
	}
}
