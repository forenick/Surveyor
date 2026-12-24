package dev.skysurveyor.cosmetics.art;

// a material: its colour from shade to full light, in few steps so it stays pixel art, and how much it shines
record Ramp(double[][] steps, double shine, double sharpness) {
	static final int STEPS = 10;

	static Ramp of(int... colours) {
		return shiny(0, 22, colours);
	}

	static Ramp shiny(double shine, double sharpness, int... colours) {
		double[][] steps = new double[STEPS][];
		for (int i = 0; i < STEPS; i++) steps[i] = Shades.gradient(i / (STEPS - 1.0), colours);
		return new Ramp(steps, shine, sharpness);
	}

	static Ramp gem(int colour) {
		double[] full = Shades.rgb(colour);
		double[][] stops = {Shades.mix(full, 0, 0.8), Shades.mix(full, 0, 0.45), full, Shades.mix(full, 0xFFFFFF, 0.5), Shades.rgb(0xFFFFFF)};
		double[][] steps = new double[STEPS][];
		for (int i = 0; i < STEPS; i++) {
			double place = i / (STEPS - 1.0) * (stops.length - 1);
			int left = Math.min(stops.length - 2, (int) place);
			steps[i] = Shades.mix(stops[left], stops[left + 1], place - left);
		}
		return new Ramp(steps, 0.25, 30);
	}

	double[] step(double light) {
		return steps[Math.max(0, Math.min(STEPS - 1, (int) Math.floor(light * (STEPS - 1) + 0.5)))];
	}
}
