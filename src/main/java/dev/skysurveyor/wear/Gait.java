package dev.skysurveyor.wear;

// how a kind of pet gets about. every number here is what looks right, not the real animal's
enum Gait {
	TROT(1.5, 4.5, 4.6, 34, true),
	AMBLE(1.2, 5.5, 2.4, 26, true),
	WADDLE(1.1, 5, 3.2, 30, false),
	MARCH(1.3, 4.5, 2.8, 38, true),
	STRIDE(1.6, 5, 2.8, 34, false),
	TRIPOD(1.2, 5, 2.4, 16, false),
	HOP(1.2, 5, 2.4, 0, false),
	ROCK(1.4, 5, 2.2, 0, false),
	HOVER(1.4, 6, 0, 0, false),
	PERCH(0.9, 6, 3.4, 26, false);

	// blocks per second
	final double strolls;
	final double runs;
	// steps per second at most, faster than that the legs are a blur
	final double cadence;
	// degrees a leg goes forward and back
	final double swing;
	final boolean sits;

	Gait(double strolls, double runs, double cadence, double swing, boolean sits) {
		this.strolls = strolls;
		this.runs = runs;
		this.cadence = cadence;
		this.swing = swing;
		this.sits = sits;
	}

	boolean flies() {
		return this == HOVER || this == PERCH;
	}

	boolean hops() {
		return this == HOP || this == ROCK;
	}
}
