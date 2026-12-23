package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.calc.YourNumbers.Cold;
import dev.skysurveyor.calc.YourNumbers.FiestaDrops;
import dev.skysurveyor.calc.YourNumbers.Mixed;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Open;
import dev.skysurveyor.calc.YourNumbers.OtherSpawn;
import dev.skysurveyor.calc.YourNumbers.PerState;
import dev.skysurveyor.calc.YourNumbers.Rejected;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.calc.YourNumbers.Speed;
import dev.skysurveyor.calc.YourNumbers.StateNum;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.CalculatorSettings;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.util.Stats;

public final class Learner {
	public static final int MIN_SPAWNS = 5;
	static final int MIN_SHAFTS = 10;
	static final int MIN_CORPSES = 5;
	static final int MIN_LOOTS = 20;
	static final int MIN_KEY_CORPSES = 20;
	// display choices: from here a number is all yours, before that it's mixed with a start value or other states
	private static final int FULL_SPAWN_GEM = 20;
	private static final int FULL_EXTRA_CORPSE = 30;
	private static final int FULL_LAPIS = 200;
	private static final int FULL_GAPS = 10;
	private static final int FULL_STATE_SHAFTS = 5;
	// ends of the speed range closer than this get no ?, a display choice
	private static final double OPEN_TICKS = 0.5;
	private static final int FULL_STATE_SPAWNS = 10;
	static final int MIN_SESSION_SPAWNS = 5;
	static final long SKIPPED_MILLIS = 120_000;
	static final long MAX_CYCLE_MILLIS = 600_000;
	// a guess: the mined time and the spawn timer normally differ by a few seconds
	private static final long TIMER_SLACK_MILLIS = 60_000;
	private static final Set<Part> OTHER_PARTS = EnumSet.of(Part.OTHER, Part.GLOSSY, Part.SCRAP, Part.FOSSIL);

	private Learner() {
	}

	// sessions newest first, allTime null = only the range, state null = Fiesta unknown,
	// minedShafts 0 = the mined shafts in the range
	public record Input(List<SessionSummary> sessions, Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside,
			Map<String, Double> typed, long patchStart, TextPatterns patterns, State state, Double glossy, List<JournalEntry> allTime,
			int minedShafts, String spawnGem, AverageSpawn averageSpawn, Set<Long> without, boolean fractionalTicks) {
		Input with(List<SessionSummary> sessions, List<JournalEntry> allTime, Set<Long> without) {
			return new Input(sessions, values, outside, typed, patchStart, patterns, state, glossy, allTime, minedShafts, spawnGem, averageSpawn, without,
					fractionalTicks);
		}

		GameData data() {
			return GameData.of(fractionalTicks);
		}

		boolean teaches(JournalEntry shaft) {
			return without.isEmpty() || !without.contains(shaft.enteredAt());
		}

		List<JournalEntry> teaching(List<JournalEntry> shafts) {
			return without.isEmpty() ? shafts : shafts.stream().filter(this::teaches).toList();
		}
	}

	// value can have a mix in it, own never does. covered = spawns of basis with tunnel coins,
	// cut = outside the limits, only shown as left out
	private record Tracked(double value, int basis, String unit, double own, int covered, boolean cut, boolean older) {
		Tracked(double value, int basis, String unit, double own) {
			this(value, basis, unit, own, basis, false, false);
		}

		Tracked(double value, int basis, String unit) {
			this(value, basis, unit, value);
		}

		static Tracked cut(List<Double> found) {
			return new Tracked(Stats.median(found), found.size(), "shafts").asCut();
		}

		Tracked asCut() {
			return new Tracked(value, basis, unit, own, covered, true, older);
		}

		Tracked withOlder(boolean value) {
			return new Tracked(this.value, basis, unit, own, covered, cut, value);
		}
	}

	record Picked(List<JournalEntry> shafts, boolean older) {
	}

	record MinedShafts(List<JournalEntry> window, List<JournalEntry> ever, int newest, Set<JournalEntry> used) {
		MinedShafts(List<JournalEntry> window, List<JournalEntry> ever, int newest) {
			this(window, ever, newest, Collections.newSetFromMap(new IdentityHashMap<>()));
		}

		MinedShafts only(Predicate<JournalEntry> counts) {
			return new MinedShafts(window.stream().filter(counts).toList(), ever.stream().filter(counts).toList(), newest);
		}

		// filters first, then takes the newest: the other way round a Fiesta state could end up with one shaft
		Picked pick(Predicate<JournalEntry> teaches) {
			Picked picked = newestOf(teaches);
			used.addAll(picked.shafts());
			return picked;
		}

		private Picked newestOf(Predicate<JournalEntry> teaches) {
			if (newest <= 0) {
				List<JournalEntry> found = window.stream().filter(teaches).toList();
				if (!found.isEmpty()) return new Picked(found, false);
			}
			int most = newest > 0 ? newest : CalculatorSettings.DEFAULTS.minedShafts().count();
			List<JournalEntry> found = new ArrayList<>();
			for (int i = ever.size() - 1; i >= 0 && found.size() < most; i--) {
				if (teaches.test(ever.get(i))) found.add(ever.get(i));
			}
			// older shafts when the range has none, so a tracked number doesn't fall back to its starting value
			return new Picked(found, newest <= 0 && !found.isEmpty());
		}

		Picked pick(Predicate<JournalEntry> first, Predicate<JournalEntry> otherwise) {
			Picked best = newestOf(first);
			Picked any = newestOf(otherwise);
			Picked picked = best.shafts().isEmpty() || best.older() && !any.older() ? any : best;
			used.addAll(picked.shafts());
			return picked;
		}
	}

	static double mix(double own, int n, int full, double start) {
		return n >= full ? own : (n * own + (full - n) * start) / full;
	}

	public static int full(NumberId id) {
		return switch (id) {
			case SPAWN_GEM -> FULL_SPAWN_GEM;
			case EXTRA_CORPSE -> FULL_EXTRA_CORPSE;
			case LAPIS_SHARE -> FULL_LAPIS;
			case NOT_MINING, BACK_MINED -> FULL_GAPS;
			case GEMS_PER_BLOCK, OTHER -> FULL_STATE_SHAFTS;
			case COINS_PER_SPAWN -> FULL_STATE_SPAWNS;
			default -> 0;
		};
	}

	private static Tracked mixed(NumberId id, double own, int n, double start, String unit, Map<NumberId, Mixed> mixes) {
		if (n <= 0) return null;
		int full = full(id);
		double value = mix(own, n, full, start);
		if (n < full) mixes.put(id, new Mixed(start, full - n, full));
		return new Tracked(value, n, unit, own);
	}

	public static double spawnRule(GameData data) {
		double weight = data.value("type_weight");
		double last = data.value("last_block_weight");
		return (weight + last) / (data.value("shaft_types") * weight + last);
	}

	private static FreezeClock.Prior freezePrior(Input in, List<JournalEntry> entries, List<JournalEntry> allTime) {
		return in.minedShafts() > 0 ? FreezeClock.prior(allTime, in.minedShafts()) : FreezeClock.prior(entries, Integer.MAX_VALUE);
	}

	public static boolean followsRange(NumberId id, Source source, int minedShafts) {
		if (source == Source.SET) return false;
		return switch (id) {
			case KEY_LOOT -> source == Source.TRACKED;
			case CAMPFIRE -> followsRange(NumberId.FREEZE, Source.TRACKED, minedShafts);
			default -> switch (id.sample()) {
				case RANGE -> true;
				case MINED -> minedShafts <= 0;
				case EVERY_SHAFT, TYPED_ONLY -> false;
			};
		};
	}

	private static List<JournalEntry> sample(NumberId id, List<JournalEntry> range, List<JournalEntry> mined, List<JournalEntry> allTime) {
		return switch (id.sample()) {
			case RANGE -> range;
			case MINED -> mined;
			case EVERY_SHAFT -> allTime;
			case TYPED_ONLY -> List.of();
		};
	}

	public static YourNumbers learn(Input in, GameData data) {
		return learned(in, data).numbers();
	}

	private record Learned(YourNumbers numbers, Set<JournalEntry> used) {
	}

	private static Learned learned(Input in, GameData data) {
		List<JournalEntry> entries = in.teaching(StatsRange.flat(in.sessions(), SessionSummary::entries));
		List<JournalEntry> allTime = in.allTime() == null ? entries : in.teaching(in.allTime());
		List<JournalEntry> everMined = everMined(allTime, data);
		List<JournalEntry> mined = minedSample(in, entries, everMined, data);
		MinedShafts shafts = new MinedShafts(mined, everMined, in.minedShafts());
		Map<NumberId, Tracked> tracked = new EnumMap<>(NumberId.class);
		Map<NumberId, Mixed> mixes = new EnumMap<>(NumberId.class);
		boolean middle = in.averageSpawn() == AverageSpawn.MIDDLE;
		Tracked spawnAverage = averageSpawn(in);
		Tracked spawnMiddle = middleSpawn(in);
		put(tracked, NumberId.SPAWN, middle ? spawnMiddle : spawnAverage);
		put(tracked, NumberId.NOT_MINING, notMining(in, data.start(NumberId.NOT_MINING.key()), mixes));
		put(tracked, NumberId.BACK_MINED, backMined(in, data.start(NumberId.BACK_MINED.key()), mixes));
		put(tracked, NumberId.COINS_PER_SPAWN, coinsPerSpawn(in));
		put(tracked, NumberId.EFFICIENCY, efficiency(shafts, data));
		put(tracked, NumberId.SETUP, middle(shafts, e -> e.mining().setupMillis() >= 0 ? e.mining().setupMillis() / 1000.0 : null));
		put(tracked, NumberId.BOOST, middle(shafts, e -> Valid.boost(e.mining()) ? share(e.mining().boostMillis(), e.mining().millis()) : null));
		put(tracked, NumberId.SPREAD, middle(shafts, e -> Valid.blocks(e.mining()) ? share(e.mining().spread(), e.mining().blocks()) : null));
		if (in.state() == null) {
			put(tracked, NumberId.GEMS_PER_BLOCK, roughPerBlock(shafts));
			put(tracked, NumberId.OTHER, otherPerMinute(shafts, in.values()));
		}
		put(tracked, NumberId.PRISTINE_PER_CORPSE, perCorpse(shafts, data));
		put(tracked, NumberId.LAPIS_LOOT, corpseLoot(sample(NumberId.LAPIS_LOOT, entries, mined, allTime), in.values(),
				type -> type.equals(CorpseType.LAPIS.label()), MIN_CORPSES));
		put(tracked, NumberId.KEY_LOOT, corpseLoot(sample(NumberId.KEY_LOOT, entries, mined, allTime), in.values(), Learner::isKeyCorpse, MIN_KEY_CORPSES));
		put(tracked, NumberId.EXTRA_ROLL, extraRoll(sample(NumberId.EXTRA_ROLL, entries, mined, allTime)));
		FreezeClock.Prior prior = freezePrior(in, entries, allTime);
		if (prior != null) {
			put(tracked, NumberId.FREEZE, new Tracked(ColdModel.secondsUntil(ColdModel.FREEZE_COLD, prior.perCold()), prior.shafts(), "shafts"));
		}
		String picked = in.spawnGem() != null && data.gems().stream().anyMatch(g -> g.code().equals(in.spawnGem())) ? in.spawnGem() : null;
		Portals portals = portals(entries, data);
		String byPortals = portals.total() >= MIN_SHAFTS ? portals.most(data) : null;
		String guess = byPortals != null ? null : spawnGem(StatsRange.flat(in.sessions(), SessionSummary::mining), in.patterns(), data);
		String spawnGem = picked != null ? picked : byPortals != null ? byPortals : guess != null ? guess : portals.most(data);
		int[] own = spawnGem == null ? null : portals.byGem().get(spawnGem);
		if (own != null) {
			put(tracked, NumberId.SPAWN_GEM, mixed(NumberId.SPAWN_GEM, (double) own[1] / own[0], own[0], spawnRule(data), "portals", mixes));
		} else if (guess != null && entries.size() >= MIN_SHAFTS && (picked == null || picked.equals(guess))) {
			long of = entries.stream().filter(e -> guess.equals(e.shaftType())).count();
			put(tracked, NumberId.SPAWN_GEM, new Tracked((double) of / entries.size(), entries.size(), "shafts"));
		}
		corpseRules(allTime, tracked, data, mixes);

		MissedFlasks flasks = MissedFlasks.find(in.allTime() == null ? allTime : in.allTime(), data);
		States perState = perState(in, shafts, flasks, data);
		Map<NumberId, Map<State, StateNum>> states = perState.nums();
		Map<NumberId, Num> out = new EnumMap<>(NumberId.class);
		for (NumberId id : NumberId.values()) {
			if (id == NumberId.CAMPFIRE || id == NumberId.FLAWED || id.kind() == NumberId.Kind.TICKS) continue;
			if (in.state() != null && Fiesta.perState(id)) out.put(id, states.get(id).get(in.state()).num());
			else if (id == NumberId.SPAWN_GEM && spawnGem != null) out.put(id, resolve(id, tracked.get(id), in.typed(), spawnRule(data)));
			else if (id == NumberId.PRISTINE_PER_CORPSE) out.put(id, resolve(id, tracked.get(id), in.typed(), data.sharePerCorpse()));
			else out.put(id, resolve(id, tracked.get(id), in.typed(), data.start(id.key())));
		}
		Speed speed = ticks(shafts, in.patchStart(), in.typed(), data, out);
		flawed(shafts, in.typed(), data, unknownPet(usable(NumberId.PRISTINE_PER_CORPSE, tracked.get(NumberId.PRISTINE_PER_CORPSE)), in.typed(), data), out);
		out.put(NumberId.CAMPFIRE, new Num(ColdModel.campfireSeconds(out.get(NumberId.FREEZE).value(), 1), Source.CALCULATED, null, 0, null));
		mixes.forEach((id, mix) -> {
			if (out.get(id).rejected() == null) out.put(id, out.get(id).withDetail(mix));
		});
		if (prior != null && out.get(NumberId.FREEZE).rejected() == null) out.put(NumberId.FREEZE, out.get(NumberId.FREEZE).withDetail(new Cold(prior)));
		Tracked otherSpawn = middle ? spawnAverage : spawnMiddle;
		if (otherSpawn != null && out.get(NumberId.SPAWN).source() == Source.TRACKED) {
			out.put(NumberId.SPAWN, out.get(NumberId.SPAWN).withDetail(new OtherSpawn(middle ? AverageSpawn.AVERAGE : AverageSpawn.MIDDLE, otherSpawn.value())));
		}
		YourNumbers numbers = new YourNumbers(out, spawnGem, new PerState(in.state(), states, flasks)).withSpeed(speed);
		shafts.used().addAll(perState.used());
		return new Learned(Layouts.learn(numbers, shafts, allTime, in.typed(), data), shafts.used());
	}

	static List<JournalEntry> everMined(List<JournalEntry> allTime, GameData data) {
		return allTime.stream().filter(entry -> mined(entry, data)).sorted(Comparator.comparingLong(JournalEntry::enteredAt)).toList();
	}

	static List<JournalEntry> minedSample(Input in, List<JournalEntry> entries, List<JournalEntry> everMined, GameData data) {
		return in.minedShafts() > 0 ? everMined.subList(Math.max(0, everMined.size() - in.minedShafts()), everMined.size())
				: entries.stream().filter(entry -> mined(entry, data)).toList();
	}

	static List<JournalEntry> sample(Input in, GameData data) {
		Map<Long, JournalEntry> found = new HashMap<>();
		for (JournalEntry entry : learned(in, data).used()) found.put(entry.enteredAt(), entry);
		return found.values().stream().sorted(Comparator.comparingLong(JournalEntry::enteredAt).reversed()).toList();
	}

	private record States(Map<NumberId, Map<State, StateNum>> nums, Set<JournalEntry> used) {
	}

	private static States perState(Input in, MinedShafts mined, MissedFlasks flasks, GameData data) {
		Map<State, MinedShafts> gemShafts = new EnumMap<>(State.class);
		Map<State, MinedShafts> shafts = new EnumMap<>(State.class);
		Map<State, Tracked> gems = new EnumMap<>(State.class);
		Map<State, Tracked> other = new EnumMap<>(State.class);
		Map<State, Tracked> coins = new EnumMap<>(State.class);
		Map<State, OtherDrops> drops = new EnumMap<>(State.class);
		for (State state : State.values()) {
			Predicate<JournalEntry> here = entry -> entry.fiesta() != null && flasks.stateOf(entry) == state;
			gemShafts.put(state, mined.only(here));
			// a copy on purpose: each number collects its own used shafts
			shafts.put(state, gemShafts.get(state).only(entry -> true));
			put(gems, state, roughPerBlock(gemShafts.get(state)));
			OtherDrops found = state == State.NONE ? null : fiestaOther(shafts.get(state), in.values());
			if (found != null) drops.put(state, found);
			put(other, state, state == State.NONE ? otherPerMinute(shafts.get(state), in.values()) : found == null ? null : found.tracked());
			put(coins, state, anyCoinsPerSpawn(in, here, in.outside()));
		}
		MinedShafts gemPool = mined.only(entry -> entry.fiesta() == null);
		MinedShafts pool = gemPool.only(entry -> true);
		FiestaScale.Perks perks = perks(in.typed(), data);
		Map<NumberId, Map<State, StateNum>> out = new EnumMap<>(NumberId.class);
		out.put(NumberId.GEMS_PER_BLOCK, resolveStates(NumberId.GEMS_PER_BLOCK, 1, gems, roughPerBlock(gemPool), in.typed(),
				state -> data.start(NumberId.GEMS_PER_BLOCK.key()) * FiestaScale.fortune(state, data),
				(from, to, value, typed) -> FiestaScale.byFortune(value, from, to, data)));
		out.put(NumberId.OTHER, resolveStates(NumberId.OTHER, 1, other, otherPerMinute(pool, in.values()), in.typed(),
				state -> data.start(NumberId.OTHER.key()), (from, to, value, typed) -> {
					if (typed) return value;
					Tracked scaled = otherScaled(shafts.get(from), in.values(), from, to, in.glossy(), perks, data);
					return scaled == null ? Double.NaN : scaled.value();
				}));
		drops.forEach((state, found) -> {
			StateNum num = out.get(NumberId.OTHER).get(state);
			if (num.num().source() == Source.TRACKED && !num.pool()) out.get(NumberId.OTHER).put(state, num.withDrops(found.drops()));
		});
		out.put(NumberId.COINS_PER_SPAWN, resolveStates(NumberId.COINS_PER_SPAWN, MIN_SPAWNS, coins, coinsPerSpawn(in, entry -> entry.fiesta() == null),
				in.typed(), state -> data.start(NumberId.COINS_PER_SPAWN.key()) * FiestaScale.fortune(state, data), (from, to, value, typed) -> {
					if (typed) return FiestaScale.byFortune(value, from, to, data);
					Predicate<JournalEntry> spawns = entry -> entry.fiesta() != null && flasks.stateOf(entry) == from;
					double glossy = anyCoinsPerSpawn(in, spawns, only(ShaftValue.GLOSSY, in.outside())).value();
					double mineral = anyCoinsPerSpawn(in, spawns, only(FiestaScale.MINERAL, in.outside())).value();
					return FiestaScale.coinsPerSpawn(value, glossy, mineral, from, to, perks, data);
				}));
		if (in.state() == null) return new States(out, Set.of());
		Set<JournalEntry> used = Collections.newSetFromMap(new IdentityHashMap<>());
		used.addAll(used(out.get(NumberId.GEMS_PER_BLOCK).get(in.state()), in.state(), gemShafts, gemPool));
		used.addAll(used(out.get(NumberId.OTHER).get(in.state()), in.state(), shafts, pool));
		return new States(out, used);
	}

	private static Set<JournalEntry> used(StateNum num, State now, Map<State, MinedShafts> shafts, MinedShafts pool) {
		if (num.num().source() == Source.SET) return Set.of();
		if (num.pool()) return pool.used();
		Set<JournalEntry> used = Collections.newSetFromMap(new IdentityHashMap<>());
		used.addAll(shafts.get(now).used());
		num.from().forEach(from -> used.addAll(shafts.get(from).used()));
		return used;
	}

	static FiestaScale.Perks perks(Map<String, Double> typed, GameData data) {
		return new FiestaScale.Perks(level(NumberId.REFINED_MIND, typed, data), level(NumberId.GLOSSY_FORTUNE, typed, data));
	}

	private static double level(NumberId id, Map<String, Double> typed, GameData data) {
		Double set = typed.get(id.key());
		return set != null && id.valid(set) ? set : data.start(id.key());
	}

	static boolean behindState(JournalEntry entry, YourNumbers numbers, NumberId id) {
		State now = numbers.fiesta().now();
		if (now == null) return true;
		if (entry.fiesta() != null) return numbers.fiesta().flasks().stateOf(entry) == now;
		Map<State, YourNumbers.StateNum> byState = numbers.fiesta().of(id);
		return byState != null && byState.get(now) != null && byState.get(now).pool();
	}

	private interface Scale {
		double to(State from, State to, double value, boolean typed);
	}

	private record Donor(double value, int count, String unit, List<State> from, boolean typed) {
		Num num() {
			return new Num(value, Source.CALCULATED, null, count, unit);
		}

		Mixed beside(int own, int full) {
			return new Mixed(value, typed ? full - own : Math.min(count, full - own), full);
		}
	}

	// first one a state has: typed, its own mixed with the other states, the others scaled to it,
	// shafts from before the Fiesta was saved, the starting value
	private static Map<State, StateNum> resolveStates(NumberId id, int min, Map<State, Tracked> tracked, Tracked trackedPool, Map<String, Double> typed,
			ToDoubleFunction<State> start, Scale scale) {
		Map<State, Tracked> own = new EnumMap<>(State.class);
		tracked.forEach((state, value) -> {
			if (usable(id, value) != null) own.put(state, value);
		});
		Tracked pool = usable(id, finite(trackedPool));
		Map<State, StateNum> out = new EnumMap<>(State.class);
		for (State state : State.values()) {
			Tracked few = own.get(state);
			Tracked mine = few != null && few.covered() >= min ? few : null;
			Donor donor = mine != null && mine.covered() >= full(id) ? null : donor(id, state, mine != null ? 1 : min, own, typed, scale);
			Double set = typed(typed, id, state);
			if (set != null) {
				Num num = num(set, Source.SET, mine);
				out.put(state, new StateNum(mine == null || donor == null ? num : mixed(id, mine, donor, Source.SET).withValue(set)));
			} else if (mine != null) {
				out.put(state, donor == null ? new StateNum(num(mine.value(), Source.TRACKED, mine))
						: new StateNum(mixed(id, mine, donor, Source.TRACKED), donor.from(), false));
			} else if (donor != null) {
				out.put(state, new StateNum(few == null ? donor.num() : mixed(id, few, donor, Source.CALCULATED), donor.from(), false));
			} else if (pool != null) {
				out.put(state, new StateNum(num(pool.value(), Source.TRACKED, pool), List.of(), true));
			} else {
				out.put(state, new StateNum(new Num(start.applyAsDouble(state), Source.START, null, 0, null).withRejected(rejected(id, finite(trackedPool)))));
			}
		}
		tracked.forEach((state, value) -> {
			Rejected rejected = value.covered() < min ? null : rejected(id, value);
			if (rejected != null) out.put(state, out.get(state).withNum(out.get(state).num().withRejected(rejected)));
		});
		return out;
	}

	private static Num mixed(NumberId id, Tracked own, Donor donor, Source source) {
		Mixed mix = donor.beside(own.covered(), full(id));
		return new Num(mix.value(own.value(), own.covered()), source, own.own(), own.covered(), own.unit(), mix, null, own.older());
	}

	private static Donor donor(NumberId id, State state, int min, Map<State, Tracked> own, Map<String, Double> typed, Scale scale) {
		Donor set = typedDonor(id, state, typed, scale);
		if (set != null) return set;
		double sum = 0;
		int count = 0;
		String unit = null;
		List<State> from = new ArrayList<>();
		for (State other : State.values()) {
			Tracked theirs = own.get(other);
			if (other == state || theirs == null || typed(typed, id, other) != null) continue;
			double value = scale.to(other, state, theirs.value(), false);
			if (!id.validTracked(value)) continue;
			sum += value * theirs.covered();
			count += theirs.covered();
			unit = theirs.unit();
			from.add(other);
		}
		return count < min ? null : new Donor(sum / count, count, unit, List.copyOf(from), false);
	}

	private static Donor typedDonor(NumberId id, State state, Map<String, Double> typed, Scale scale) {
		Donor found = null;
		for (State other : State.values()) {
			Double set = other == state ? null : typed(typed, id, other);
			if (set == null) continue;
			double value = scale.to(other, state, set, true);
			boolean better = found == null || id == NumberId.COINS_PER_SPAWN && state != State.NONE && found.from().contains(State.NONE);
			if (better && Valid.atLeastZero(value)) found = new Donor(value, 0, null, List.of(other), true);
		}
		return found;
	}

	private static Double typed(Map<String, Double> typed, NumberId id, State state) {
		Double value = typed.get(Fiesta.typedKey(id, state));
		return value != null && Double.isFinite(value) ? value : null;
	}

	private static Tracked finite(Tracked value) {
		return value != null && Double.isFinite(value.value()) ? value : null;
	}

	private static Tracked usable(NumberId id, Tracked value) {
		return value != null && !value.cut() && id.validTracked(value.value()) ? value : null;
	}

	private static Rejected rejected(NumberId id, Tracked value) {
		return value == null || usable(id, value) != null ? null : new Rejected(value.value(), value.basis(), value.unit());
	}

	private static void put(Map<State, Tracked> tracked, State state, Tracked value) {
		if (finite(value) != null) tracked.put(state, value);
	}

	private static Num num(double value, Source source, Tracked tracked) {
		return tracked == null ? new Num(value, source, null, 0, null) : new Num(value, source, tracked.own(), tracked.basis(), tracked.unit(), null, null, tracked.older());
	}

	public static boolean mined(JournalEntry entry) {
		return mined(entry, GameData.defaults());
	}

	static boolean mined(JournalEntry entry, GameData data) {
		MiningStats mining = entry.mining();
		if (entry.gems() == null || Efficiency.record(mining) == null || mining.blocks() + mining.spread() <= 0) return false;
		GameData.Gem gem = data.gemOfBlock(mining.block());
		// entries without blockTicks are old ones that missed blocks and counted stone in their ticks
		return mining.blockTicks() != null && gem != null && gem.code().equals(entry.shaftType());
	}

	private static void put(Map<NumberId, Tracked> tracked, NumberId id, Tracked value) {
		if (finite(value) != null) tracked.put(id, value);
	}

	private static Num resolve(NumberId id, Tracked tracked, Map<String, Double> typed, double fallback, Source fallbackSource) {
		Tracked mine = usable(id, tracked);
		Double set = typed.get(id.key());
		Num num = set != null && Double.isFinite(set) ? num(set, Source.SET, mine)
				: mine != null ? num(mine.value(), Source.TRACKED, mine) : new Num(fallback, fallbackSource, null, 0, null);
		return num.withRejected(rejected(id, tracked));
	}

	private static Num resolve(NumberId id, Tracked tracked, Map<String, Double> typed, double start) {
		return resolve(id, tracked, typed, start, Source.START);
	}

	private static Tracked averageSpawn(Input in) {
		List<JournalEntry> found = spawns(in).timed();
		if (found.size() < MIN_SPAWNS) found = in.teaching(StatsRange.flat(in.sessions(), SessionSummary::entries)).stream().filter(Valid::timed).toList();
		if (found.size() < MIN_SPAWNS) return null;
		return new Tracked(found.stream().mapToLong(JournalEntry::searchMillis).average().orElseThrow() / 1000, found.size(), "spawns");
	}

	private static Tracked middleSpawn(Input in) {
		List<Double> perSession = new ArrayList<>();
		List<Double> all = new ArrayList<>();
		int counted = 0;
		for (SessionSummary session : in.sessions()) {
			List<Double> spawns = new ArrayList<>();
			for (JournalEntry entry : in.teaching(session.entries())) {
				if (Valid.timed(entry)) spawns.add(entry.searchMillis() / 1000.0);
			}
			all.addAll(spawns);
			if (spawns.size() >= MIN_SESSION_SPAWNS) {
				perSession.add(Stats.median(spawns));
				counted += spawns.size();
			}
		}
		if (!perSession.isEmpty()) return new Tracked(Stats.median(perSession), counted, "spawns");
		return all.size() >= MIN_SPAWNS ? new Tracked(Stats.median(all), all.size(), "spawns") : null;
	}

	private static boolean paused(SessionSummary session, long from, long to) {
		for (BreakEntry pause : session.breaks()) {
			if (!pause.paused() && pause.to() - pause.from() > Breaks.BREAK_MILLIS && pause.from() < to && pause.to() > from) return true;
		}
		return false;
	}

	private static boolean gap(Input in, JournalEntry before, JournalEntry entry) {
		return in.teaches(before) && in.teaches(entry) && Valid.gap(before, entry);
	}

	private static Tracked notMining(Input in, double start, Map<NumberId, Mixed> mixes) {
		List<Double> found = new ArrayList<>();
		for (SessionSummary session : in.sessions()) {
			List<JournalEntry> entries = session.entries();
			for (int i = 1; i < entries.size(); i++) {
				JournalEntry before = entries.get(i - 1);
				JournalEntry entry = entries.get(i);
				if (before.durationMillis() >= SKIPPED_MILLIS || !gap(in, before, entry)) continue;
				if (paused(session, before.endedAt(), entry.enteredAt())) continue;
				long cycle = entry.enteredAt() - before.enteredAt();
				long rest = cycle - entry.searchMillis();
				if (cycle <= MAX_CYCLE_MILLIS && rest >= 0) found.add(rest / 1000.0);
			}
		}
		return found.isEmpty() ? null : mixed(NumberId.NOT_MINING, Stats.median(found), found.size(), start, "spawns", mixes);
	}

	private static Tracked backMined(Input in, double start, Map<NumberId, Mixed> mixes) {
		List<Double> found = new ArrayList<>();
		for (SessionSummary session : in.sessions()) {
			List<JournalEntry> entries = session.entries();
			for (int i = 1; i < entries.size(); i++) {
				JournalEntry before = entries.get(i - 1);
				JournalEntry entry = entries.get(i);
				if (before.durationMillis() < Efficiency.RECORD_MILLIS || !gap(in, before, entry)) continue;
				if (paused(session, before.endedAt(), entry.enteredAt())) continue;
				long rest = entry.enteredAt() - before.endedAt() - entry.searchMillis();
				if (rest >= 0 && rest <= MAX_CYCLE_MILLIS) found.add(rest / 1000.0);
			}
		}
		return found.isEmpty() ? null : mixed(NumberId.BACK_MINED, Stats.median(found), found.size(), start, "shafts", mixes);
	}

	private static Tracked coinsPerSpawn(Input in) {
		return coinsPerSpawn(in, entry -> true);
	}

	private static Tracked coinsPerSpawn(Input in, Predicate<JournalEntry> counts) {
		return coinsPerSpawn(in, counts, in.outside());
	}

	private static Function<MiningEntry, Double> only(String item, Function<MiningEntry, Double> outside) {
		return entry -> {
			Long count = entry.items().get(item);
			return count == null ? null : outside.apply(new MiningEntry(entry.version(), entry.sessionId(), entry.at(), Map.of(item, count),
					entry.estimated(), entry.prices()));
		};
	}

	private record Tunnel(MiningEntry mined, JournalEntry spawn, int session) {
	}

	private record Spawns(List<JournalEntry> timed, List<Tunnel> tunnel) {
	}

	private record SpawnCoins(double coins, int spawns, int covered) {
	}

	private static Tracked coinsPerSpawn(Input in, Predicate<JournalEntry> counts, Function<MiningEntry, Double> outside) {
		Tracked found = anyCoinsPerSpawn(in, counts, outside);
		return found != null && found.covered() >= MIN_SPAWNS ? found : null;
	}

	private static Tracked anyCoinsPerSpawn(Input in, Predicate<JournalEntry> counts, Function<MiningEntry, Double> outside) {
		SpawnCoins found = spawnCoins(in, counts, outside);
		if (found.covered() == 0) return null;
		double value = found.coins() / found.spawns();
		return new Tracked(value, found.spawns(), "spawns", value, found.covered(), false, false);
	}

	private static Spawns spawns(Input in) {
		List<JournalEntry> timed = new ArrayList<>();
		List<Tunnel> tunnel = new ArrayList<>();
		int drawn = 0;
		for (SessionSummary session : in.sessions()) {
			int at = drawn++;
			if (session.mining().isEmpty() || session.entries().isEmpty()) continue;
			List<JournalEntry> shafts = session.entries().stream().sorted(Comparator.comparingLong(JournalEntry::enteredAt)).toList();
			List<Tunnel> found = new ArrayList<>();
			Set<JournalEntry> spoiled = Collections.newSetFromMap(new IdentityHashMap<>());
			Map<JournalEntry, List<MiningEntry>> lines = new IdentityHashMap<>();
			for (MiningEntry entry : session.mining()) {
				JournalEntry shaft = shafts.stream().filter(entry::before).findFirst().orElse(null);
				if (shaft == null) continue;
				found.add(new Tunnel(entry, shaft, at));
				lines.computeIfAbsent(shaft, s -> new ArrayList<>()).add(entry);
				Double value = in.outside().apply(entry);
				if (value != null && !Valid.atLeastZero(value)) spoiled.add(shaft);
			}
			lines.forEach((shaft, mined) -> {
				if (Valid.timed(shaft) && !wholeSpawn(shaft, mined, in.patterns())) spoiled.add(shaft);
			});
			Predicate<JournalEntry> counted = shaft -> Valid.timed(shaft) && in.teaches(shaft) && !spoiled.contains(shaft);
			shafts.stream().filter(counted).forEach(timed::add);
			found.stream().filter(t -> counted.test(t.spawn())).forEach(tunnel::add);
		}
		return new Spawns(timed, tunnel);
	}

	private static boolean wholeSpawn(JournalEntry shaft, List<MiningEntry> lines, TextPatterns patterns) {
		long mined = 0;
		int blocks = 0;
		int withoutGems = 0;
		for (MiningEntry line : lines) {
			if (line.minedMillis() != null) mined += line.minedMillis();
			if (line.blocks() == null) continue;
			blocks += line.blocks();
			// a full sack sends the gems to the stash without a message, so the time is there and the coins aren't
			if (GemYield.fineByGem(line.items(), patterns).isEmpty()) withoutGems += line.blocks();
		}
		// mined longer than the timer ran: a portal before this one wasn't entered, which only restarts the timer
		return withoutGems * 2 <= blocks && mined <= shaft.searchMillis() + TIMER_SLACK_MILLIS;
	}

	private static SpawnCoins spawnCoins(Input in, Predicate<JournalEntry> counts, Function<MiningEntry, Double> outside) {
		Spawns spawns = spawns(in);
		double coins = 0;
		int covered = 0;
		int session = -1;
		Set<JournalEntry> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Tunnel tunnel : spawns.tunnel()) {
			// Unsure can draw a session twice, then its spawns count twice too
			if (tunnel.session() != session) seen.clear();
			session = tunnel.session();
			if (!counts.test(tunnel.spawn())) continue;
			Double value = outside.apply(tunnel.mined());
			if (value != null) coins += Valid.atLeastZero(value) ? value : Double.NaN;
			Double all = in.outside().apply(tunnel.mined());
			if (all != null && all > 0 && seen.add(tunnel.spawn())) covered++;
		}
		return new SpawnCoins(coins, (int) spawns.timed().stream().filter(counts).count(), covered);
	}

	private static Tracked efficiency(MinedShafts mined, GameData data) {
		Tracked found = middle(mined, e -> Valid.efficiency(e.mining(), data));
		if (found != null) return found;
		Tracked cut = middle(mined, e -> Valid.measured(e.mining(), data));
		return cut == null ? null : cut.asCut();
	}

	private static Tracked roughPerBlock(MinedShafts mined) {
		// with a full sack the rest goes to the stash without a message, so those shafts read too low
		Tracked found = middle(mined, e -> e.sackFull() || !NumberId.FLAWED.validTracked(e.flawedShare()) ? null : roughPerBlock(e));
		if (found != null) return found;
		Tracked cut = middle(mined, Learner::roughPerBlock);
		return cut == null ? null : cut.asCut();
	}

	private static Double roughPerBlock(JournalEntry entry) {
		if (!Valid.gems(entry) || !Valid.blocks(entry.mining())) return null;
		double perTier = GemYield.RECIPE;
		return entry.gems().fineEquivalent() * perTier * perTier / (blocks(entry) * (1 + (perTier - 1) * entry.flawedShare()));
	}

	static List<JournalEntry> allGems(List<JournalEntry> mined) {
		List<JournalEntry> valid = mined.stream().filter(Valid::gems).toList();
		List<JournalEntry> whole = valid.stream().filter(e -> !e.sackFull()).toList();
		return whole.isEmpty() ? valid : whole;
	}

	private static Tracked otherPerMinute(MinedShafts mined, Function<JournalEntry, ShaftValue> values) {
		return middle(mined, entry -> {
			ShaftValue value = values.apply(entry);
			return value == null ? null : perMinute(entry, OTHER_PARTS.stream().mapToDouble(value::total).sum());
		});
	}

	private record OtherDrops(Tracked tracked, FiestaDrops drops) {
	}

	// Glossy and Refined Minerals are rare and worth a lot, a median over 5 shafts is luck,
	// so they are an average per block over every shaft of that state
	private static OtherDrops fiestaOther(MinedShafts mined, Function<JournalEntry, ShaftValue> values) {
		Function<JournalEntry, Double> rest = entry -> {
			ShaftValue value = values.apply(entry);
			if (value == null || !Valid.blocks(entry.mining()) || !Valid.atLeastZero(otherCoins(value, true))) return null;
			return perMinute(entry, otherCoins(value, false));
		};
		Tracked middle = middle(mined, rest);
		if (middle == null) return null;
		double coins = 0;
		double blocks = 0;
		int shafts = 0;
		for (JournalEntry entry : mined.ever()) {
			if (!teaches(rest.apply(entry))) continue;
			coins += otherCoins(values.apply(entry), true);
			blocks += blocks(entry);
			shafts++;
		}
		double pace = middle(mined, entry -> teaches(rest.apply(entry)) ? perMinute(entry, blocks(entry)) : null).value();
		FiestaDrops drops = new FiestaDrops(middle.value(), coins / blocks, pace, shafts);
		double value = drops.total();
		return new OtherDrops(new Tracked(value, middle.basis(), middle.unit(), value).withOlder(middle.older()), drops);
	}

	private static double otherCoins(ShaftValue value, boolean fiesta) {
		return otherCoins(value, l -> (l.part() == Part.GLOSSY || l.item().equals(FiestaScale.MINERAL)) == fiesta);
	}

	private static double otherCoins(ShaftValue value, Predicate<ShaftValue.Line> counts) {
		return value.lines().stream().filter(l -> l.coins() != null && OTHER_PARTS.contains(l.part())).filter(counts).mapToDouble(ShaftValue.Line::coins).sum();
	}

	private static double mineralPerBlock(MinedShafts mined, Function<JournalEntry, ShaftValue> values) {
		double coins = 0;
		double blocks = 0;
		for (JournalEntry entry : mined.ever()) {
			ShaftValue value = values.apply(entry);
			if (value == null || !Valid.blocks(entry.mining())) continue;
			double mineral = otherCoins(value, l -> l.item().equals(FiestaScale.MINERAL));
			if (!teaches(perMinute(entry, otherCoins(value, false))) || !Valid.atLeastZero(mineral)) continue;
			coins += mineral;
			blocks += blocks(entry);
		}
		return blocks == 0 ? 0 : coins / blocks;
	}

	private static int blocks(JournalEntry entry) {
		return entry.mining().blocks() + entry.mining().spread();
	}

	private static Tracked otherScaled(MinedShafts donor, Function<JournalEntry, ShaftValue> values, State from, State to, Double glossy,
			FiestaScale.Perks perks, GameData data) {
		if (glossy != null && !Valid.atLeastZero(glossy)) return null;
		double mineral = from == State.NONE || to == State.NONE ? 0 : mineralPerBlock(donor, values);
		return middle(donor, entry -> {
			ShaftValue value = values.apply(entry);
			if (value == null || !Valid.blocks(entry.mining())) return null;
			double coins = otherCoins(value, false) + blocks(entry) * mineral;
			GameData.Gem gem = data.gem(entry.shaftType());
			if (gem != null && glossy != null) {
				coins += blocks(entry) * FiestaScale.glossyPerBlock(gem, to, perks, data) * glossy;
			}
			return perMinute(entry, coins);
		});
	}

	private static Double perMinute(JournalEntry entry, double coins) {
		return Valid.duration(entry) && Valid.atLeastZero(coins) ? coins / (entry.durationMillis() / 60_000.0) : null;
	}

	private static Tracked corpseLoot(List<JournalEntry> entries, Function<JournalEntry, ShaftValue> values, Predicate<String> type, int min) {
		double sum = 0;
		int count = 0;
		for (JournalEntry entry : entries) {
			if (entry.loots().stream().noneMatch(l -> type.test(l.type()))) continue;
			ShaftValue value = values.apply(entry);
			if (value == null) continue;
			for (ShaftValue.CorpseValue corpse : value.corpses()) {
				if (!type.test(corpse.type()) || !Valid.atLeastZero(corpse.loot())) continue;
				sum += corpse.averageLoot();
				count++;
			}
		}
		return count >= min ? new Tracked(sum / count, count, "corpses") : null;
	}

	static boolean isKeyCorpse(String type) {
		return CorpseType.KEY_LOOT.contains(CorpseType.of(type));
	}

	private static Tracked extraRoll(List<JournalEntry> entries) {
		int loots = 0;
		int bonus = 0;
		for (JournalEntry entry : entries) {
			for (var loot : entry.loots()) {
				loots++;
				if (loot.bonusDrop()) bonus++;
			}
		}
		return loots >= MIN_LOOTS ? new Tracked((double) bonus / loots, loots, "corpses") : null;
	}

	private record Portals(Map<String, int[]> byGem, int total) {
		String most(GameData data) {
			String best = null;
			for (GameData.Gem gem : data.gems()) {
				int[] counts = byGem.get(gem.code());
				if (counts != null && (best == null || counts[0] > byGem.get(best)[0])) best = gem.code();
			}
			return best;
		}
	}

	private static Portals portals(List<JournalEntry> entries, GameData data) {
		Map<String, int[]> byGem = new HashMap<>();
		int total = 0;
		for (JournalEntry entry : entries) {
			GameData.Gem gem = data.gemOfBlock(entry.spawnBlock());
			if (gem == null) continue;
			total++;
			int[] counts = byGem.computeIfAbsent(gem.code(), code -> new int[2]);
			counts[0]++;
			if (gem.code().equals(entry.shaftType())) counts[1]++;
		}
		return new Portals(byGem, total);
	}

	static String spawnGem(List<MiningEntry> mining, TextPatterns patterns, GameData data) {
		Map<String, Double> fine = new HashMap<>();
		for (MiningEntry entry : mining) GemYield.fineByGem(entry.items(), patterns).forEach((gem, count) -> fine.merge(gem, count, Double::sum));
		return fine.entrySet().stream().max(Map.Entry.comparingByValue())
				.map(e -> data.gemByName(e.getKey())).map(GameData.Gem::code).orElse(null);
	}

	static boolean corpseShaft(JournalEntry entry) {
		String type = entry.shaftType();
		// Vanguard shafts always have 1 corpse, and Littlefoot never had an extra one so far
		return type != null && !type.equals("FAIR") && !type.equals("LITT");
	}

	static int timedSpawns(Input in) {
		int count = 0;
		for (SessionSummary session : in.sessions()) {
			for (JournalEntry entry : in.teaching(session.entries())) if (Valid.timed(entry)) count++;
		}
		return count;
	}

	static int coinSpawns(Input in, PerState fiesta) {
		if (fiesta.now() == null) return spawnCoins(in, entry -> true, in.outside()).covered();
		int most = spawnCoins(in, entry -> entry.fiesta() == null, in.outside()).covered();
		for (State state : State.values()) {
			most = Math.max(most, spawnCoins(in, entry -> entry.fiesta() != null && fiesta.flasks().stateOf(entry) == state, in.outside()).covered());
		}
		return most;
	}

	private static void corpseRules(List<JournalEntry> entries, Map<NumberId, Tracked> tracked, GameData data, Map<NumberId, Mixed> mixes) {
		int shafts = 0;
		int extra = 0;
		int lapis = 0;
		int corpses = 0;
		for (JournalEntry entry : entries) {
			// every shaft has a corpse, none means you left before the tab list showed them
			if (!corpseShaft(entry) || CorpseCounts.of(entry).isEmpty()) continue;
			shafts++;
			if (entry.extraCorpses() > 0) extra++;
			for (Map.Entry<String, CorpseCount> count : CorpseCounts.of(entry).entrySet()) {
				if (count.getKey().equals(CorpseType.VANGUARD.label())) continue;
				corpses += count.getValue().total();
				if (count.getKey().equals(CorpseType.LAPIS.label())) lapis += count.getValue().total();
			}
		}
		if (shafts > 0) put(tracked, NumberId.EXTRA_CORPSE, mixed(NumberId.EXTRA_CORPSE, (double) extra / shafts, shafts,
				data.start(NumberId.EXTRA_CORPSE.key()), "shafts", mixes));
		if (corpses > 0) put(tracked, NumberId.LAPIS_SHARE, mixed(NumberId.LAPIS_SHARE, (double) lapis / corpses, corpses,
				data.start(NumberId.LAPIS_SHARE.key()), "corpses", mixes));
	}

	private static Speed ticks(MinedShafts shafts, long patchStart, Map<String, Double> typed, GameData data,
			Map<NumberId, Num> out) {
		Function<JournalEntry, TickRead> read = entry -> TickRead.of(entry, patchStart, data);
		Predicate<JournalEntry> tracked = entry -> read.apply(entry) != null && read.apply(entry).tracked();
		boolean ticksSeen = shafts.window().stream().anyMatch(entry -> read.apply(entry) != null);
		List<TickRead> newest = shafts.window().stream().noneMatch(tracked) ? List.of() : shafts.pick(tracked).shafts().stream()
				.sorted(Comparator.comparingLong(JournalEntry::enteredAt).reversed()).limit(Layouts.LAST_SHAFTS).map(read).toList();
		List<TickRead> most = TickRead.most(newest);
		SpeedRange now = TickRead.range(most, data);
		Map<Integer, List<Double>> byStrength = new HashMap<>();
		Map<Integer, List<Double>> cut = new HashMap<>();
		Set<Integer> valid = new HashSet<>();
		if (ticksSeen) {
			for (int i = shafts.ever().size() - 1; i >= 0; i--) {
				TickRead found = read.apply(shafts.ever().get(i));
				if (found == null) continue;
				if (found.tracked()) valid.add(found.strength());
				if (found.tracked() && !found.range().touches(now)) continue;
				List<Double> ticks = (found.tracked() ? byStrength : cut).computeIfAbsent(found.strength(), s -> new ArrayList<>());
				if (ticks.size() < Layouts.LAST_SHAFTS) ticks.add(found.ticks());
			}
		}
		if (now != null) cut.keySet().removeAll(valid);
		Map<Integer, Double> medians = new HashMap<>();
		byStrength.forEach((strength, found) -> medians.put(strength, Stats.median(found)));
		List<SpeedRange> own = new ArrayList<>();
		int basis = 0;
		for (int strength : data.strengths()) {
			Double set = typed.get(YourNumbers.ticksOf(strength).key());
			List<Double> found = byStrength.get(strength);
			if (set != null && Double.isFinite(set)) {
				own.add(SpeedRange.of(strength, set, data));
				basis++;
			} else if (found != null) {
				own.add(SpeedRange.of(strength, found, data));
				basis += found.size();
			}
		}
		SpeedRange range = SpeedRange.overlap(own);
		if (range == null && now != null) {
			range = now;
			basis = most.size();
		}
		if (range == null && !own.isEmpty()) range = own.getFirst();
		double speed = range == null ? data.start("speed") : range.middle(data);
		for (int strength : data.strengths()) {
			NumberId id = YourNumbers.ticksOf(strength);
			List<Double> found = byStrength.get(strength);
			Tracked mine = found != null ? new Tracked(medians.get(strength), found.size(), "shafts")
					: cut.containsKey(strength) ? Tracked.cut(cut.get(strength)) : null;
			double bySpeed = data.ticks(strength, speed);
			Num num = range != null && id.validTracked(bySpeed) ? resolve(id, mine, typed, bySpeed, Source.CALCULATED)
					: resolve(id, mine, typed, data.ticks(strength, data.start("speed")));
			out.put(id, num);
			if (range == null || range.low() == range.high() || num.source() != Source.CALCULATED) continue;
			double fast = data.ticks(strength, range.high());
			// low itself isn't in the range, there the ticks already round one up
			double slow = data.ticks(strength, range.low() * (1 + 1e-9));
			if (slow - fast >= OPEN_TICKS) out.put(id, num.withDetail(new Open(fast, slow)));
		}
		out.put(NumberId.BOOST_TICKS, resolve(NumberId.BOOST_TICKS, boostTicks(shafts, patchStart, data), typed, data.start(NumberId.BOOST_TICKS.key())));
		if (range == null) return new Speed(new Num(speed, Source.START, null, 0, null), data.fractionalTicks());
		return new Speed(new Num(speed, Source.CALCULATED, null, basis, "shafts"), range.low(), range.high(), data.fractionalTicks());
	}

	private static Tracked boostTicks(MinedShafts shafts, long patchStart, GameData data) {
		int strongest = data.strengths().getFirst();
		return middle(shafts, entry -> {
			GameData.Gem gem = data.gem(entry.shaftType());
			Double ticks = data.read(entry.mining()).boostTicks();
			// no min_ticks check, measured averages in boost go under it
			return entry.enteredAt() >= patchStart && gem != null && gem.strength() == strongest && ticks != null && ticks > 0 ? ticks : null;
		});
	}

	private record TickRead(int strength, double ticks, SpeedRange range, boolean tracked) {
		static TickRead of(JournalEntry entry, long patchStart, GameData data) {
			GameData.Gem gem = data.gem(entry.shaftType());
			Double shown = data.read(entry.mining()).shownTicks();
			if (entry.enteredAt() < patchStart || gem == null || !Valid.ticks(shown, data)) return null;
			return new TickRead(gem.strength(), shown, SpeedRange.of(gem.strength(), shown, data), YourNumbers.ticksOf(gem.strength()).validTracked(shown));
		}

		// the speed most shafts agree on, so one odd shaft can't set it. newest has a bit per shaft,
		// newest first: on a tie the higher one has the newer shafts
		static List<TickRead> most(List<TickRead> newestFirst) {
			List<TickRead> best = List.of();
			int bestNewest = 0;
			for (TickRead start : newestFirst) {
				double speed = start.range().low();
				List<TickRead> group = new ArrayList<>();
				int newest = 0;
				for (TickRead read : newestFirst) {
					boolean in = read.range().low() <= speed && speed <= read.range().high();
					newest = newest * 2 + (in ? 1 : 0);
					if (in) group.add(read);
				}
				if (group.size() < best.size() || group.size() == best.size() && newest <= bestNewest) continue;
				best = group;
				bestNewest = newest;
			}
			return best;
		}

		static SpeedRange range(List<TickRead> group, GameData data) {
			if (group.isEmpty()) return null;
			Map<Integer, List<Double>> byStrength = new HashMap<>();
			for (TickRead read : group) byStrength.computeIfAbsent(read.strength(), s -> new ArrayList<>()).add(read.ticks());
			List<SpeedRange> ranges = new ArrayList<>();
			byStrength.forEach((strength, ticks) -> ranges.add(SpeedRange.of(strength, ticks, data)));
			double low = ranges.stream().mapToDouble(SpeedRange::low).max().orElseThrow();
			double high = ranges.stream().mapToDouble(SpeedRange::high).min().orElseThrow();
			return new SpeedRange(Math.min(low, high), high);
		}
	}

	private static Tracked perCorpse(MinedShafts mined, GameData data) {
		Picked known = mined.pick(e -> e.perfection() != null && Valid.atLeastZero(e.perfection()));
		if (known.shafts().isEmpty()) return null;
		double avg = known.shafts().stream().mapToDouble(JournalEntry::perfection).average().orElseThrow();
		return new Tracked(data.sharePerCorpse(avg), known.shafts().size(), "shafts").withOlder(known.older());
	}

	private static double base(JournalEntry entry, GameData data, double unknown) {
		double each = entry.perfection() == null || !Valid.atLeastZero(entry.perfection()) ? unknown : data.sharePerCorpse(entry.perfection());
		return Math.max(0, entry.flawedShare() - each / 100 * CorpseCounts.looted(CorpseCounts.of(entry)));
	}

	static List<Double> bases(List<JournalEntry> mined, GameData data, double unknown) {
		List<JournalEntry> valid = mined.stream().filter(e -> Valid.gems(e) && NumberId.FLAWED.validTracked(base(e, data, unknown))).toList();
		return allGems(valid.isEmpty() ? mined : valid).stream().map(e -> base(e, data, unknown)).toList();
	}

	static List<Double> bases(List<JournalEntry> mined, Map<String, Double> typed, GameData data) {
		return bases(mined, data, unknownPet(perCorpse(new MinedShafts(mined, mined, 0), data), typed, data));
	}

	// tracked before typed: a typed golem is a what if, these shafts were mined with your real one
	private static double unknownPet(Tracked perCorpse, Map<String, Double> typed, GameData data) {
		if (perCorpse != null) return perCorpse.value();
		return resolve(NumberId.PRISTINE_PER_CORPSE, null, typed, data.sharePerCorpse()).value();
	}

	private static void flawed(MinedShafts mined, Map<String, Double> typed, GameData data, double unknown, Map<NumberId, Num> out) {
		Predicate<JournalEntry> valid = e -> Valid.gems(e) && NumberId.FLAWED.validTracked(base(e, data, unknown));
		Picked picked = mined.pick(e -> valid.test(e) && !e.sackFull(), valid);
		if (picked.shafts().isEmpty()) picked = mined.pick(Valid::gems);
		List<Double> bases = bases(picked.shafts(), data, unknown);
		Tracked base = bases.isEmpty() ? null : new Tracked(Stats.median(bases), bases.size(), "shafts").withOlder(picked.older());
		out.put(NumberId.FLAWED, resolve(NumberId.FLAWED, base, typed, data.start(NumberId.FLAWED.key())));
	}

	private static double share(double part, double of) {
		return of <= 0 ? 0 : part / of;
	}

	private static Tracked middle(MinedShafts mined, Function<JournalEntry, Double> value) {
		Picked picked = mined.pick(e -> teaches(value.apply(e)));
		if (picked.shafts().isEmpty()) return null;
		return new Tracked(Stats.median(picked.shafts().stream().map(value).toList()), picked.shafts().size(), "shafts").withOlder(picked.older());
	}

	static boolean teaches(Double value) {
		return value != null && Double.isFinite(value);
	}
}
