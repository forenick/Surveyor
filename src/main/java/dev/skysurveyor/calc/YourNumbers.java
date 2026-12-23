package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;

public record YourNumbers(Map<NumberId, Num> numbers, String spawnGem, PerState fiesta, Map<String, LayoutNum> layouts, Speed speed, Num level,
		Map<String, Double> spawnShare) {
	public YourNumbers(Map<NumberId, Num> numbers, String spawnGem, PerState fiesta, Map<String, LayoutNum> layouts, Speed speed, Num level) {
		this(numbers, spawnGem, fiesta, layouts, speed, level, Map.of());
	}

	public enum Source {
		TRACKED(Mark.TRACKED),
		SET(Mark.SET),
		START(Mark.START),
		CALCULATED(Mark.CALCULATED);

		private final Mark mark;

		Source(Mark mark) {
			this.mark = mark;
		}

		public Mark mark() {
			return mark;
		}
	}

	public record Rejected(double value, int basis, String unit) {
		public String text(NumberId id) {
			return "Tracked " + id.exact(value) + " from " + basis + " " + YourNumbers.unit(basis, unit) + ", left out";
		}

		String shortText(NumberId id) {
			return "tracked " + id.exact(value) + " left out";
		}
	}

	private static String unit(int basis, String text) {
		String unit = text == null ? "" : text;
		return basis == 1 && unit.endsWith("s") ? unit.substring(0, unit.length() - 1) : unit;
	}

	public record Num(double value, Source source, Double tracked, int basis, String basisText, Detail detail, Rejected rejected, boolean older) {
		public Num(double value, Source source, Double tracked, int basis, String basisText) {
			this(value, source, tracked, basis, basisText, null, null);
		}

		public Num(double value, Source source, Double tracked, int basis, String basisText, Detail detail, Rejected rejected) {
			this(value, source, tracked, basis, basisText, detail, rejected, false);
		}

		Num withValue(double value) {
			return new Num(value, source, tracked, basis, basisText, detail, rejected, older);
		}

		public Num withDetail(Detail value) {
			return new Num(this.value, source, tracked, basis, basisText, value, rejected, older);
		}

		Num withRejected(Rejected value) {
			return new Num(this.value, source, tracked, basis, basisText, detail, value, older);
		}

		public boolean leftOut() {
			return rejected != null && source != Source.SET;
		}

		public String unit() {
			return YourNumbers.unit(basis, basisText);
		}

		public Mixed mixed() {
			return detail instanceof Mixed m ? m : null;
		}

		public FreezeClock.Prior cold() {
			return detail instanceof Cold c ? c.prior() : null;
		}

		public OtherSpawn otherSpawn() {
			return detail instanceof OtherSpawn other ? other : null;
		}
	}

	public sealed interface Detail permits Mixed, Open, Cold, OtherSpawn {
	}

	public record Mixed(double start, int counts, int full) implements Detail {
		double value(double own, int n) {
			return (n * own + counts * start) / (n + counts);
		}

		public double value(Num num) {
			return value(num.tracked(), num.basis());
		}
	}

	public record Cold(FreezeClock.Prior prior) implements Detail {
	}

	public record OtherSpawn(AverageSpawn how, double seconds) implements Detail {
	}

	public record LayoutNum(Num efficiency, Num route, double weight, int seen, int gemShafts, Double preset) {
		LayoutNum withEfficiency(Num value) {
			return new LayoutNum(value, route, weight, seen, gemShafts, preset);
		}
	}

	public record Speed(Num num, double low, double high, boolean fractionalTicks) {
		Speed(Num num, boolean fractionalTicks) {
			this(num, num.value(), num.value(), fractionalTicks);
		}
	}

	public record Open(double fast, double slow) implements Detail {
		public String text() {
			return NumberId.TICKS_4000.format(fast) + " to " + NumberId.TICKS_4000.format(slow);
		}

		public static String gems(NumberId id) {
			return switch (id) {
				case TICKS_4000 -> "Jasper or BP9";
				case TICKS_3000 -> "BP7";
				case TICKS_3500 -> "Topaz";
				default -> "Ruby";
			};
		}
	}

	public record FiestaDrops(double rest, double perBlock, double blocksPerMinute, int shafts) {
		public double total() {
			return rest + perBlock * blocksPerMinute;
		}
	}

	public record StateNum(Num num, List<Fiesta.State> from, boolean pool, FiestaDrops drops) {
		public StateNum(Num num, List<Fiesta.State> from, boolean pool) {
			this(num, from, pool, null);
		}

		public StateNum(Num num) {
			this(num, List.of(), false);
		}

		StateNum withNum(Num value) {
			return new StateNum(value, from, pool, drops);
		}

		StateNum withDrops(FiestaDrops value) {
			return new StateNum(num, from, pool, value);
		}

		public String fromText() {
			return String.join(" and ", from.stream().map(Fiesta.State::displayName).toList());
		}
	}

	public record PerState(Fiesta.State now, Map<NumberId, Map<Fiesta.State, StateNum>> states, MissedFlasks flasks) {
		public static final PerState NONE = new PerState(null, Map.of());

		public PerState(Fiesta.State now, Map<NumberId, Map<Fiesta.State, StateNum>> states) {
			this(now, states, MissedFlasks.NONE);
		}

		public Map<Fiesta.State, StateNum> of(NumberId id) {
			return states.get(id);
		}

		public FiestaDrops drops(NumberId id) {
			Map<Fiesta.State, StateNum> byState = states.get(id);
			return now == null || byState == null || byState.get(now) == null ? null : byState.get(now).drops();
		}

		boolean pooled(NumberId id) {
			Map<Fiesta.State, StateNum> byState = states.get(id);
			return now != null && byState != null && byState.get(now) != null && byState.get(now).pool();
		}

		boolean scaled(NumberId id) {
			Map<Fiesta.State, StateNum> byState = states.get(id);
			return now != null && byState != null && byState.get(now) != null && !byState.get(now).from().isEmpty();
		}
	}

	public YourNumbers {
		numbers = Map.copyOf(new EnumMap<>(numbers));
		if (fiesta == null) fiesta = PerState.NONE;
		layouts = layouts == null ? Map.of() : java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(layouts));
	}

	public YourNumbers(Map<NumberId, Num> numbers, String spawnGem, PerState fiesta) {
		this(numbers, spawnGem, fiesta, Map.of(), null, null);
	}

	// the game data with the tick rule these numbers were worked out with
	public GameData data() {
		return GameData.of(speed != null && speed.fractionalTicks());
	}

	public YourNumbers withLayouts(Map<String, LayoutNum> value, Num level) {
		return new YourNumbers(numbers, spawnGem, fiesta, value, speed, level, spawnShare);
	}

	public YourNumbers withLayouts(Map<String, LayoutNum> value) {
		return withLayouts(value, level);
	}

	public YourNumbers withSpeed(Speed value) {
		return new YourNumbers(numbers, spawnGem, fiesta, layouts, value, level, spawnShare);
	}

	public YourNumbers withNum(NumberId id, Num num) {
		Map<NumberId, Num> map = new EnumMap<>(numbers);
		map.put(id, num);
		return new YourNumbers(map, spawnGem, fiesta, layouts, speed, level, spawnShare);
	}

	YourNumbers withSpawnGem(String value) {
		return new YourNumbers(numbers, value, fiesta, layouts, speed, level, spawnShare);
	}

	// share of your portals per last block, empty = all of them on the spawn gem
	YourNumbers withSpawnShare(Map<String, Double> value) {
		return new YourNumbers(numbers, spawnGem, fiesta, layouts, speed, level, Map.copyOf(value));
	}

	double spawnShare(String gem) {
		return spawnShare.isEmpty() ? gem.equals(spawnGem) ? 1 : 0 : spawnShare.getOrDefault(gem, 0.0);
	}

	public Num num(NumberId id) {
		return numbers.get(id);
	}

	public Open open(NumberId id) {
		Num num = num(id);
		return speed == null || num.source() != Source.CALCULATED || !(num.detail() instanceof Open open) ? null : open;
	}

	public Num level(LayoutNum layout) {
		return layout.preset() == null ? null : level;
	}

	public Double scaled(LayoutNum layout) {
		return Layouts.scaled(layout.preset(), level(layout));
	}

	public double get(NumberId id) {
		return numbers.get(id).value();
	}

	public boolean ownPace() {
		return own(NumberId.EFFICIENCY) && (own(NumberId.GEMS_PER_BLOCK) || fiesta.scaled(NumberId.GEMS_PER_BLOCK))
				&& (own(NumberId.TICKS_4000) || own(NumberId.TICKS_3500) || own(NumberId.TICKS_3000) || own(NumberId.TICKS_2500));
	}

	public boolean ownSpawns() {
		return num(NumberId.SPAWN).source() != Source.START && num(NumberId.COINS_PER_SPAWN).source() != Source.START;
	}

	public boolean own() {
		return ownPace() && ownSpawns();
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
