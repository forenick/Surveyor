package dev.skysurveyor.corpse;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.detection.Shaft;

// organ donor pings, faster + higher closer to a corpse. from PR 3 (NotWilcode), no ping in the logs yet
// a spot only counts once the pings prove it (nick 12-09)
public final class PingFinder {
	// his numbers, unconfirmed
	static final double RADIUS = 20;
	static final long MIN_GAP_MILLIS = 100;
	static final long MAX_GAP_MILLIS = 10_000;
	static final int MAX_PINGS = 12;
	static final int MIN_PINGS = 4;
	static final double MIN_SCORE = 0.6;
	static final double MIN_LEAD = 0.12;

	// gap = millis since the ping before
	record Ping(double x, double y, double z, long gap, float pitch) {
	}

	private final List<Ping> pings = new ArrayList<>();
	private Shaft shaft;
	private long last = -1;
	private final Set<Spot> confirmed = new LinkedHashSet<>();

	// candidates = spots not looted
	public void onPing(Shaft shaft, long now, double x, double y, double z, float pitch, List<Spot> candidates) {
		forShaft(shaft);
		if (shaft == null) return;
		List<Spot> near = candidates.stream().filter(spot -> distance(spot, x, y, z) <= RADIUS).toList();
		if (near.isEmpty()) return;
		long gap = last < 0 ? 0 : now - last;
		// one ping can come twice
		if (gap > 0 && gap < MIN_GAP_MILLIS) return;
		if (gap > MAX_GAP_MILLIS) {
			pings.clear();
			gap = 0;
		}
		last = now;
		if (gap > 0) {
			pings.add(new Ping(x, y, z, gap, pitch));
			if (pings.size() > MAX_PINGS) pings.removeFirst();
		}
		Spot proven = infer(candidates, pings);
		if (proven == null) return;
		confirmed.add(proven);
		// next corpse needs its own pings
		pings.clear();
	}

	// stays until the shaft ends, looted ones filtered by CorpseMap
	public List<Spot> confirmed(Shaft shaft) {
		return shaft != this.shaft ? List.of() : List.copyOf(confirmed);
	}

	// best spot where pings speed up + go higher as u get closer
	static Spot infer(List<Spot> candidates, List<Ping> pings) {
		if (pings.size() < MIN_PINGS) return null;
		Spot best = null;
		double bestScore = -1;
		double secondScore = -1;
		for (Spot candidate : candidates) {
			List<Double> distances = new ArrayList<>();
			List<Double> gaps = new ArrayList<>();
			List<Double> pitches = new ArrayList<>();
			for (Ping ping : pings) {
				double distance = distance(candidate, ping.x(), ping.y(), ping.z());
				if (distance > RADIUS) continue;
				distances.add(distance);
				gaps.add((double) ping.gap());
				pitches.add((double) ping.pitch());
			}
			if (distances.size() < MIN_PINGS) continue;
			double score = (rankCorrelation(distances, gaps) - rankCorrelation(distances, pitches)) / 2;
			if (score > bestScore) {
				secondScore = bestScore;
				bestScore = score;
				best = candidate;
			} else if (score > secondScore) {
				secondScore = score;
			}
		}
		return bestScore >= MIN_SCORE && bestScore - secondScore >= MIN_LEAD ? best : null;
	}

	// spearman
	static double rankCorrelation(List<Double> a, List<Double> b) {
		double[] ra = ranks(a);
		double[] rb = ranks(b);
		double ma = mean(ra);
		double mb = mean(rb);
		double top = 0;
		double sa = 0;
		double sb = 0;
		for (int i = 0; i < ra.length; i++) {
			top += (ra[i] - ma) * (rb[i] - mb);
			sa += (ra[i] - ma) * (ra[i] - ma);
			sb += (rb[i] - mb) * (rb[i] - mb);
		}
		double bottom = Math.sqrt(sa * sb);
		return bottom == 0 ? 0 : top / bottom;
	}

	// ties share the middle rank
	private static double[] ranks(List<Double> values) {
		double[] ranks = new double[values.size()];
		for (int i = 0; i < values.size(); i++) {
			int below = 0;
			int tied = 0;
			for (double value : values) {
				if (value < values.get(i)) below++;
				else if (value == values.get(i)) tied++;
			}
			ranks[i] = below + (tied + 1) / 2.0;
		}
		return ranks;
	}

	private static double mean(double[] values) {
		double total = 0;
		for (double value : values) total += value;
		return total / values.length;
	}

	private static double distance(Spot spot, double x, double y, double z) {
		return CorpseMap.distance(spot, x, y, z);
	}

	private void forShaft(Shaft shaft) {
		if (shaft == this.shaft) return;
		this.shaft = shaft;
		pings.clear();
		last = -1;
		confirmed.clear();
	}
}
