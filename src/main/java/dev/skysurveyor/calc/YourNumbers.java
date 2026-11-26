package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.Map;

// every number w/ where it comes from. spawnGem = gem code u mine most in the tunnels, null = none
// fiesta = the numbers kept per fiesta state (calc/Fiesta), numbers has the one in use
public record YourNumbers(Map<NumberId, Num> numbers, String spawnGem, PerState fiesta) {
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

	// from = the state it was scaled from (calculated). pool = from shafts saved before the fiesta was (tracked)
	public record StateNum(Num num, Fiesta.State from, boolean pool) {
	}

	// now null = fiesta unknown, every shaft together
	public record PerState(Fiesta.State now, Map<NumberId, Map<Fiesta.State, StateNum>> states) {
		public static final PerState NONE = new PerState(null, Map.of());

		// null = not kept per state
		public Map<Fiesta.State, StateNum> of(NumberId id) {
			return states.get(id);
		}

		// in use + scaled from another state of the players own
		boolean scaled(NumberId id) {
			Map<Fiesta.State, StateNum> byState = states.get(id);
			return now != null && byState != null && byState.get(now) != null && byState.get(now).from() != null;
		}
	}

	public YourNumbers {
		numbers = Map.copyOf(new EnumMap<>(numbers));
		if (fiesta == null) fiesta = PerState.NONE;
	}

	public YourNumbers(Map<NumberId, Num> numbers, String spawnGem) {
		this(numbers, spawnGem, PerState.NONE);
	}

	public Num num(NumberId id) {
		return numbers.get(id);
	}

	public double get(NumberId id) {
		return numbers.get(id).value();
	}

	// pace numbers are the players own, so a verdict means something (Docs/calculator-design.md)
	public boolean ownPace() {
		return own(NumberId.EFFICIENCY) && (own(NumberId.GEMS_PER_BLOCK) || fiesta.scaled(NumberId.GEMS_PER_BLOCK)) && own(NumberId.TICKS_4000);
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
