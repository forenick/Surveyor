package dev.skysurveyor.corpse;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.detection.Shaft;

// organ donor: a harp ping at u, its pitch = how far the nearest unlooted corpse is.
// no ping past 20, looted ones dont count (log 12-09 21-28, 18 pings, off by 0.3 at most).
// a spot only counts once the pings prove it (nick 12-09). idea from PR 3 (NotWilcode)
public final class PingFinder {
	// pitch 2 = on it, 1 = 20 away
	static final double RANGE = 20;
	// formula 0.3 + spot vs stand + feet vs ping
	static final double TOL = 1.5;
	// two pings this far apart pin a spot, one sphere doesnt
	static final double SPREAD = 3;
	static final int MIN_MATCHES = 2;
	static final int MAX_PINGS = 40;

	// d = distance the pitch says
	record Ping(double x, double y, double z, double d) {
	}

	private final List<Ping> pings = new ArrayList<>();
	private final Set<Spot> confirmed = new LinkedHashSet<>();
	private Shaft shaft;

	static double distance(float pitch) {
		return RANGE * Math.sqrt(Math.max(0, 2 - pitch));
	}

	// candidates = spots not looted
	public void onPing(Shaft shaft, double x, double y, double z, float pitch, List<Spot> candidates) {
		forShaft(shaft);
		if (shaft == null) return;
		pings.add(new Ping(x, y, z, distance(pitch)));
		if (pings.size() > MAX_PINGS) pings.removeFirst();
		// a later ping can rule out a proven one too
		confirmed.removeIf(spot -> contradicted(spot, pings));
		confirmed.addAll(prove(candidates, pings));
	}

	// nearest unlooted changes, old pings point elsewhere
	public void onLoot(Shaft shaft) {
		forShaft(shaft);
		pings.clear();
	}

	// stays until the shaft ends, looted ones filtered by CorpseMap
	public List<Spot> confirmed(Shaft shaft) {
		return shaft != this.shaft ? List.of() : List.copyOf(confirmed);
	}

	// spots w/ 2+ matching pings from apart, none closer than a ping says, nobody else explains them
	static List<Spot> prove(List<Spot> candidates, List<Ping> pings) {
		List<Spot> open = candidates.stream().filter(spot -> !contradicted(spot, pings)).toList();
		List<Spot> out = new ArrayList<>();
		for (Spot spot : open) {
			List<Ping> hits = pings.stream().filter(ping -> matches(spot, ping)).toList();
			if (hits.size() < MIN_MATCHES || !spread(hits)) continue;
			boolean twin = open.stream().anyMatch(other -> other != spot && hits.stream().allMatch(ping -> matches(other, ping)));
			if (!twin) out.add(spot);
		}
		return out;
	}

	static boolean matches(Spot spot, Ping ping) {
		return Math.abs(far(spot, ping) - ping.d()) <= TOL;
	}

	// a corpse there would ping closer
	static boolean contradicted(Spot spot, List<Ping> pings) {
		return pings.stream().anyMatch(ping -> far(spot, ping) < ping.d() - TOL);
	}

	private static boolean spread(List<Ping> hits) {
		for (Ping a : hits) {
			for (Ping b : hits) {
				double dx = a.x() - b.x();
				double dy = a.y() - b.y();
				double dz = a.z() - b.z();
				if (dx * dx + dy * dy + dz * dz >= SPREAD * SPREAD) return true;
			}
		}
		return false;
	}

	// stand feet to where u stood
	private static double far(Spot spot, Ping ping) {
		double dx = spot.x() - ping.x();
		double dy = spot.y() - ping.y();
		double dz = spot.z() - ping.z();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private void forShaft(Shaft shaft) {
		if (shaft == this.shaft) return;
		this.shaft = shaft;
		pings.clear();
		confirmed.clear();
	}
}
