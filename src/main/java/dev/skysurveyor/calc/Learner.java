package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.PerState;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.calc.YourNumbers.StateNum;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.TextPatterns;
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

// ur numbers from the journal in a range, typed ones on top (Docs/calculator-design.md)
public final class Learner {
	// display choices: what a number needs before it counts as tracked
	static final int MIN_SPAWNS = 5;
	static final int MIN_SHAFTS = 10;
	static final int MIN_CORPSES = 5;
	static final int MIN_LOOTS = 20;
	// nick, 2026-11-25: own average from 20 corpses of the type
	static final int MIN_KEY_CORPSES = 20;
	static final int MIN_FIT_SHAFTS = 8;
	static final int MIN_BACK = 3;
	// a session w/ fewer spawns is left out of the average spawn, display choice
	static final int MIN_SESSION_SPAWNS = 5;
	// under 2 min inside = skipped, the journals mined rule (research/10 section 1)
	static final long SKIPPED_MILLIS = 120_000;
	// entry to entry longer than this is a break, not a cycle. display choice
	static final long MAX_CYCLE_MILLIS = 600_000;
	// most a looted corpse can add, display choice to keep a bad fit sane
	static final double MAX_PER_CORPSE = 3;
	// a shaft needs this many blocks in boost to say what u lose per block, and the answer stays under the max. display choices
	static final int MIN_BOOST_BLOCKS = 50;
	static final double MAX_LOST_TICKS = 10;

	private Learner() {
	}

	// sessions = the range, newest first. values + outside = coins at the players price settings
	// allTime = every shaft whatever the range, for the corpse odds. null = the range
	// state = the fiesta state right now, null = unknown. glossy = what a glossy gemstone sells for, null = no price
	public record Input(List<SessionSummary> sessions, Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside,
			Map<String, Double> typed, long patchStart, TextPatterns patterns, State state, Double glossy, List<JournalEntry> allTime) {
		public Input(List<SessionSummary> sessions, Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside,
				Map<String, Double> typed, long patchStart, TextPatterns patterns) {
			this(sessions, values, outside, typed, patchStart, patterns, null, null, null);
		}

		public Input(List<SessionSummary> sessions, Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside,
				Map<String, Double> typed, long patchStart, TextPatterns patterns, State state, Double glossy) {
			this(sessions, values, outside, typed, patchStart, patterns, state, glossy, null);
		}
	}

	private record Tracked(double value, int basis, String unit) {
	}

	public static YourNumbers learn(Input in, GameData data) {
		List<JournalEntry> entries = StatsRange.flat(in.sessions(), SessionSummary::entries);
		List<JournalEntry> mined = entries.stream().filter(entry -> mined(entry, data)).toList();
		// corpse odds follow perks that rarely change, and 20 shafts are off by 10 points either way: every shaft counts
		List<JournalEntry> allTime = in.allTime() == null ? entries : in.allTime();
		Map<NumberId, Tracked> tracked = new EnumMap<>(NumberId.class);
		put(tracked, NumberId.SPAWN, spawn(in.sessions()));
		put(tracked, NumberId.NOT_MINING, notMining(in.sessions()));
		put(tracked, NumberId.BACK_MINED, backMined(in.sessions()));
		// fiesta unknown: every shaft together. else the 3 below come from perState
		put(tracked, NumberId.COINS_PER_SPAWN, coinsPerSpawn(in));
		if (!mined.isEmpty()) {
			int n = mined.size();
			put(tracked, NumberId.EFFICIENCY, new Tracked(median(mined, e -> Efficiency.shown(e.mining())), n, "shafts"));
			put(tracked, NumberId.SETUP, new Tracked(median(mined, e -> e.mining().setupMillis() / 1000.0), n, "shafts"));
			put(tracked, NumberId.BOOST, new Tracked(median(mined, e -> share(e.mining().boostMillis(), e.mining().millis())), n, "shafts"));
			put(tracked, NumberId.SPREAD, new Tracked(median(mined, e -> share(e.mining().spread(), e.mining().blocks())), n, "shafts"));
			List<Double> lost = mined.stream().map(e -> lostTicks(e.mining())).filter(d -> d != null).toList();
			if (!lost.isEmpty()) put(tracked, NumberId.LOST_TICKS, new Tracked(FreezeClock.median(lost), lost.size(), "shafts"));
			put(tracked, NumberId.GEMS_PER_BLOCK, roughPerBlock(mined));
			put(tracked, NumberId.OTHER, otherPerMinute(mined, in.values()));
		}
		put(tracked, NumberId.LAPIS_LOOT, lapisLoot(entries, in.values()));
		put(tracked, NumberId.KEY_LOOT, keyLoot(entries, in.values()));
		put(tracked, NumberId.EXTRA_ROLL, extraRoll(allTime));
		FreezeClock.Prior prior = FreezeClock.prior(entries, Integer.MAX_VALUE);
		if (prior != null) {
			put(tracked, NumberId.FREEZE, new Tracked(ColdModel.secondsUntil(ColdModel.FREEZE_COLD, prior.perCold()), prior.freezes(), "freezes"));
		}
		SpawnGem spawned = spawnGem(entries, data);
		String spawnGem = spawned != null ? spawned.code() : spawnGem(StatsRange.flat(in.sessions(), SessionSummary::mining), in.patterns(), data);
		if (spawned != null) {
			put(tracked, NumberId.SPAWN_GEM, spawned.share());
		} else if (spawnGem != null && entries.size() >= MIN_SHAFTS) {
			long of = entries.stream().filter(e -> spawnGem.equals(e.shaftType())).count();
			put(tracked, NumberId.SPAWN_GEM, new Tracked((double) of / entries.size(), entries.size(), "shafts"));
		}
		corpseRules(allTime, tracked);

		Map<NumberId, Map<State, StateNum>> states = perState(in, mined, data);
		Map<NumberId, Num> out = new EnumMap<>(NumberId.class);
		for (NumberId id : NumberId.values()) {
			if (id == NumberId.CAMPFIRE || id == NumberId.FLAWED || isTicks(id) || id == NumberId.BOOST_TICKS) continue;
			if (in.state() != null && Fiesta.perState(id)) out.put(id, states.get(id).get(in.state()).num());
			else out.put(id, resolve(id, tracked.get(id), in.typed(), start(id, data)));
		}
		ticks(mined, in.patchStart(), in.typed(), data, out);
		flawed(mined, in.typed(), data, out);
		double freeze = out.get(NumberId.FREEZE).value();
		double perCold = ColdModel.exposure(freeze) / ColdModel.FREEZE_COLD;
		double campfire = ColdModel.secondsUntil(ColdModel.FREEZE_COLD + ColdModel.CAMPFIRE_COLD, perCold) - freeze;
		out.put(NumberId.CAMPFIRE, new Num(campfire, Source.CALCULATED, null, 0, null));
		return new YourNumbers(out, spawnGem, new PerState(in.state(), states));
	}

	// gems per block, other drops + coins per spawn for each fiesta state (Docs/calculator-design.md, "Next slice")
	// a shaft saved before the fiesta was (null) goes in the pool, one w/ the flask on for part of it nowhere
	private static Map<NumberId, Map<State, StateNum>> perState(Input in, List<JournalEntry> mined, GameData data) {
		Map<State, List<JournalEntry>> shafts = new EnumMap<>(State.class);
		for (State state : State.values()) shafts.put(state, new ArrayList<>());
		List<JournalEntry> pool = new ArrayList<>();
		for (JournalEntry entry : mined) {
			State state = stateOf(entry);
			if (entry.fiesta() == null) pool.add(entry);
			else if (state != null) shafts.get(state).add(entry);
		}
		Map<State, Tracked> gems = new EnumMap<>(State.class);
		Map<State, Tracked> other = new EnumMap<>(State.class);
		Map<State, Tracked> coins = new EnumMap<>(State.class);
		for (State state : State.values()) {
			put(gems, state, roughPerBlock(shafts.get(state)));
			put(other, state, otherPerMinute(shafts.get(state), in.values()));
			put(coins, state, coinsPerSpawn(in, entry -> entry.fiesta() != null && stateOf(entry) == state));
		}
		Map<NumberId, Map<State, StateNum>> out = new EnumMap<>(NumberId.class);
		out.put(NumberId.GEMS_PER_BLOCK, resolveStates(NumberId.GEMS_PER_BLOCK, gems, finite(roughPerBlock(pool)), in.typed(),
				state -> data.start("gems_per_block") * FiestaScale.fortune(state, data),
				(from, to, value, typed) -> FiestaScale.byFortune(value, from, to, data)));
		out.put(NumberId.OTHER, resolveStates(NumberId.OTHER, other, finite(otherPerMinute(pool, in.values())), in.typed(),
				state -> data.start("other"), (from, to, value, typed) -> {
					// a typed value has no glossy part to take out
					Tracked scaled = typed ? null : finite(otherScaled(shafts.get(from), in.values(), to, in.glossy(), data));
					return scaled == null ? value : scaled.value();
				}));
		out.put(NumberId.COINS_PER_SPAWN, resolveStates(NumberId.COINS_PER_SPAWN, coins, coinsPerSpawn(in, entry -> entry.fiesta() == null),
				in.typed(), state -> data.start("coins_per_spawn") * FiestaScale.fortune(state, data),
				(from, to, value, typed) -> FiestaScale.byFortune(value, from, to, data)));
		return out;
	}

	static State stateOf(JournalEntry entry) {
		return Fiesta.of(entry.fiesta(), entry.flaskMillis(), entry.durationMillis());
	}

	private interface Scale {
		// typed = the donors value was typed, not tracked
		double to(State from, State to, double value, boolean typed);
	}

	// per state, first that has a value: typed there, tracked there, scaled from another state (a typed one first, else
	// the one w/ the most shafts), the pool as it is, the starting value
	private static Map<State, StateNum> resolveStates(NumberId id, Map<State, Tracked> own, Tracked pool, Map<String, Double> typed,
			ToDoubleFunction<State> start, Scale scale) {
		Map<State, StateNum> out = new EnumMap<>(State.class);
		for (State state : State.values()) {
			Tracked mine = own.get(state);
			Double set = typed(typed, id, state);
			if (set != null) {
				out.put(state, new StateNum(new Num(set, Source.SET, mine == null ? null : mine.value(), mine == null ? 0 : mine.basis(),
						mine == null ? null : mine.unit()), null, false));
				continue;
			}
			if (mine != null) {
				out.put(state, new StateNum(new Num(mine.value(), Source.TRACKED, mine.value(), mine.basis(), mine.unit()), null, false));
				continue;
			}
			State donor = null;
			boolean donorTyped = false;
			for (State other : State.values()) {
				if (other != state && donor == null && typed(typed, id, other) != null) {
					donor = other;
					donorTyped = true;
				}
			}
			if (donor == null) {
				for (State other : State.values()) {
					if (other != state && own.get(other) != null && (donor == null || own.get(other).basis() > own.get(donor).basis())) donor = other;
				}
			}
			if (donor != null) {
				Tracked from = own.get(donor);
				double value = donorTyped ? typed(typed, id, donor) : from.value();
				out.put(state, new StateNum(new Num(scale.to(donor, state, value, donorTyped), Source.CALCULATED, null,
						donorTyped ? 0 : from.basis(), donorTyped ? null : from.unit()), donor, false));
			} else if (pool != null) {
				out.put(state, new StateNum(new Num(pool.value(), Source.TRACKED, pool.value(), pool.basis(), pool.unit()), null, true));
			} else {
				out.put(state, new StateNum(new Num(start.applyAsDouble(state), Source.START, null, 0, null), null, false));
			}
		}
		return out;
	}

	private static Double typed(Map<String, Double> typed, NumberId id, State state) {
		Double value = typed.get(Fiesta.typedKey(id, state));
		return value != null && Double.isFinite(value) ? value : null;
	}

	private static Tracked finite(Tracked value) {
		return value != null && Double.isFinite(value.value()) ? value : null;
	}

	private static void put(Map<State, Tracked> tracked, State state, Tracked value) {
		if (finite(value) != null) tracked.put(state, value);
	}

	// a shaft u really mined: a whole shaft of mining w/ a number (Efficiency.RECORD_MILLIS)
	// and saved w/ its own gem as the main block + that blocks own break time: before 0.26.0-alpha.17 about 11% of the
	// blocks were missed, spread counted every kind and ticks had stone in them (efficiency-design.md)
	static boolean mined(JournalEntry entry, GameData data) {
		MiningStats mining = entry.mining();
		if (entry.gems() == null || Efficiency.record(mining) == null || mining.blocks() + mining.spread() <= 0) return false;
		GameData.Gem gem = data.gemOfBlock(mining.block());
		return mining.blockTicks() != null && gem != null && gem.code().equals(entry.shaftType());
	}

	private static boolean isTicks(NumberId id) {
		return id == NumberId.TICKS_4000 || id == NumberId.TICKS_3500 || id == NumberId.TICKS_3000 || id == NumberId.TICKS_2500;
	}

	private static void put(Map<NumberId, Tracked> tracked, NumberId id, Tracked value) {
		if (value != null && Double.isFinite(value.value())) tracked.put(id, value);
	}

	private static Num resolve(NumberId id, Tracked tracked, Map<String, Double> typed, double start) {
		Double set = typed.get(id.key());
		Double trackedValue = tracked == null ? null : tracked.value();
		int basis = tracked == null ? 0 : tracked.basis();
		String unit = tracked == null ? null : tracked.unit();
		if (set != null && Double.isFinite(set)) return new Num(set, Source.SET, trackedValue, basis, unit);
		if (tracked != null) return new Num(tracked.value(), Source.TRACKED, trackedValue, basis, unit);
		return new Num(start, Source.START, null, 0, null);
	}

	private static double start(NumberId id, GameData data) {
		return switch (id) {
			case SPAWN -> data.start("spawn");
			case NOT_MINING -> data.start("not_mining");
			case BACK_MINED -> data.start("back_mined");
			case COINS_PER_SPAWN -> data.start("coins_per_spawn");
			case EFFICIENCY -> data.start("efficiency");
			case SETUP -> data.start("setup");
			case BOOST -> data.start("boost");
			case LAPIS_LOOT -> data.start("lapis_loot");
			case OTHER -> data.start("other");
			case LOST_TICKS -> data.start("lost_ticks");
			case SPREAD -> data.start("spread");
			case GEMS_PER_BLOCK -> data.start("gems_per_block");
			case FLAWED -> data.start("flawed");
			case PER_CORPSE -> data.start("per_corpse");
			case FREEZE -> data.start("freeze");
			case SPAWN_GEM -> data.start("spawn_gem");
			case EXTRA_CORPSE -> data.start("extra_corpse");
			case LAPIS_SHARE -> data.start("lapis_share");
			case CLOSE_CALL -> data.start("close_call");
			case KEY_CLOSE_CALL -> data.start("key_close_call");
			case KEY_LOOT -> data.start("key_loot");
			case EXTRA_ROLL -> data.start("extra_roll");
			case BOOST_TICKS -> data.start("boost_ticks");
			default -> throw new IllegalArgumentException("No starting value for " + id);
		};
	}

	// median per session, then over sessions. falls back to all spawns when no session has enough
	private static Tracked spawn(List<SessionSummary> sessions) {
		List<Double> perSession = new ArrayList<>();
		List<Double> all = new ArrayList<>();
		int counted = 0;
		for (SessionSummary session : sessions) {
			List<Double> spawns = new ArrayList<>();
			for (JournalEntry entry : session.entries()) {
				if (entry.searchMillis() != null) spawns.add(entry.searchMillis() / 1000.0);
			}
			all.addAll(spawns);
			if (spawns.size() >= MIN_SESSION_SPAWNS) {
				perSession.add(FreezeClock.median(spawns));
				counted += spawns.size();
			}
		}
		if (!perSession.isEmpty()) return new Tracked(FreezeClock.median(perSession), counted, "spawns");
		return all.size() >= MIN_SPAWNS ? new Tracked(FreezeClock.median(all), all.size(), "spawns") : null;
	}

	// entry to entry after a skipped shaft, minus the spawn time
	private static Tracked notMining(List<SessionSummary> sessions) {
		List<Double> found = new ArrayList<>();
		for (SessionSummary session : sessions) {
			List<JournalEntry> entries = session.entries();
			for (int i = 1; i < entries.size(); i++) {
				JournalEntry before = entries.get(i - 1);
				JournalEntry entry = entries.get(i);
				if (before.durationMillis() >= SKIPPED_MILLIS || entry.searchMillis() == null) continue;
				long cycle = entry.enteredAt() - before.enteredAt();
				long rest = cycle - entry.searchMillis();
				if (cycle <= MAX_CYCLE_MILLIS && rest >= 0) found.add(rest / 1000.0);
			}
		}
		return found.size() >= MIN_SPAWNS ? new Tracked(FreezeClock.median(found), found.size(), "spawns") : null;
	}

	// after a shaft u mined: its exit to the next entry, minus that spawn. the walk back from where u respawn is much
	// longer than after a skip (nick: 82 s against 8 s), a break in between is left out by the cycle cap
	private static Tracked backMined(List<SessionSummary> sessions) {
		List<Double> found = new ArrayList<>();
		for (SessionSummary session : sessions) {
			List<JournalEntry> entries = session.entries();
			for (int i = 1; i < entries.size(); i++) {
				JournalEntry before = entries.get(i - 1);
				JournalEntry entry = entries.get(i);
				if (before.durationMillis() < Efficiency.RECORD_MILLIS || entry.searchMillis() == null) continue;
				long rest = entry.enteredAt() - before.endedAt() - entry.searchMillis();
				if (rest >= 0 && rest <= MAX_CYCLE_MILLIS) found.add(rest / 1000.0);
			}
		}
		return found.size() >= MIN_BACK ? new Tracked(FreezeClock.median(found), found.size(), "shafts") : null;
	}

	// sessions w/ coins outside saved (0.24.0-alpha.11 on), all their spawns
	private static Tracked coinsPerSpawn(Input in) {
		double coins = 0;
		int spawns = 0;
		for (SessionSummary session : in.sessions()) {
			if (session.mining().isEmpty()) continue;
			for (MiningEntry entry : session.mining()) {
				Double value = in.outside().apply(entry);
				if (value != null) coins += value;
			}
			for (JournalEntry entry : session.entries()) {
				if (entry.searchMillis() != null) spawns++;
			}
		}
		return spawns >= MIN_SPAWNS ? new Tracked(coins / spawns, spawns, "spawns") : null;
	}

	// spawns that ended in a shaft that counts, w/ the coins mined on the way to it (after the sessions last shaft: that one)
	private static Tracked coinsPerSpawn(Input in, Predicate<JournalEntry> counts) {
		double coins = 0;
		int spawns = 0;
		for (SessionSummary session : in.sessions()) {
			if (session.mining().isEmpty() || session.entries().isEmpty()) continue;
			List<JournalEntry> shafts = session.entries().stream().sorted(Comparator.comparingLong(JournalEntry::enteredAt)).toList();
			for (MiningEntry entry : session.mining()) {
				JournalEntry ended = shafts.getLast();
				for (JournalEntry shaft : shafts) {
					if (shaft.enteredAt() >= entry.at()) {
						ended = shaft;
						break;
					}
				}
				if (!counts.test(ended)) continue;
				Double value = in.outside().apply(entry);
				if (value != null) coins += value;
			}
			for (JournalEntry entry : shafts) {
				if (entry.searchMillis() != null && counts.test(entry)) spawns++;
			}
		}
		return spawns >= MIN_SPAWNS ? new Tracked(coins / spawns, spawns, "spawns") : null;
	}

	// rough before pristine = fine x 6400 / (blocks x (1 + 79 x flawed share)). own + spread blocks, both give drops
	private static Tracked roughPerBlock(List<JournalEntry> mined) {
		if (mined.isEmpty()) return null;
		double perTier = GemYield.RECIPE;
		List<Double> found = new ArrayList<>();
		for (JournalEntry entry : mined) {
			double p = flawedShare(entry.gems());
			int blocks = entry.mining().blocks() + entry.mining().spread();
			found.add(entry.gems().fineEquivalent() * perTier * perTier / (blocks * (1 + (perTier - 1) * p)));
		}
		return new Tracked(FreezeClock.median(found), mined.size(), "shafts");
	}

	static double flawedShare(GemYield gems) {
		double rough = gems.rough() + gems.tailRough();
		double flawed = gems.flawed() + gems.tailFlawed();
		return rough + flawed <= 0 ? 0 : flawed / (rough + flawed);
	}

	// glossy, scrap, fossil + other drops, per minute inside. crystals left out, only crystal shafts have one
	private static Tracked otherPerMinute(List<JournalEntry> mined, Function<JournalEntry, ShaftValue> values) {
		List<Double> found = new ArrayList<>();
		for (JournalEntry entry : mined) {
			ShaftValue value = values.apply(entry);
			if (value == null) continue;
			double coins = value.total(Part.OTHER) + value.total(Part.GLOSSY) + value.total(Part.SCRAP) + value.total(Part.FOSSIL);
			found.add(coins / (entry.durationMillis() / 60_000.0));
		}
		return found.isEmpty() ? null : new Tracked(FreezeClock.median(found), found.size(), "shafts");
	}

	// other drops of shafts mined in one state, as they would be in another: their glossy out, glossy at the game rate in
	private static Tracked otherScaled(List<JournalEntry> donor, Function<JournalEntry, ShaftValue> values, State to, Double glossy,
			GameData data) {
		List<Double> found = new ArrayList<>();
		for (JournalEntry entry : donor) {
			ShaftValue value = values.apply(entry);
			if (value == null) continue;
			double coins = value.total(Part.OTHER) + value.total(Part.SCRAP) + value.total(Part.FOSSIL);
			GameData.Gem gem = data.gem(entry.shaftType());
			if (gem != null && glossy != null) {
				coins += (entry.mining().blocks() + entry.mining().spread()) * FiestaScale.glossyPerBlock(gem, to, data) * glossy;
			}
			found.add(coins / (entry.durationMillis() / 60_000.0));
		}
		return found.isEmpty() ? null : new Tracked(FreezeClock.median(found), found.size(), "shafts");
	}

	private static Tracked lapisLoot(List<JournalEntry> entries, Function<JournalEntry, ShaftValue> values) {
		double sum = 0;
		int count = 0;
		for (JournalEntry entry : entries) {
			if (entry.loots().stream().noneMatch(l -> l.type().equals(CorpseType.LAPIS.label()))) continue;
			ShaftValue value = values.apply(entry);
			if (value == null) continue;
			for (ShaftValue.CorpseValue corpse : value.corpses()) {
				if (!corpse.type().equals(CorpseType.LAPIS.label())) continue;
				sum += corpse.loot();
				count++;
			}
		}
		return count >= MIN_CORPSES ? new Tracked(sum / count, count, "corpses") : null;
	}

	// own average over umber + tungsten corpses, they share a loot table (research/16). rare drops need a lot of corpses
	private static Tracked keyLoot(List<JournalEntry> entries, Function<JournalEntry, ShaftValue> values) {
		double sum = 0;
		int count = 0;
		for (JournalEntry entry : entries) {
			if (entry.loots().stream().noneMatch(l -> isKeyCorpse(l.type()))) continue;
			ShaftValue value = values.apply(entry);
			if (value == null) continue;
			for (ShaftValue.CorpseValue corpse : value.corpses()) {
				if (!isKeyCorpse(corpse.type())) continue;
				sum += corpse.loot();
				count++;
			}
		}
		return count >= MIN_KEY_CORPSES ? new Tracked(sum / count, count, "corpses") : null;
	}

	static boolean isKeyCorpse(String type) {
		return type.equals(CorpseType.UMBER.label()) || type.equals(CorpseType.TUNGSTEN.label());
	}

	// "+1 bonus drop!" under a loot, any corpse type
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

	// lost ticks = (ticks - R x ticks in boost) / (R - 1), R = blocks a second in boost against outside it, from the 1st gem
	// block (research/11 section 17). null = this shaft cant say. one shaft is noisy: 0.7 to 6.0 over 10 recorded ones, median 1.8
	static Double lostTicks(MiningStats mining) {
		Integer boosted = mining.boostBlocks();
		Double ticks = mining.shownTicks();
		Double boostTicks = mining.boostTicks();
		if (boosted == null || boosted < MIN_BOOST_BLOCKS || ticks == null || boostTicks == null) return null;
		long outside = mining.millis() - mining.boostMillis();
		int normal = mining.blocks() - boosted;
		if (mining.boostMillis() <= 0 || outside <= 0 || normal <= 0) return null;
		double ratio = ((double) boosted / mining.boostMillis()) / ((double) normal / outside);
		// boost gave nothing, not a shaft to learn from
		if (ratio <= 1) return null;
		return Math.max(0, Math.min(MAX_LOST_TICKS, (ticks - ratio * boostTicks) / (ratio - 1)));
	}

	private record SpawnGem(String code, Tracked share) {
	}

	// the gem most of ur portals spawned on, and how many of those shafts were that gem. null = under MIN_SHAFTS w/ a gem
	// spawn block saved (0.27.0-alpha.3 on), then the mining.jsonl rule below
	private static SpawnGem spawnGem(List<JournalEntry> entries, GameData data) {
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
		if (total < MIN_SHAFTS) return null;
		String best = null;
		for (GameData.Gem gem : data.gems()) {
			int[] counts = byGem.get(gem.code());
			if (counts != null && (best == null || counts[0] > byGem.get(best)[0])) best = gem.code();
		}
		int[] counts = byGem.get(best);
		return new SpawnGem(best, new Tracked((double) counts[1] / counts[0], counts[0], "shafts"));
	}

	// the gem u mine most outside shafts, by fine. null = none
	static String spawnGem(List<MiningEntry> mining, TextPatterns patterns, GameData data) {
		Map<String, Double> fine = new HashMap<>();
		for (MiningEntry entry : mining) {
			entry.items().forEach((item, count) -> {
				Matcher m = patterns.match("gem.item", item);
				if (m != null) fine.merge(m.group("gem"), GemYield.toFine(m.group("quality"), count), Double::sum);
			});
		}
		return fine.entrySet().stream().max(Map.Entry.comparingByValue())
				.map(e -> data.gemByName(e.getKey())).map(GameData.Gem::code).orElse(null);
	}

	// vanguard shafts always have 1 corpse, littlefoot never an extra (research/11 section 10)
	private static void corpseRules(List<JournalEntry> entries, Map<NumberId, Tracked> tracked) {
		int shafts = 0;
		int extra = 0;
		int lapis = 0;
		int corpses = 0;
		for (JournalEntry entry : entries) {
			String type = entry.shaftType();
			if (type == null || type.equals("FAIR") || type.equals("LITT")) continue;
			shafts++;
			if (entry.extraCorpses() > 0) extra++;
			for (Map.Entry<String, CorpseCount> count : CorpseCounts.of(entry).entrySet()) {
				if (count.getKey().equals(CorpseType.VANGUARD.label())) continue;
				corpses += count.getValue().total();
				if (count.getKey().equals(CorpseType.LAPIS.label())) lapis += count.getValue().total();
			}
		}
		if (shafts >= MIN_SHAFTS) put(tracked, NumberId.EXTRA_CORPSE, new Tracked((double) extra / shafts, shafts, "shafts"));
		if (shafts >= MIN_SHAFTS && corpses > 0) put(tracked, NumberId.LAPIS_SHARE, new Tracked((double) lapis / corpses, corpses, "corpses"));
	}

	// per strength: measured on shafts since the newest patch (block strengths changed in it), the rest from ur speed
	private static void ticks(List<JournalEntry> mined, long patchStart, Map<String, Double> typed, GameData data, Map<NumberId, Num> out) {
		Map<Integer, List<Double>> byStrength = new HashMap<>();
		List<Double> boost = new ArrayList<>();
		List<Double> speeds = new ArrayList<>();
		double factor = data.value("tick_factor");
		int strongest = data.strengths().getFirst();
		for (JournalEntry entry : mined) {
			if (entry.enteredAt() < patchStart) continue;
			GameData.Gem gem = data.gem(entry.shaftType());
			Double ticks = entry.mining().shownTicks();
			if (gem == null || ticks == null) continue;
			byStrength.computeIfAbsent(gem.strength(), s -> new ArrayList<>()).add(ticks);
			speeds.add(gem.strength() * factor / ticks);
			if (gem.strength() == strongest && entry.mining().boostTicks() != null) boost.add(entry.mining().boostTicks());
		}
		Map<Integer, Double> typedTicks = new HashMap<>();
		for (int strength : data.strengths()) {
			Double set = typed.get(YourNumbers.ticksOf(strength).key());
			if (set != null) {
				typedTicks.put(strength, set);
				speeds.add(strength * factor / set);
			}
		}
		double speed = speeds.isEmpty() ? data.start("speed") : FreezeClock.median(speeds);
		for (int strength : data.strengths()) {
			NumberId id = YourNumbers.ticksOf(strength);
			List<Double> found = byStrength.get(strength);
			Double trackedValue = found == null ? null : FreezeClock.median(found);
			int basis = found == null ? 0 : found.size();
			String unit = found == null ? null : "shafts";
			Double set = typedTicks.get(strength);
			Source fallback = speeds.isEmpty() ? Source.START : Source.CALCULATED;
			if (set != null) out.put(id, new Num(set, Source.SET, trackedValue, basis, unit));
			else if (trackedValue != null) out.put(id, new Num(trackedValue, Source.TRACKED, trackedValue, basis, unit));
			else out.put(id, new Num(data.ticks(strength, speed), fallback, null, 0, null));
		}
		Tracked boostTicks = boost.isEmpty() ? null : new Tracked(FreezeClock.median(boost), boost.size(), "shafts");
		out.put(NumberId.BOOST_TICKS, resolve(NumberId.BOOST_TICKS, boostTicks, typed, data.start("boost_ticks")));
	}

	// flawed share = base + per corpse x looted corpses (frozen perfection, research/10 section 3). fit when the shafts allow it
	private static void flawed(List<JournalEntry> mined, Map<String, Double> typed, GameData data, Map<NumberId, Num> out) {
		List<double[]> points = new ArrayList<>();
		for (JournalEntry entry : mined) {
			points.add(new double[] {CorpseCounts.looted(CorpseCounts.of(entry)), flawedShare(entry.gems())});
		}
		Tracked fit = null;
		long distinct = points.stream().mapToDouble(p -> p[0]).distinct().count();
		if (points.size() >= MIN_FIT_SHAFTS && distinct >= 2) {
			double mx = points.stream().mapToDouble(p -> p[0]).average().orElse(0);
			double my = points.stream().mapToDouble(p -> p[1]).average().orElse(0);
			double sxy = 0;
			double sxx = 0;
			for (double[] p : points) {
				sxy += (p[0] - mx) * (p[1] - my);
				sxx += (p[0] - mx) * (p[0] - mx);
			}
			double perCorpse = Math.max(0, Math.min(MAX_PER_CORPSE, sxy / sxx * 100));
			fit = new Tracked(perCorpse, points.size(), "shafts");
		}
		Num perCorpse = resolve(NumberId.PER_CORPSE, fit, typed, data.start("per_corpse"));
		out.put(NumberId.PER_CORPSE, perCorpse);
		Tracked base = null;
		if (!points.isEmpty()) {
			List<Double> bases = points.stream().map(p -> p[1] - perCorpse.value() / 100 * p[0]).toList();
			base = new Tracked(FreezeClock.median(bases), points.size(), "shafts");
		}
		out.put(NumberId.FLAWED, resolve(NumberId.FLAWED, base, typed, data.start("flawed")));
	}

	private static double share(double part, double of) {
		return of <= 0 ? 0 : part / of;
	}

	private static double median(List<JournalEntry> entries, Function<JournalEntry, Double> value) {
		List<Double> found = new ArrayList<>();
		for (JournalEntry entry : entries) {
			Double v = value.apply(entry);
			if (v != null && Double.isFinite(v)) found.add(v);
		}
		return found.isEmpty() ? Double.NaN : FreezeClock.median(found);
	}
}
