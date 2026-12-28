package dev.skysurveyor.wear;

import java.util.Random;

// the pet in the Locker: it lives next to you there and doesn't walk out of the picture
final class PetPreview {
	private static final double BESIDE = 0.85;

	private final Owner owner = new Owner();
	private Pet pet;
	private double seen;

	Pet at(double seconds, Shape shape) {
		if (shape == null) {
			pet = null;
			return null;
		}
		if (pet == null || pet.shape != shape) {
			pet = new Pet(shape, Floor.FLAT, new Random());
			pet.stay(BESIDE, 0);
			owner.start(0, 0, 0, 0);
			seen = seconds;
		}
		double passed = Math.clamp(seconds - seen, 0.0, 0.2);
		seen = seconds;
		if (passed > 0) {
			owner.move(passed, 0, 0, 0, 0, true);
			pet.move(passed, owner);
		}
		return pet;
	}
}
