package dev.skysurveyor.wear;

// what a pet stands on
interface Floor {
	Floor FLAT = (x, y, z) -> 0;

	// top of the first thing below y. above y when y is inside something, NaN when it's a long way down
	double under(double x, double y, double z);
}
