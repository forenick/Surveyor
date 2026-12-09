package dev.skysurveyor.corpse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.Shaft;

// one shafts corpse spots: candidates for the pings, what u looted, what u saw
public final class CorpseMap {
	// display choices, box around the stand
	public static final double HALF_WIDTH = 0.5;
	public static final double HEIGHT = 1;
	// stand on a fixed spot. spots are the middle of the stands seen there
	static final double SAME_SPOT = 2.5;
	// loot msg comes w/ u next to the corpse (logs 12-08)
	static final double LOOT_REACH = 6;

	// type null + rgb -1 = not seen yet, settings colour
	public record Box(Spot at, CorpseType type, int rgb) {
	}

	private Shaft shaft;
	private final List<Spot> looted = new ArrayList<>();
	// spot -> the stand u saw there, in line of sight only
	private final Map<Spot, Box> seen = new LinkedHashMap<>();

	// spots the pings may point to: not looted, not all done
	public List<Spot> candidates(Shaft shaft, List<Spot> fixed) {
		forShaft(shaft);
		if (shaft == null || shaft.id() == null || allLooted(shaft.corpses())) return List.of();
		return fixed.stream().filter(spot -> !looted.contains(spot)).toList();
	}

	// nearest spot, any type. a spot can hold any corpse
	public void onLoot(Shaft shaft, List<Spot> fixed, double x, double y, double z) {
		forShaft(shaft);
		if (shaft == null) return;
		Spot spot = nearest(fixed, x, y, z, LOOT_REACH);
		if (spot != null && !looted.contains(spot)) looted.add(spot);
	}

	// rgb -1 = no dye, type colour
	public void onSeen(Shaft shaft, Spot spot, CorpseType type, int rgb, double x, double y, double z) {
		forShaft(shaft);
		if (shaft == null || type == null) return;
		seen.putIfAbsent(spot, new Box(new Spot(x, y, z), type, rgb < 0 ? type.argb() & 0xFFFFFF : rgb));
	}

	public boolean seen(Spot spot) {
		return seen.containsKey(spot);
	}

	// only spots the pings confirmed
	public List<Box> boxes(Shaft shaft, List<Spot> fixed, List<Spot> confirmed) {
		List<Spot> open = candidates(shaft, fixed);
		List<Box> out = new ArrayList<>();
		for (Spot spot : confirmed) {
			if (!open.contains(spot)) continue;
			Box box = seen.get(spot);
			out.add(box != null ? box : new Box(spot, null, -1));
		}
		return out;
	}

	// empty = no tab list yet
	static boolean allLooted(List<Corpse> corpses) {
		return !corpses.isEmpty() && corpses.stream().allMatch(Corpse::looted);
	}

	// nearest point of the box, 0 inside
	public static double distance(Spot spot, double x, double y, double z) {
		double dx = Math.max(0, Math.abs(x - spot.x()) - HALF_WIDTH);
		double dy = Math.max(0, Math.max(spot.y() - y, y - (spot.y() + HEIGHT)));
		double dz = Math.max(0, Math.abs(z - spot.z()) - HALF_WIDTH);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	public static String label(Box box, double distance) {
		return (box.type() == null ? "Corpse" : box.type().label()) + " " + Math.round(distance) + "m";
	}

	static Spot nearest(List<Spot> spots, double x, double y, double z, double within) {
		Spot best = null;
		double bestDistance = within;
		for (Spot spot : spots) {
			double d = distance(spot, x, y, z);
			if (d <= bestDistance) {
				best = spot;
				bestDistance = d;
			}
		}
		return best;
	}

	private void forShaft(Shaft shaft) {
		if (shaft == this.shaft) return;
		this.shaft = shaft;
		looted.clear();
		seen.clear();
	}
}
