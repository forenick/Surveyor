package dev.skysurveyor.corpse;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.Shaft;

// one shafts corpses: fixed spots + corpse stands seen + ur loots
public final class CorpseMap {
	// display choices, box around the stand
	public static final double HALF_WIDTH = 0.5;
	public static final double HEIGHT = 1;
	// stand on a fixed spot. spots are the middle of the stands seen there
	static final double SAME_SPOT = 2.5;
	// loot msg comes w/ u next to the corpse, stand doesnt go (logs 12-08)
	static final double LOOT_REACH = 6;

	// rgb -1 = no corpse seen there yet, settings colour
	public record Box(Spot at, CorpseType type, int rgb) {
	}

	private record Stand(int id, CorpseType type, int rgb, Spot at) {
	}

	private Shaft shaft;
	private final Map<Integer, Stand> stands = new LinkedHashMap<>();
	private final Set<Integer> lootedStands = new HashSet<>();
	private final List<Spot> lootedSpots = new ArrayList<>();
	// last boxes() call, for a loot w/o a stand
	private List<Spot> fixed = List.of();

	// rgb -1 = no dye, type colour
	public void onStand(Shaft shaft, int id, CorpseType type, int rgb, double x, double y, double z) {
		forShaft(shaft);
		if (shaft == null || type == null) return;
		// corpses dont move, 1st sighting stays
		stands.putIfAbsent(id, new Stand(id, type, rgb < 0 ? type.argb() & 0xFFFFFF : rgb, new Spot(x, y, z)));
	}

	// type = tab list label, f.e. "Tungsten"
	public void onLoot(Shaft shaft, String type, double x, double y, double z) {
		forShaft(shaft);
		if (shaft == null) return;
		Stand best = null;
		double bestDistance = LOOT_REACH;
		for (Stand stand : stands.values()) {
			if (lootedStands.contains(stand.id()) || stand.type() != CorpseType.of(type)) continue;
			double d = distance(stand.at(), x, y, z);
			if (d <= bestDistance) {
				best = stand;
				bestDistance = d;
			}
		}
		if (best != null) {
			lootedStands.add(best.id());
			return;
		}
		// stand never seen, the spot then
		Spot spot = nearest(fixed, x, y, z, LOOT_REACH);
		if (spot != null) lootedSpots.add(spot);
	}

	// looted + empty ones left out. empty = nothing to draw
	public List<Box> boxes(Shaft shaft, List<Spot> fixed) {
		forShaft(shaft);
		this.fixed = fixed;
		if (shaft == null || shaft.id() == null || allLooted(shaft.corpses())) return List.of();
		List<Box> out = new ArrayList<>();
		Set<Integer> placed = new HashSet<>();
		boolean allFound = allFound(shaft.corpses());
		for (Spot spot : fixed) {
			Stand stand = nearestStand(spot);
			if (stand != null) {
				placed.add(stand.id());
				if (!lootedStands.contains(stand.id())) out.add(new Box(stand.at(), stand.type(), stand.rgb()));
				continue;
			}
			// every corpse in the tab list seen, the rest is empty
			if (allFound || nearest(lootedSpots, spot.x(), spot.y(), spot.z(), SAME_SPOT) != null) continue;
			out.add(new Box(spot, null, -1));
		}
		// spot not in corpse_spots.txt
		for (Stand stand : stands.values()) {
			if (!placed.contains(stand.id()) && !lootedStands.contains(stand.id())) out.add(new Box(stand.at(), stand.type(), stand.rgb()));
		}
		return out;
	}

	// empty = no tab list yet
	static boolean allLooted(List<Corpse> corpses) {
		return !corpses.isEmpty() && corpses.stream().allMatch(Corpse::looted);
	}

	private boolean allFound(List<Corpse> corpses) {
		return !corpses.isEmpty() && stands.size() >= corpses.size();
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

	private Stand nearestStand(Spot spot) {
		Stand best = null;
		double bestDistance = SAME_SPOT;
		for (Stand stand : stands.values()) {
			double d = feet(stand.at(), spot);
			if (d <= bestDistance) {
				best = stand;
				bestDistance = d;
			}
		}
		return best;
	}

	private static Spot nearest(List<Spot> spots, double x, double y, double z, double within) {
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

	private static double feet(Spot a, Spot b) {
		double dx = a.x() - b.x();
		double dy = a.y() - b.y();
		double dz = a.z() - b.z();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private void forShaft(Shaft shaft) {
		if (shaft == this.shaft) return;
		this.shaft = shaft;
		stands.clear();
		lootedStands.clear();
		lootedSpots.clear();
		fixed = List.of();
	}
}
