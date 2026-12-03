package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.Map;

// spawnGem = gem code u mine most in tunnels, null = none
// fiesta = numbers per state, numbers has the one in use
// layouts: id -> its efficiency, empty = one efficiency for all
// speed = mining speed the ticks w/o own shafts came from, null = not known (math screen)
public record YourNumbers(Map<NumberId, Num> numbers, String spawnGem, PerState fiesta, Map<String, LayoutNum> layouts, Num speed) {
	public enum Source {
		TRACKED("Tracked", "§a"),
		// typed
		SET("Set by you", "§e"),
		// calculator.txt, nothing tracked yet
		START("Starting value", "§7"),
		CALCULATED("Calculated", "§9");

		private final String label;
		private final String colour;

		Source(String label, String colour) {
			this.label = label;
			this.colour = colour;
		}

		public String label() {
			return label;
		}

		public String colour() {
			return colour;
		}

		// "§aTracked"
		public String line() {
			return colour + label;
		}
	}

	// tracked kept when typed over. basis = shafts, spawns or corpses
	public record Num(double value, Source source, Double tracked, int basis, String basisText) {
		// "1 shaft"
		public String unit() {
			String unit = basisText == null ? "" : basisText;
			return basis == 1 && unit.endsWith("s") ? unit.substring(0, unit.length() - 1) : unit;
		}
	}

	// efficiency on the layouts own gem ticks, like the hud shows in it
	// weight = share of that gems shafts. seen of gemShafts, every shaft u have
	// route = own blocks till the route is done, 0 = no limit
	// preset = the routes simulated efficiency at ur ticks, null = no card
	// level = ur efficiency vs the routes, the preset is scaled by it. null = no card
	public record LayoutNum(Num efficiency, Num route, double weight, int seen, int gemShafts, Double preset, Num level) {
		public LayoutNum(Num efficiency, Num route, double weight, int seen, int gemShafts, Double preset) {
			this(efficiency, route, weight, seen, gemShafts, preset, null);
		}

		public LayoutNum(Num efficiency, Num route, double weight, int seen, int gemShafts) {
			this(efficiency, route, weight, seen, gemShafts, null);
		}

		// the route as it counts for u, null = no card
		public Double scaled() {
			return Layouts.scaled(preset, level);
		}

		public LayoutNum(Num efficiency, double weight, int seen, int gemShafts) {
			this(efficiency, new Num(0, Source.CALCULATED, null, 0, null), weight, seen, gemShafts);
		}
	}

	// from = scaled from (calculated). pool = pre-fiesta shafts (tracked)
	public record StateNum(Num num, Fiesta.State from, boolean pool) {
	}

	// now null = fiesta unknown, all shafts together
	public record PerState(Fiesta.State now, Map<NumberId, Map<Fiesta.State, StateNum>> states) {
		public static final PerState NONE = new PerState(null, Map.of());

		// null = not per state
		public Map<Fiesta.State, StateNum> of(NumberId id) {
			return states.get(id);
		}

		// in use + scaled from another of the players states
		boolean scaled(NumberId id) {
			Map<Fiesta.State, StateNum> byState = states.get(id);
			return now != null && byState != null && byState.get(now) != null && byState.get(now).from() != null;
		}
	}

	public YourNumbers {
		numbers = Map.copyOf(new EnumMap<>(numbers));
		if (fiesta == null) fiesta = PerState.NONE;
		layouts = layouts == null ? Map.of() : java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(layouts));
	}

	public YourNumbers(Map<NumberId, Num> numbers, String spawnGem) {
		this(numbers, spawnGem, PerState.NONE, Map.of(), null);
	}

	public YourNumbers(Map<NumberId, Num> numbers, String spawnGem, PerState fiesta) {
		this(numbers, spawnGem, fiesta, Map.of(), null);
	}

	public YourNumbers withLayouts(Map<String, LayoutNum> value) {
		return new YourNumbers(numbers, spawnGem, fiesta, value, speed);
	}

	public YourNumbers withSpeed(Num value) {
		return new YourNumbers(numbers, spawnGem, fiesta, layouts, value);
	}

	public Num num(NumberId id) {
		return numbers.get(id);
	}

	// ur efficiency vs the routes, same for every layout. null = no layout w/ a card
	public Num level() {
		for (LayoutNum layout : layouts.values()) {
			if (layout.level() != null) return layout.level();
		}
		return null;
	}

	public double get(NumberId id) {
		return numbers.get(id).value();
	}

	// own pace, so a verdict means something (calculator-design.md)
	// any gems ticks, rest scale from them like on the guide tab
	public boolean ownPace() {
		return own(NumberId.EFFICIENCY) && (own(NumberId.GEMS_PER_BLOCK) || fiesta.scaled(NumberId.GEMS_PER_BLOCK))
				&& (own(NumberId.TICKS_4000) || own(NumberId.TICKS_3500) || own(NumberId.TICKS_3000) || own(NumberId.TICKS_2500));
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
