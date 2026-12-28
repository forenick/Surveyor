package dev.skysurveyor.wear;

import java.util.Random;

// what goes along with one player: the pet, and how long they stand still
final class Company {
	private static final double STILL_SECONDS = 10;

	private final Owner owner = new Owner();
	private final Floor floor;
	private final Random random;
	private double seen = Double.NaN;
	private double grown;
	private Pet pet;

	Company(Floor floor, Random random) {
		this.floor = floor;
		this.random = random;
	}

	// seconds stand still in a paused game, and the Locker's preview is a moment ahead of the world
	void move(double seconds, double px, double py, double pz, float look, boolean onGround, Shape shape) {
		if (shape == null) pet = null;
		else if (pet == null || pet.shape != shape) pet = new Pet(shape, floor, random);
		double passed = seconds - seen;
		if (!(passed > -1 && passed < 1)) {
			owner.start(px, py, pz, look);
			if (pet != null) pet.gone();
			grown = 0;
			seen = seconds;
		} else if (passed > 0) {
			owner.move(passed, px, py, pz, look, onGround);
			if (pet != null) pet.move(passed, owner);
			grown = Math.clamp(grown + passed * (owner.still >= STILL_SECONDS ? 1.2 : -4), 0, 1);
			seen = seconds;
		}
	}

	// null when there's none, or it isn't there yet
	Pet pet() {
		return pet != null && pet.isHere() ? pet : null;
	}

	// what's under him comes up slowly after he stood still, and is gone fast
	float grown() {
		return (float) (grown * grown * (3 - 2 * grown));
	}
}
