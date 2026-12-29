package dev.skysurveyor.wear;

import java.util.List;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PetTest {
	private static final double FRAME = 1 / 60.0;
	private static final double WALK = 4.3;
	private static final double FASTEST = 28;
	// one jump: up, over and down again
	private static final double[] JUMP = {0.42, 0.75, 1, 1.17, 1.25, 1.25, 1.17, 1.02, 0.79, 0.49, 0.1};

	private final Owner owner = new Owner();
	private Pet pet;
	private double seconds;
	private double x;
	private double z;
	private float look;
	private double up;

	private Pet pet(Wearable wearable, Floor floor) {
		pet = new Pet(Shapes.read(wearable), floor, new Random(7));
		x = 0;
		z = 0;
		look = 0;
		up = 0;
		owner.start(0, floor.under(0, 5, 0), 0, 0);
		run(floor, 1, 0);
		return pet;
	}

	private void run(Floor floor, double time, double speed) {
		run(floor, time, speed, () -> {
		});
	}

	private void run(Floor floor, double time, double speed, Runnable check) {
		for (double t = 0; t < time; t += FRAME) {
			seconds += FRAME;
			x -= Math.sin(Math.toRadians(look)) * speed * FRAME;
			z += Math.cos(Math.toRadians(look)) * speed * FRAME;
			owner.move(FRAME, x, floor.under(x, 5, z) + up, z, look, up == 0);
			pet.move(FRAME, owner);
			check.run();
		}
	}

	private static List<Wearable> walkers() {
		return Wearable.in(Slot.PET).stream().filter(w -> !Shapes.read(w).gait.flies()).toList();
	}

	@Test
	void staysOnTheFloorWhileYouJump() {
		for (Wearable wearable : walkers()) {
			pet(wearable, Floor.FLAT);
			for (int tick = 0; tick < 60; tick++) {
				up = tick % 12 < 11 ? JUMP[tick % 12] : 0;
				run(Floor.FLAT, FRAME * 2.5, WALK, () -> assertEquals(0, pet.body.y, wearable.id));
			}
		}
	}

	@Test
	void flyingPetHardlyMovesUpWhenYouJump() {
		pet(Wearable.LANTERN_BAT, Floor.FLAT);
		run(Floor.FLAT, 2, WALK);
		for (double height : JUMP) {
			up = height;
			run(Floor.FLAT, 0.05, WALK, () -> assertTrue(pet.body.y < 1.6, "at " + pet.body.y));
		}
	}

	@Test
	void walksWhereItsNosePoints() {
		pet(Wearable.SHAFT_CAT, Floor.FLAT);
		double[] was = {pet.body.x, pet.body.z};
		for (int turn = 0; turn < 12; turn++) {
			look += 75;
			run(Floor.FLAT, 0.7, WALK, () -> {
				double toX = pet.body.x - was[0];
				double toZ = pet.body.z - was[1];
				double aside = Math.abs(toX * Math.cos(Math.toRadians(pet.body.yaw)) + toZ * Math.sin(Math.toRadians(pet.body.yaw)));
				assertTrue(aside < 1e-6, "slid " + aside);
				was[0] = pet.body.x;
				was[1] = pet.body.z;
			});
		}
	}

	@Test
	void keepsUpAtEverySpeed() {
		for (Wearable wearable : Wearable.in(Slot.PET)) {
			for (double speed : new double[] {WALK, 12, FASTEST}) {
				pet(wearable, Floor.FLAT);
				run(Floor.FLAT, 1.5, speed);
				run(Floor.FLAT, 3, speed, () -> {
					assertTrue(pet.isHere(), wearable.id + " got lost at " + speed);
					assertTrue(owner.away(pet.body.x, pet.body.z) < 4, wearable.id + " is " + owner.away(pet.body.x, pet.body.z) + " behind at " + speed);
				});
			}
		}
	}

	@Test
	void jumpsOnABlockAndNeverGoesThroughIt() {
		Floor stairs = (px, y, pz) -> pz < 6 ? 0 : pz < 9 ? 1 : pz < 12 ? 1.5 : 2.5;
		pet(Wearable.SHAFT_CAT, stairs);
		run(stairs, 4, WALK, () -> assertTrue(pet.body.y >= stairs.under(pet.body.x, 5, pet.body.z) - 0.2, pet.body.y + " at " + pet.body.z));
		assertEquals(2.5, pet.body.y);
	}

	@Test
	void doesNotFollowYouOffACliff() {
		Floor cliff = (px, y, pz) -> pz < 6 ? 0 : Double.NaN;
		pet(Wearable.PENGUIN, cliff);
		for (double t = 0; t < 1.5; t += FRAME) {
			z += 8 * FRAME;
			owner.move(FRAME, 0, 0, z, 0, z < 6);
			pet.move(FRAME, owner);
			assertTrue(!pet.isHere() || pet.body.y == 0, "it fell to " + pet.body.y);
		}
	}

	@Test
	void birdDoesNotLandInAPit() {
		boolean[] dug = {false};
		Floor pit = (px, y, pz) -> dug[0] && Math.hypot(px, pz) > 0.4 ? Double.NaN : 0;
		pet(Wearable.CANARY, pit);
		dug[0] = true;
		run(pit, 8, 0, () -> assertTrue(Double.isFinite(pet.body.y) && pet.body.y >= 0, "at " + pet.body.y));
		assertTrue(pet.isHere());
	}

	@Test
	void birdLandsWhenYouStandStill() {
		pet(Wearable.CANARY, Floor.FLAT);
		run(Floor.FLAT, 5, 0);
		assertEquals(0, pet.body.y);
		run(Floor.FLAT, 2, WALK);
		assertTrue(pet.body.y > 0.7);
	}

	@Test
	void comesBackAfterATeleportOnceYouStand() {
		pet(Wearable.THEO, Floor.FLAT);
		z += 60;
		up = 3;
		run(Floor.FLAT, 1, 0);
		assertFalse(pet.isHere(), "nothing appears next to someone in the air");
		up = 0;
		run(Floor.FLAT, 1, 0);
		assertTrue(pet.isHere());
		assertTrue(owner.away(pet.body.x, pet.body.z) < 1.5);
		assertEquals(1, pet.size(), 0.1);
	}

	@Test
	void getsOutOfTheWay() {
		for (Wearable wearable : Wearable.in(Slot.PET)) {
			pet(wearable, Floor.FLAT);
			for (int turn = 0; turn < 20; turn++) {
				look += 97;
				run(Floor.FLAT, 4, 0);
				assertFalse(PetMind.inTheWay(owner, pet.body.x, pet.body.z), wearable.id + " after turn " + turn);
			}
		}
	}

	@Test
	void hasALifeWhenYouStandStill() {
		pet(Wearable.SHAFT_CAT, Floor.FLAT);
		double[] far = {0};
		double startX = pet.body.x;
		double startZ = pet.body.z;
		run(Floor.FLAT, 120, 0, () -> far[0] = Math.max(far[0], Math.hypot(pet.body.x - startX, pet.body.z - startZ)));
		assertTrue(far[0] > 0.4, "it never went anywhere");
		assertTrue(owner.away(pet.body.x, pet.body.z) < 3);
	}

	@Test
	void standsAndSitsOnTheFloor() {
		for (Wearable wearable : walkers()) {
			pet(wearable, Floor.FLAT);
			double[] still = {0};
			run(Floor.FLAT, 90, 0, () -> {
				still[0] = pet.body.speed > 0 || Math.abs(pet.body.turning) > 1 || !pet.body.onFloor ? 0 : still[0] + FRAME;
				if (still[0] < 0.7) return;
				Vector3f[] bounds = pet.shape.bounds(pet.pose(seconds));
				assertTrue(Math.abs(bounds[0].y) < 2, wearable.id + " is at " + bounds[0].y);
			});
		}
	}

	@Test
	void feetDoNotSlideInAWalk() {
		pet(Wearable.LIL_LAPIS_CORPSE, Floor.FLAT);
		run(Floor.FLAT, 2, 1.2);
		int leg = pet.shape.parts.stream().map(Shape.Part::name).toList().indexOf("legl");
		double[] was = foot(leg);
		double[] slid = {0, 0};
		run(Floor.FLAT, 2, 1.2, () -> {
			double[] is = foot(leg);
			if (is[1] < 0.03 && was[1] < 0.03) {
				slid[0] += Math.hypot(is[0] - was[0], is[2] - was[2]);
				slid[1] += pet.body.speed * FRAME;
			}
			System.arraycopy(is, 0, was, 0, 3);
		});
		assertTrue(slid[1] > 0.3, "the foot was never on the floor");
		assertTrue(slid[0] < slid[1] * 0.5, "the foot went " + slid[0] + " while the pet went " + slid[1]);
	}

	private double[] foot(int leg) {
		Matrix4f place = new Matrix4f().translate((float) pet.body.x, (float) pet.body.y, (float) pet.body.z)
				.rotateY((float) Math.toRadians(-pet.body.yaw)).scale(pet.shape.scale / 16).mul(pet.pose(seconds)[leg]);
		Vector3f at = place.transformPosition(new Vector3f(0, -5, 0));
		return new double[] {at.x, at.y, at.z};
	}
}
