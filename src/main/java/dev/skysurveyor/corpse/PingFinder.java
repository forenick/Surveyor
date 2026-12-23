package dev.skysurveyor.corpse;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.detection.Shaft;

// the pitch of a ping is the distance to the nearest unlooted corpse, so a spot closer than that is empty
// a spot is proven once it is the only one left that fits a ping
public final class PingFinder {
	// pitch 2 is right on the corpse, 1 is this far away. measured, like the formula in distance()
	static final double RANGE = 20;
	// Hypixel sends the pitch rounded down to 1/63, so a ping gives a range and not one distance
	static final int STEPS = 63;
	static final double SLACK = 0.5;
	static final int MAX_PINGS = 40;

	record Ping(double x, double y, double z, double near, double far) {
	}

	private final List<Ping> pings = new ArrayList<>();
	private final Set<Spot> confirmed = new LinkedHashSet<>();
	private final Set<Spot> ruledOut = new HashSet<>();
	private Shaft shaft;

	static double distance(double pitch) {
		return RANGE * Math.sqrt(Math.max(0, 2 - pitch));
	}

	static Ping ping(double x, double y, double z, float pitch) {
		int step = Math.round(pitch * STEPS);
		return new Ping(x, y, z, distance((step + 1) / (double) STEPS), distance(step / (double) STEPS));
	}

	public void onPing(Shaft shaft, double x, double y, double z, float pitch, List<Spot> candidates, boolean complete) {
		forShaft(shaft);
		if (shaft == null) return;
		pings.add(ping(x, y, z, pitch));
		if (pings.size() > MAX_PINGS) pings.removeFirst();
		for (Spot spot : candidates) {
			if (contradicted(spot, pings)) ruledOut.add(spot);
		}
		confirmed.removeAll(ruledOut);
		// a corpse on a spot missing from the list can sit as far away as a listed one, however many pings agree
		if (!complete) return;
		confirmed.addAll(prove(candidates.stream().filter(spot -> !ruledOut.contains(spot)).toList(), pings));
	}

	// another corpse is the nearest now, older pings point at the looted one
	public void onLoot(Shaft shaft) {
		forShaft(shaft);
		pings.clear();
	}

	public List<Spot> confirmed(Shaft shaft) {
		return shaft != this.shaft ? List.of() : List.copyOf(confirmed);
	}

	public Set<Spot> ruledOut(Shaft shaft) {
		return shaft != this.shaft ? Set.of() : Set.copyOf(ruledOut);
	}

	static List<Spot> prove(List<Spot> candidates, List<Ping> pings) {
		List<Spot> open = candidates.stream().filter(spot -> !contradicted(spot, pings)).toList();
		List<Spot> out = new ArrayList<>();
		for (Spot spot : open) {
			List<Ping> hits = pings.stream().filter(ping -> matches(spot, ping)).toList();
			if (hits.isEmpty()) continue;
			boolean twin = open.stream().anyMatch(other -> other != spot && hits.stream().allMatch(ping -> matches(other, ping)));
			if (!twin) out.add(spot);
		}
		return out;
	}

	static boolean matches(Spot spot, Ping ping) {
		double far = far(spot, ping);
		return far >= ping.near() - SLACK && far <= ping.far() + SLACK;
	}

	static boolean contradicted(Spot spot, List<Ping> pings) {
		return pings.stream().anyMatch(ping -> far(spot, ping) < ping.near() - SLACK);
	}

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
		ruledOut.clear();
	}
}
