package dev.skysurveyor.cosmetics.art;

// a material: its colour from shade to full light, in few steps so it stays pixel art, and how much it shines
record Ramp(double[][] steps, double shine, double sharpness) {
	static final int STEPS = 7;

	static Ramp of(int... colours) {
		return shiny(0, 22, colours);
	}

	static Ramp shiny(double shine, double sharpness, int... colours) {
		double[][] steps = new double[STEPS][];
		for (int i = 0; i < STEPS; i++) steps[i] = Shades.gradient(i / (STEPS - 1.0), colours);
		return new Ramp(steps, shine, sharpness);
	}

	double[] step(double light) {
		return steps[Math.max(0, Math.min(STEPS - 1, (int) Math.floor(light * (STEPS - 1) + 0.5)))];
	}
}
