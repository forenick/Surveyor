package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.AbilityExpired;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;

// blocks broken since the last world change + how long each kind takes. plain java
// break time is measured, never worked out from mining speed (tab list is short for gems, research/11)
public final class MiningMeter {
	// display choices, not game numbers
	static final int MODE_MIN = 10;
	static final long PAUSE_MILLIS = 5_000;
	static final String BOOST = "Mining Speed Boost";
	private static final long TICK_MILLIS = 50;

	// clean = hit w/o a break until it went, only those time a kind
	private record Break(long at, String block, int ticks, boolean clean, boolean boost, int spread) {
	}

	private record Span(long from, long to) {
		long inside(long start, long end) {
			return Math.max(0, Math.min(to, end) - Math.max(from, start));
		}
	}

	private final List<Break> breaks = new ArrayList<>();
	private final List<Span> boosts = new ArrayList<>();
	private final List<Span> pauses = new ArrayList<>();
	private long boostSince = -1;
	private long lastHitAt = -1;

	// boost never outlives a world change
	public void onWorldChange() {
		breaks.clear();
		boosts.clear();
		pauses.clear();
		boostSince = -1;
		lastHitAt = -1;
	}

	public void onEvent(ShaftEvent event, long now) {
		switch (event) {
			case PickaxeAbility used when BOOST.equals(used.ability()) -> {
				// expired msg missed, cant be on twice
				if (boostSince >= 0) boosts.add(new Span(boostSince, now));
				boostSince = now;
			}
			case AbilityExpired expired when BOOST.equals(expired.ability()) -> {
				if (boostSince >= 0) boosts.add(new Span(boostSince, now));
				boostSince = -1;
			}
			default -> {
			}
		}
	}

	public boolean boosting() {
		return boostSince >= 0;
	}

	// each new block hit (AttackBlockCallback), so a gap is never much over a break time
	public void onHit(long now) {
		if (lastHitAt >= 0 && now - lastHitAt > PAUSE_MILLIS) pauses.add(new Span(lastHitAt, now));
		lastHitAt = now;
	}

	// ticks = 1st hit to gone
	public void onBreak(long now, String block, int ticks, boolean clean, int spread) {
		breaks.add(new Break(now, block, Math.max(0, ticks), clean, boosting(), Math.max(0, spread)));
	}

	// null = nothing broken since the world change
	public MiningStats stats(long entered, long now) {
		if (breaks.isEmpty()) return null;
		String main = mainBlock();
		long start = entered;
		for (Break b : breaks) {
			if (b.block().equals(main)) {
				// its 1st hit, not when it went
				start = Math.max(entered, b.at() - b.ticks() * TICK_MILLIS);
				break;
			}
		}
		Map<String, Double> times = new HashMap<>();
		int blocks = 0;
		int spread = 0;
		double normalTicks = 0;
		double boostTicks = 0;
		int normal = 0;
		int boosted = 0;
		for (Break b : breaks) {
			if (b.at() < start) continue;
			blocks++;
			spread += b.spread();
			double time = times.computeIfAbsent(b.block() + (b.boost() ? "+" : "-"), key -> breakTime(b.block(), b.boost()));
			if (b.boost()) {
				boostTicks += time;
				boosted++;
			} else {
				normalTicks += time;
				normal++;
			}
		}
		long boostMillis = 0;
		for (Span boost : boosts) boostMillis += boost.inside(start, now);
		if (boostSince >= 0) boostMillis += new Span(boostSince, now).inside(start, now);
		long paused = 0;
		for (Span pause : pauses) paused += pause.inside(start, now);
		if (lastHitAt >= 0 && now - lastHitAt > PAUSE_MILLIS) paused += new Span(lastHitAt, now).inside(start, now);
		return new MiningStats(Math.max(0, now - start), start - entered, blocks, spread, main,
				normal == 0 ? null : normalTicks / normal, boosted == 0 ? null : boostTicks / boosted, boostMillis, paused);
	}

	// most broken kind, ties = first seen
	private String mainBlock() {
		Map<String, Integer> counts = new HashMap<>();
		String main = null;
		for (Break b : breaks) {
			int count = counts.merge(b.block(), 1, Integer::sum);
			if (main == null || count > counts.get(main)) main = b.block();
		}
		return main;
	}

	// MODE_MIN clean breaks = their most common time, fewer = the average
	private double breakTime(String block, boolean boost) {
		List<Integer> clean = new ArrayList<>();
		List<Integer> all = new ArrayList<>();
		for (Break b : breaks) {
			if (b.boost() != boost || !b.block().equals(block)) continue;
			all.add(b.ticks());
			if (b.clean()) clean.add(b.ticks());
		}
		if (clean.size() >= MODE_MIN) return mode(clean);
		List<Integer> few = clean.isEmpty() ? all : clean;
		return Math.max(1, few.stream().mapToInt(Integer::intValue).average().orElse(1));
	}

	// ties = the shorter one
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
