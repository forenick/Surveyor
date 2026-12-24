package dev.skysurveyor.review;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.review.ReviewData.Mined;
import dev.skysurveyor.review.ReviewData.Opened;
import dev.skysurveyor.review.ReviewData.Session;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewData.Stay;

// how the player usually plays, from the picked sessions, and average luck, from every session before this one
final class Usual {
	// our picks: 2 h with 6 shafts or 5 h with 15 moved a session by a few M / h, never the sign of play
	static final double ENOUGH_SECONDS = 3 * 3600;
	static final int ENOUGH_MINED = 10;
	// so a run of short sessions doesn't reach back for weeks
	static final int MOST_SESSIONS = 12;
	// a few minutes say nothing about how someone plays
	static final double SHORTEST_SECONDS = 600;
	// without tunnel time the seconds add up to 1e-13 instead of 0, and the rates in the tunnels divide by them
	private static final double SHORTEST_TUNNEL_SECONDS = 1;
	// with fewer the share would be a handful of lucky or unlucky spawns, then every type counts the same
	static final int ENOUGH_SPAWNS = 20;
	// a perk can save a key, so this is what one cost lately
	private static final int LAST_KEYS = 10;
	// a guess, only used when no usual shaft was skipped
	private static final double SKIP_SECONDS = 15;
	private static final String VANGUARD = "FAIR";

	record Pool(List<Session> sessions, double seconds, int mined) {
		static Pool of(Session session, List<Session> before) {
			List<Session> picked = new ArrayList<>();
			double seconds = 0;
			int mined = 0;
			for (Session other : before.reversed()) {
				if (other.state() != session.state() || other.seconds() < SHORTEST_SECONDS || other.shafts().isEmpty()) continue;
				// only other players' shafts: nothing here says how long a spawn takes
				if (other.tunnelSeconds() < SHORTEST_TUNNEL_SECONDS) continue;
				picked.add(other);
				seconds += other.seconds();
				mined += other.mined();
				if (seconds >= ENOUGH_SECONDS && mined >= ENOUGH_MINED || picked.size() >= MOST_SESSIONS) break;
			}
			return new Pool(List.copyOf(picked), seconds, mined);
		}

		boolean enough() {
			return seconds >= ENOUGH_SECONDS && mined >= ENOUGH_MINED;
		}
	}

	record Ticks(double normal, double boost) {
	}

	private final GameData data;
	final double tunnelSeconds;
	final List<Shaft> shafts;
	// a second, without what was spent and sold
	final double rate;
	final double spent;
	final double sold;
	final double tunnelCoins;
	final double idle;
	final Mined mined;
	final double flawedPerCorpse;
	private final Map<Integer, Ticks> ticks = new HashMap<>();
	final double campfires;
	final double skipSeconds;
	final double skipCoins;
	private final Map<String, Double> openedStaying = new HashMap<>();
	private final Map<String, Double> openedSkipping = new HashMap<>();

	final double tunnelGlossy;
	final double glossyLuck;
	final double dropsPerBlock;
	private final Map<String, Double> loot = new HashMap<>();
	private final Map<String, Double> keys = new HashMap<>();
	private final Map<String, Double> corpses;
	private final Map<String, Double> vanguardCorpses;
	final Double spawnGemShare;

	Usual(Session session, Pool pool, List<Session> before, GameData data) {
		this.data = data;
		List<Session> sessions = pool.sessions();
		tunnelSeconds = sum(sessions, Session::tunnelSeconds);
		shafts = shafts(sessions);
		rate = sum(sessions, Session::made) / pool.seconds();
		spent = sum(sessions, Session::spent) / pool.seconds();
		sold = sum(sessions, Session::sold) / pool.seconds();
		tunnelCoins = sum(sessions, Session::tunnelCoins) / tunnelSeconds;
		idle = sum(sessions, Session::idle) / tunnelSeconds;

		List<Shaft> measured = measured(shafts);
		mined = averageMined(measured);
		flawedPerCorpse = average(measured, Shaft::flawedPerCorpse);
		for (int strength : data.strengths()) {
			List<Shaft> same = measured.stream().filter(shaft -> data.gem(shaft.type()).strength() == strength).toList();
			if (!same.isEmpty()) ticks.put(strength, new Ticks(average(same, s -> s.mined().ticks()), average(same, s -> s.mined().boostTicks())));
		}
		campfires = average(measured, Shaft::campfires);
		List<Shaft> skipped = shafts.stream().filter(shaft -> !shaft.stayed()).toList();
		skipSeconds = skipped.isEmpty() ? SKIP_SECONDS : average(skipped, Shaft::seconds);
		skipCoins = average(skipped, shaft -> shaft.drops() + shaft.gems());
		openedShares(shafts.stream().filter(Shaft::stayed).toList(), openedStaying);
		openedShares(skipped, openedSkipping);

		List<Session> sameState = before.stream().filter(other -> other.state() == session.state()).toList();
		tunnelGlossy = sum(sessions, Session::tunnelGlossy) / tunnelSeconds;
		glossyLuck = sum(sameState, Session::tunnelGlossy) / sum(sameState, Session::tunnelSeconds);
		List<Shaft> sameMined = measured(shafts(sameState));
		dropsPerBlock = sum(sameMined, Shaft::drops) / sum(sameMined, shaft -> shaft.mined().blocks());
		List<Shaft> every = shafts(before);
		lootAndKeys(every);
		corpses = averageCorpses(every.stream().filter(shaft -> !VANGUARD.equals(shaft.type())).toList());
		vanguardCorpses = averageCorpses(every.stream().filter(shaft -> VANGUARD.equals(shaft.type())).toList());
		List<Shaft> known = every.stream().filter(shaft -> shaft.spawnGem() != null).toList();
		spawnGemShare = known.size() < ENOUGH_SPAWNS ? null : average(known, shaft -> shaft.spawnGem().equals(shaft.type()) ? 1 : 0);
	}

	private static List<Shaft> shafts(List<Session> sessions) {
		return sessions.stream().flatMap(session -> session.shafts().stream()).toList();
	}

	private static List<Shaft> measured(List<Shaft> shafts) {
		return shafts.stream().filter(shaft -> shaft.stay() == Stay.MINED).toList();
	}

	private static <T> double sum(List<T> list, ToDoubleFunction<T> value) {
		return list.stream().mapToDouble(value).sum();
	}

	private static <T> double average(List<T> list, ToDoubleFunction<T> value) {
		return list.stream().mapToDouble(value).average().orElse(0);
	}

	private Mined averageMined(List<Shaft> measured) {
		List<Mined> all = measured.stream().map(Shaft::mined).toList();
		// ticks differ per gem strength, so they come from ticksOf(). a corpse you open adds its own Pristine
		return new Mined(average(all, Mined::seconds), average(all, Mined::setup), average(all, Mined::boost), 0, 0, average(all, Mined::efficiency),
				average(all, Mined::spread), average(all, Mined::gems),
				average(measured, shaft -> shaft.mined().flawed() - shaft.flawedPerCorpse() * CorpseCounts.looted(shaft.corpses())));
	}

	private static void openedShares(List<Shaft> of, Map<String, Double> shares) {
		Map<String, int[]> counts = new HashMap<>();
		for (Shaft shaft : of) {
			shaft.corpses().forEach((type, count) -> {
				int[] sum = counts.computeIfAbsent(type, t -> new int[2]);
				sum[0] += count.looted();
				sum[1] += count.total();
			});
		}
		counts.forEach((type, sum) -> shares.put(type, (double) sum[0] / sum[1]));
	}

	private void lootAndKeys(List<Shaft> every) {
		Map<String, List<Opened>> byType = new HashMap<>();
		for (Shaft shaft : every) {
			for (Opened corpse : shaft.opened()) byType.computeIfAbsent(corpse.type(), t -> new ArrayList<>()).add(corpse);
		}
		byType.forEach((type, opened) -> {
			loot.put(type, average(opened, Opened::loot));
			keys.put(type, average(opened.subList(Math.max(0, opened.size() - LAST_KEYS), opened.size()), Opened::key));
		});
	}

	private static Map<String, Double> averageCorpses(List<Shaft> of) {
		Set<String> types = new HashSet<>();
		for (Shaft shaft : of) types.addAll(shaft.corpses().keySet());
		Map<String, Double> averages = new HashMap<>();
		for (String type : types) {
			averages.put(type, average(of, shaft -> shaft.corpses().containsKey(type) ? shaft.corpses().get(type).total() : 0));
		}
		return averages;
	}

	double gain(Shaft shaft) {
		return shaft.net() - rate * shaft.seconds();
	}

	Ticks ticksOf(String type) {
		int strength = data.gem(type).strength();
		Ticks own = ticks.get(strength);
		if (own != null) return own;
		int near = data.strengths().stream().filter(ticks::containsKey).min(Comparator.comparingInt(s -> Math.abs(s - strength))).orElseThrow();
		Ticks other = ticks.get(near);
		return new Ticks(Math.max(data.value("min_ticks"), other.normal() * strength / near), other.boost());
	}

	Map<String, Double> averageCorpses(String type) {
		return VANGUARD.equals(type) ? vanguardCorpses : corpses;
	}

	double openedShare(String corpse, boolean stayed) {
		return stayed ? openedStaying.getOrDefault(corpse, 1.0) : openedSkipping.getOrDefault(corpse, 0.0);
	}

	// null = never opened one
	Double lootOf(String corpse) {
		return loot.get(corpse);
	}

	double keyOf(String corpse) {
		return keys.getOrDefault(corpse, 0.0);
	}
}
