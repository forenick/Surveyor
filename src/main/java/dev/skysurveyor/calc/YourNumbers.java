package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.Map;

// every number w/ where it comes from. spawnGem = gem code u mine most in the tunnels, null = none
public record YourNumbers(Map<NumberId, Num> numbers, String spawnGem) {
	public enum Source {
		// from ur own shafts
		TRACKED,
		// typed by the player
		SET,
		// calculator.txt, nothing tracked yet
		START,
		// follows from other numbers
		CALCULATED
	}

	// tracked = the tracked value, also when typed over. basis = shafts, spawns or corpses it rests on
	public record Num(double value, Source source, Double tracked, int basis, String basisText) {
	}

	public YourNumbers {
		numbers = Map.copyOf(new EnumMap<>(numbers));
	}

	public Num num(NumberId id) {
		return numbers.get(id);
	}

	public double get(NumberId id) {
		return numbers.get(id).value();
	}

	// pace numbers are the players own, so a verdict means something (Docs/calculator-design.md)
	public boolean ownPace() {
		return own(NumberId.EFFICIENCY) && own(NumberId.GEMS_PER_BLOCK) && own(NumberId.TICKS_4000);
	}

	private boolean own(NumberId id) {
		Source source = num(id).source();
		return source == Source.TRACKED || source == Source.SET;
	}

	public static NumberId ticksOf(int strength) {
		return switch (strength) {
			case 4000 -> NumberId.TICKS_4000;
			case 3500 -> NumberId.TICKS_3500;
			case 3000 -> NumberId.TICKS_3000;
			case 2500 -> NumberId.TICKS_2500;
			default -> throw new IllegalArgumentException("No ticks number for strength " + strength);
		};
	}
}
