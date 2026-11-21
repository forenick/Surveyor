package dev.skysurveyor.hud;

import dev.skysurveyor.data.FossilSpots;
import dev.skysurveyor.data.FossilSpots.Spot;
import dev.skysurveyor.detection.Shaft;

// fossil waypoint from fossil_spots.txt only, never read from the world. plain java
public final class FossilWaypoint {
	// display choices, not game numbers. scale per meter keeps the label ~same size on screen
	static final double SCALE_PER_METER = 0.08;
	static final float MIN_SCALE = 0.4f;
	// fill tints the whole screen from inside, so only from further off
	static final double FILL_FROM = 5;

	private FossilWaypoint() {
	}

	// null = not in a shaft w/ a known fossil
	public static Spot spot(Shaft shaft, FossilSpots spots) {
		return shaft == null || shaft.id() == null ? null : spots.get(shaft.id().id());
	}

	// to the nearest block of the box, 0 inside
	public static double distance(Spot spot, double x, double y, double z) {
		double dx = Math.max(0, Math.max(spot.minX() - x, x - (spot.maxX() + 1)));
		double dy = Math.max(0, Math.max(spot.minY() - y, y - (spot.maxY() + 1)));
		double dz = Math.max(0, Math.max(spot.minZ() - z, z - (spot.maxZ() + 1)));
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	public static String label(double distance) {
		return "Fossil " + Math.round(distance) + "m";
	}

	// distance = eye to the label
	public static float textScale(double distance) {
		return (float) Math.max(MIN_SCALE, SCALE_PER_METER * distance);
	}

	public static boolean filled(double distance) {
		return distance > FILL_FROM;
	}
}
