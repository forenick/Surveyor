package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.AbilityExpired;
import dev.skysurveyor.detection.ShaftEvent.ColdChanged;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;
import dev.skysurveyor.detection.ShaftTracker;

public final class MiningMeter {
	static final int MODE_MIN = 10;
	static final long PAUSE_MILLIS = 5_000;
	public static final String BOOST = "Mining Speed Boost";
	public static final long TICK_MILLIS = 50;
	private static final int TIME_CAP = 40;
	static final int MIN_TICKS = 4;
	// under this many clean breaks the exact time reads worse than the most common count
	static final int EXACT_MIN = 60;
	// all three unconfirmed, a first fit on one player's shafts
	// ping alone makes this share of the breaks one tick faster
	private static final double NOISE = 0.18;
	// the next count is at least this close to the most common one = the block really takes both
	private static final double EVEN = 0.65;
	// a smaller share of faster breaks than this counts as ping
	private static final double SURE = 0.2;

	private record Break(long at, String block, int ticks, boolean clean, boolean boost, int spread, int cold, int coldRes, Set<String> effects) {
	}

	private record Span(long from, long to) {
		long inside(long start, long end) {
			return Math.max(0, Math.min(to, end) - Math.max(from, start));
		}
	}

	private record Kind(String block, boolean boost) {
	}

	private record Time(double whole, double exact) {
	}

	private final List<Break> breaks = new ArrayList<>();
	private final List<Span> boosts = new ArrayList<>();
	private final List<Span> pauses = new ArrayList<>();
	private long boostSince = -1;
	private long lastHitAt = -1;
	private int cold = -1; // -1 = not seen since the world change
	private int coldRes = -1; // -1 = not in the tab list, players can hide it
	private Set<String> effects;

	public void onWorldChange() {
		breaks.clear();
		boosts.clear();
		pauses.clear();
		// after a warp no message says that the boost ended
		boostSince = -1;
		lastHitAt = -1;
		cold = -1;
		coldRes = -1;
	}

	public void onColdResistance(int value) {
		coldRes = value;
	}

	public void onEffects(Set<String> running) {
		effects = Set.copyOf(running);
	}

	public void onEvent(ShaftEvent event, long now) {
		switch (event) {
			case PickaxeAbility used when BOOST.equals(used.ability()) -> {
				endBoost(now);
				boostSince = now;
			}
			case AbilityExpired expired when BOOST.equals(expired.ability()) -> {
				endBoost(now);
				boostSince = -1;
			}
			case ColdChanged changed -> cold = Math.abs(changed.cold());
			default -> {
			}
		}
	}

	private void endBoost(long now) {
		if (boostSince >= 0) boosts.add(new Span(boostSince, now));
	}

	public boolean boosting() {
		return boostSince >= 0;
	}

	public long lastAt() {
		long last = lastHitAt;
		if (!breaks.isEmpty()) last = Math.max(last, breaks.getLast().at());
		return last;
	}

	public void startOver() {
		breaks.clear();
		boosts.clear();
		pauses.clear();
		lastHitAt = -1;
	}

	public void onHit(long now) {
		if (lastHitAt >= 0 && now - lastHitAt > PAUSE_MILLIS) pauses.add(new Span(lastHitAt, now));
		lastHitAt = now;
	}

	public void onBreak(long now, String block, int ticks, boolean clean, int spread) {
		breaks.add(new Break(now, block, Math.max(0, ticks), clean, boosting(), Math.max(0, spread), cold, coldRes, effects));
	}

	static boolean sameKind(String a, String b) {
		return a.equals(b) || a.equals(b + "_pane") || b.equals(a + "_pane");
	}

	public static int spread(String block, List<String> gone) {
		int spread = 0;
		for (String other : gone) {
			if (sameKind(block, other)) spread++;
		}
		return spread;
	}

	public MiningStats stats(long entered, long now) {
		String main = mainBlock();
		if (main == null) return null;
		long start = entered;
		for (Break b : breaks) {
			if (sameKind(b.block(), main)) {
				double ticks = b.clean() ? b.ticks() : breakTime(new Kind(main, b.boost()), entered).whole();
				start = Math.max(entered, b.at() - Math.round(ticks * TICK_MILLIS));
				break;
			}
		}
		long from = start;
		Map<Kind, Time> times = new HashMap<>();
		int blocks = 0;
		int spread = 0;
		double normalTicks = 0;
		double boostTicks = 0;
		double exactNormal = 0;
		double exactBoost = 0;
		int normal = 0;
		int boosted = 0;
		long coldSum = 0;
		int withCold = 0;
		Map<Integer, Integer> coldRes = new TreeMap<>();
		Map<String, Integer> effects = new TreeMap<>();
		boolean told = false;
		for (Break b : breaks) {
			if (b.at() < start || !sameKind(b.block(), main)) continue;
			blocks++;
			spread += b.spread();
			if (b.cold() >= 0) {
				coldSum += b.cold();
				withCold++;
			}
			if (b.coldRes() >= 0) coldRes.merge(b.coldRes(), 1, Integer::sum);
			if (b.effects() != null) {
				told = true;
				for (String id : b.effects()) effects.merge(id, 1, Integer::sum);
			}
			Time time = times.computeIfAbsent(new Kind(b.block(), b.boost()), kind -> breakTime(kind, from));
			if (b.boost()) {
				boostTicks += time.whole();
				exactBoost += time.exact();
				boosted++;
			} else {
				normalTicks += time.whole();
				exactNormal += time.exact();
				normal++;
			}
		}
		Span openPause = lastHitAt >= 0 && now - lastHitAt > PAUSE_MILLIS ? new Span(lastHitAt, now) : null;
		Kind mainNormal = new Kind(main, false);
		Time blockTime = breaks.stream().anyMatch(b -> b.at() >= from && !b.boost() && b.block().equals(main))
				? times.computeIfAbsent(mainNormal, kind -> breakTime(kind, from)) : null;
		return new MiningStats(Math.max(0, now - start), start - entered, blocks, spread, main,
				normal == 0 ? null : normalTicks / normal, boosted == 0 ? null : boostTicks / boosted, boostMillis(start, now),
				total(pauses, openPause, start, now), blockTime == null ? null : blockTime.whole(), boosted,
				withCold == 0 ? null : (double) coldSum / withCold, coldRes.isEmpty() ? null : coldRes, told ? effects : null,
				exactNormal == normalTicks ? null : exactNormal / normal, exactBoost == boostTicks ? null : exactBoost / boosted,
				blockTime == null || blockTime.exact() == blockTime.whole() ? null : blockTime.exact());
	}

	public Double window(long from, long to, String main, Double ticks, Double boostTicks) {
		if (to <= from) return null;
		int blocks = 0;
		for (Break b : breaks) {
			if (b.at() >= from && b.at() < to && sameKind(b.block(), main)) blocks++;
		}
		double nonstop = Efficiency.nonstop(to - from, boostMillis(from, to), ticks, boostTicks);
		return nonstop <= 0 ? null : blocks / nonstop;
	}

	long boostMillis(long start, long now) {
		return total(boosts, boostSince >= 0 ? new Span(boostSince, now) : null, start, now);
	}

	private static long total(List<Span> closed, Span open, long start, long end) {
		long sum = open == null ? 0 : open.inside(start, end);
		for (Span span : closed) sum += span.inside(start, end);
		return sum;
	}

	// by time and not by count, insta-mined Hard Stone would win that
	private String mainBlock() {
		Map<String, Long> time = new LinkedHashMap<>();
		Set<String> slow = new HashSet<>();
		for (Break b : breaks) {
			if (b.ticks() > MIN_TICKS && !ShaftTracker.FOSSIL_BLOCKS.contains(b.block())) slow.add(base(b.block()));
		}
		for (Break b : breaks) {
			if (slow.contains(base(b.block()))) time.merge(base(b.block()), (long) Math.min(b.ticks(), TIME_CAP), Long::sum);
		}
		String kind = null;
		for (Map.Entry<String, Long> e : time.entrySet()) {
			if (kind == null || e.getValue() > time.get(kind)) kind = e.getKey();
		}
		Map<String, Integer> counts = new LinkedHashMap<>();
		String main = null;
		for (Break b : breaks) {
			if (!base(b.block()).equals(kind)) continue;
			int count = counts.merge(b.block(), 1, Integer::sum);
			if (main == null || count > counts.get(main)) main = b.block();
		}
		return main;
	}

	private static String base(String block) {
		return block.endsWith("_pane") ? block.substring(0, block.length() - "_pane".length()) : block;
	}

	private Time breakTime(Kind kind, long start) {
		List<Integer> clean = new ArrayList<>();
		int shortest = Integer.MAX_VALUE;
		for (Break b : breaks) {
			if (b.at() < start || b.boost() != kind.boost() || !b.block().equals(kind.block())) continue;
			shortest = Math.min(shortest, b.ticks());
			if (b.clean()) clean.add(b.ticks());
		}
		double whole = clean.size() >= MODE_MIN ? mode(clean) : earlyTicks(kind, start, Math.max(1, shortest == Integer.MAX_VALUE ? 1 : shortest));
		return new Time(whole, clean.size() >= EXACT_MIN ? exactTicks(clean) : whole);
	}

	// an average of the first few reads too slow and put efficiency over 100%
	// a block and its pane take about as long, so together they say it sooner
	private int earlyTicks(Kind kind, long start, int shortest) {
		List<Integer> clean = new ArrayList<>();
		List<Integer> all = new ArrayList<>();
		for (Break b : breaks) {
			if (b.at() < start || b.boost() != kind.boost() || !sameKind(b.block(), kind.block())) continue;
			if (b.clean()) clean.add(b.ticks());
			if (b.ticks() >= MIN_TICKS) all.add(b.ticks());
		}
		if (clean.size() >= MODE_MIN) return mode(clean);
		if (all.isEmpty()) return shortest;
		Collections.sort(all);
		return all.get((all.size() - 1) / 2);
	}

	// Hypixel pays back the time lost to rounding up: a 10.6 tick block breaks in 11, now and then in 10
	// rounding down stays, 10.4 is always 10
	static double exactTicks(List<Integer> values) {
		int mode = mode(values);
		// at the floor ping alone gives as many 5s as a real 4.5 would
		if (mode <= MIN_TICKS) return mode;
		int most = Collections.frequency(values, mode);
		int slower = Collections.frequency(values, mode + 1);
		// both neighbours high = ping
		int whole = slower >= 2 * Collections.frequency(values, mode - 1) && slower >= EVEN * most ? mode + 1 : mode;
		double fast = Collections.frequency(values, whole - 1);
		double share = (fast / (fast + Collections.frequency(values, whole)) - NOISE) / (1 - 2 * NOISE);
		return share < SURE ? whole : whole - Math.min(0.5, share);
	}

	static int mode(List<Integer> values) {
		Map<Integer, Integer> counts = new TreeMap<>();
		for (int value : values) counts.merge(value, 1, Integer::sum);
		int best = 0;
		int most = 0;
		for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
			if (e.getValue() > most) {
				most = e.getValue();
				best = e.getKey();
			}
		}
		return Math.max(1, best);
	}
}
