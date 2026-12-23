package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.mining.MiningMeter;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.util.Stats;

public record TunnelNumbers(Double coldShaft, Double coldTunnel, Double gemsPerBlock, Double boost, String ability, int shafts, int spawns,
		int blocks, Map<Integer, Long> coldRes, List<Shaft> mix, double gemShare) {
	public static final TunnelNumbers NONE = new TunnelNumbers(null, null, null, null, null, 0, 0, 0, Map.of(), List.of(), 1);

	TunnelNumbers withGemShare(double value) {
		return new TunnelNumbers(coldShaft, coldTunnel, gemsPerBlock, boost, ability, shafts, spawns, blocks, coldRes, mix, value);
	}

	public record Shaft(long from, long to, int blocks, Map<String, Integer> effects) {
	}

	static final int MIN_SPAWNS = Learner.MIN_SPAWNS;

	static final double MOST_PRISTINE = 0.5;

	private static final class Gems {
		long rough;
		long flawed;
		long fine;
		long blocks;
		final Set<JournalEntry> spawns = shaftSet();

		Double perBlock(Double shafts) {
			GemYield yield = new GemYield(null, rough, flawed, fine, 0, 0);
			double perTier = GemYield.RECIPE;
			if (blocks <= 0 || rough + flawed + fine <= 0) return null;
			double share = yield.flawedShare();
			// compacting sacks turn Rough into Flawed and these lines only have net items, so that isn't all Pristine
			if (share > (shafts == null ? MOST_PRISTINE : shafts * 1.5)) {
				if (shafts == null) return null;
				share = shafts;
			}
			return yield.fineEquivalent() * perTier * perTier / (blocks * (1 + (perTier - 1) * share));
		}
	}

	static TunnelNumbers of(Learner.Input in, GameData data) {
		List<JournalEntry> entries = StatsRange.flat(in.sessions(), SessionSummary::entries);
		List<JournalEntry> allTime = in.allTime() == null ? entries : in.allTime();
		List<JournalEntry> mined = Learner.minedSample(in, in.teaching(entries), Learner.everMined(in.teaching(allTime), data), data);
		MissedFlasks flasks = MissedFlasks.find(allTime, data);
		double coldSum = 0;
		long coldBlocks = 0;
		int shafts = 0;
		Map<Integer, Long> coldRes = new TreeMap<>();
		List<Shaft> mix = new ArrayList<>();
		for (JournalEntry entry : mined) {
			MiningStats mining = entry.mining();
			if (mining.blocks() > 0) {
				long from = entry.enteredAt() + mining.setupMillis();
				mix.add(new Shaft(from, from + mining.millis(), mining.blocks(), mining.effects()));
			}
			if (mining.coldRes() != null) mining.coldRes().forEach((value, blocks) -> coldRes.merge(value, (long) blocks, Long::sum));
			if (mining.cold() == null || mining.blocks() <= 0) continue;
			coldSum += mining.cold() * mining.blocks();
			coldBlocks += mining.blocks();
			shafts++;
		}

		double tunnelCold = 0;
		long tunnelBlocks = 0;
		long minedMillis = 0;
		long boostMillis = 0;
		String ability = null;
		long abilityAt = Long.MIN_VALUE;
		Set<JournalEntry> spawns = shaftSet();
		Gems all = new Gems();
		Map<State, Gems> byState = new EnumMap<>(State.class);
		for (State state : State.values()) byState.put(state, new Gems());
		for (SessionSummary session : in.sessions()) {
			if (session.mining().isEmpty() || session.entries().isEmpty()) continue;
			List<JournalEntry> shaftsThen = session.entries().stream().sorted(Comparator.comparingLong(JournalEntry::enteredAt)).toList();
			Set<JournalEntry> gemsMissing = gemsMissing(session.mining(), shaftsThen, in.patterns());
			for (MiningEntry line : session.mining()) {
				if (line.blocks() == null) continue;
				JournalEntry ended = endedBy(line, shaftsThen);
				if (ended == null || !in.teaches(ended)) continue;
				spawns.add(ended);
				if (line.cold() != null && line.blocks() > 0) {
					tunnelCold += line.cold() * line.blocks();
					tunnelBlocks += line.blocks();
				}
				if (line.minedMillis() != null && line.boostMillis() != null) {
					minedMillis += line.minedMillis();
					boostMillis += line.boostMillis();
				}
				if (line.ability() != null && line.at() >= abilityAt) {
					ability = line.ability();
					abilityAt = line.at();
				}
				// blocks an ability throw breaks aren't seen, and estimated gems are a guess
				boolean byHand = line.ability() == null || MiningMeter.BOOST.equals(line.ability());
				if (line.estimated() || !byHand || line.blocks() <= 0 || gemsMissing.contains(ended)) continue;
				State state = ended.fiesta() == null ? null : flasks.stateOf(ended);
				add(all, line, ended, in.patterns());
				if (state != null) add(byState.get(state), line, ended, in.patterns());
			}
		}
		boolean enough = spawns.size() >= MIN_SPAWNS;
		List<Double> bases = Learner.bases(mined, in.typed(), data);
		return new TunnelNumbers(coldBlocks > 0 ? coldSum / coldBlocks : null, enough && tunnelBlocks > 0 ? tunnelCold / tunnelBlocks : null,
				gemsPerBlock(all, byState, in.state(), bases.isEmpty() ? null : Stats.median(bases), data), enough && minedMillis > 0 ? (double) boostMillis / minedMillis : null,
				enough ? ability : null, shafts, spawns.size(), (int) Math.min(Integer.MAX_VALUE, tunnelBlocks), Collections.unmodifiableMap(coldRes),
				Collections.unmodifiableList(mix), 1);
	}

	private static JournalEntry endedBy(MiningEntry line, List<JournalEntry> shafts) {
		return shafts.stream().filter(line::before).findFirst().orElse(null);
	}

	private static Set<JournalEntry> gemsMissing(List<MiningEntry> mining, List<JournalEntry> shafts, TextPatterns patterns) {
		Map<JournalEntry, List<MiningEntry>> lines = new IdentityHashMap<>();
		for (MiningEntry line : mining) {
			JournalEntry ended = endedBy(line, shafts);
			if (ended != null) lines.computeIfAbsent(ended, shaft -> new ArrayList<>()).add(line);
		}
		Set<JournalEntry> out = shaftSet();
		lines.forEach((shaft, mined) -> {
			if (Learner.gemsMissing(mined, patterns)) out.add(shaft);
		});
		return out;
	}

	// by identity: a record's hash walks every list in it
	private static Set<JournalEntry> shaftSet() {
		return Collections.newSetFromMap(new IdentityHashMap<>());
	}

	private static void add(Gems gems, MiningEntry line, JournalEntry ended, TextPatterns patterns) {
		gems.blocks += line.blocks() + (line.spread() == null ? 0 : line.spread());
		gems.spawns.add(ended);
		line.items().forEach((item, count) -> {
			Matcher m = patterns.match("gem.item", item);
			if (m == null) return;
			switch (m.group("quality")) {
				case "Rough" -> gems.rough += count;
				case "Flawed" -> gems.flawed += count;
				default -> gems.fine += count;
			}
		});
	}

	private static Double gemsPerBlock(Gems all, Map<State, Gems> byState, State now, Double shafts, GameData data) {
		if (now == null) return all.spawns.size() >= MIN_SPAWNS ? all.perBlock(shafts) : null;
		Gems own = byState.get(now);
		if (own.spawns.size() >= MIN_SPAWNS) return own.perBlock(shafts);
		State donor = null;
		for (State other : State.values()) {
			int n = byState.get(other).spawns.size();
			if (other != now && n >= MIN_SPAWNS && (donor == null || n > byState.get(donor).spawns.size())) donor = other;
		}
		Double from = donor == null ? null : byState.get(donor).perBlock(shafts);
		return from == null ? null : FiestaScale.byFortune(from, donor, now, data);
	}
}
