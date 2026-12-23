package dev.skysurveyor.leap;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.leap.LeapPath.Body;
import dev.skysurveyor.leap.LeapPath.Jump;
import dev.skysurveyor.leap.LeapPath.Launch;
import dev.skysurveyor.leap.LeapPath.Path;
import dev.skysurveyor.leap.LeapPath.Point;
import dev.skysurveyor.leap.LeapPath.Push;
import dev.skysurveyor.leap.LeapPath.Start;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeapPathTest {
	private static final Body VANILLA = Body.of(0.08, 1);
	private static final float STONE = 0.6F;
	private static final float ICE = 0.98F;
	private static final Push FORWARD = Push.of(0, 0.98F, 0, true, 0.13F, STONE);
	private static final LeapPath.World OPEN = room(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);

	private static LeapPath.World room(double floor, double ceiling, double wallX) {
		return new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround) {
				double toY = Math.max(floor, Math.min(ceiling, y + dy));
				double toX = Math.min(wallX, x + dx);
				return new double[] {toX == x + dx ? dx : toX - x, toY == y + dy ? dy : toY - y, dz};
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return false;
			}
		};
	}

	private static Start from(double vx, double vy, double vz, boolean onGround, float friction) {
		return new Start(new Point(0, 0, 0), vx, vy, vz, onGround, friction);
	}

	@Test
	void vanillaDragAfterModifier() {
		assertEquals(0.91F, VANILLA.airDrag());
		assertEquals(0.98F, VANILLA.verticalDrag());
		assertEquals(1.0F, Body.of(0.08, 0).airDrag());
		assertEquals(0.82F, Body.of(0.08, 2).airDrag(), 1e-6);
	}

	@Test
	void jumpRisesLikeVanilla() {
		Path path = LeapPath.simulate(from(0, 0.42F, 0, true, STONE), VANILLA, Push.NONE, OPEN, 6);
		double[] heights = path.points().stream().skip(1).mapToDouble(Point::y).toArray();
		assertArrayEquals(new double[] {0.41999998688698, 0.75319998052120, 1.00133597911214, 1.16610926093821, 1.24918707874468,
				1.25220334025373}, heights, 1e-12);
		assertFalse(path.landed());
	}

	@Test
	void jumpLandsAfterTwelveTicks() {
		Path path = LeapPath.simulate(from(0, 0.42F, 0, true, STONE), VANILLA, Push.NONE, room(0, 100, 100), LeapPath.MAX_TICKS);
		assertTrue(path.landed());
		assertEquals(13, path.points().size());
		assertEquals(0, path.end().y());
	}

	@Test
	void groundFrictionOnlyOnTheFirstTick() {
		Path stone = LeapPath.simulate(from(1, 0.42F, 0, true, STONE), VANILLA, Push.NONE, OPEN, 3);
		double first = (double) (STONE * 0.91F);
		assertEquals(1, stone.points().get(1).x());
		assertEquals(1 + first, stone.points().get(2).x(), 1e-12);
		assertEquals(1 + first + first * 0.91F, stone.points().get(3).x(), 1e-12);
		Path ice = LeapPath.simulate(from(1, 0.42F, 0, true, ICE), VANILLA, Push.NONE, OPEN, 2);
		assertEquals(1 + (double) (ICE * 0.91F), ice.points().get(2).x(), 1e-12);
		Path air = LeapPath.simulate(from(1, 0.42F, 0, false, STONE), VANILLA, Push.NONE, OPEN, 2);
		assertEquals(1 + (double) 0.91F, air.points().get(2).x(), 1e-12);
	}

	@Test
	void gravityThenVerticalDrag() {
		Path path = LeapPath.simulate(from(0, 0, 0, false, STONE), VANILLA, Push.NONE, OPEN, 3);
		double first = -0.08 * 0.98F;
		double second = (first - 0.08) * 0.98F;
		assertEquals(List.of(0.0, 0.0, first, first + second), path.points().stream().map(Point::y).toList());
	}

	@Test
	void standingStillLandsAtOnce() {
		Path path = LeapPath.simulate(from(0, -0.0784, 0, true, STONE), VANILLA, Push.NONE, room(0, 100, 100), LeapPath.MAX_TICKS);
		assertTrue(path.landed());
		assertEquals(new Point(0, 0, 0), path.end());
	}

	@Test
	void wallStopsThatAxisAndTheFallGoesOn() {
		Path path = LeapPath.simulate(from(1, 0.5, 0.2, false, STONE), VANILLA, Push.NONE, room(0, 100, 2.5), LeapPath.MAX_TICKS);
		assertTrue(path.landed());
		assertEquals(2.5, path.end().x());
		assertEquals(0, path.end().y());
		assertTrue(path.end().z() > 0.2 * 3);
		List<Point> points = path.points();
		assertEquals(2.5, points.get(3).x());
		assertEquals(points.get(3).x(), points.get(4).x());
	}

	@Test
	void ceilingStopsTheRise() {
		Path path = LeapPath.simulate(from(0, 1, 0, false, STONE), VANILLA, Push.NONE, room(-50, 1.5, 100), 3);
		assertEquals(1, path.points().get(1).y());
		assertEquals(1.5, path.points().get(2).y());
		assertEquals(1.5 - 0.08 * 0.98F, path.points().get(3).y(), 1e-12);
	}

	@Test
	void slowDriftStops() {
		Path path = LeapPath.simulate(from(0.002, 0, 0.002, false, STONE), VANILLA, Push.NONE, OPEN, 1);
		assertEquals(0, path.end().x());
		assertEquals(0, path.end().z());
		Path fast = LeapPath.simulate(from(0.003, 0, 0, false, STONE), VANILLA, Push.NONE, OPEN, 1);
		assertEquals(0.003, fast.end().x());
		Path up = LeapPath.simulate(from(0, 0.0029, 0, false, STONE), VANILLA, Push.NONE, OPEN, 1);
		assertEquals(0, up.end().y());
	}

	@Test
	void noLandingWithoutGround() {
		assertFalse(LeapPath.simulate(from(0, 1, 0, false, STONE), VANILLA, Push.NONE, OPEN, LeapPath.MAX_TICKS).landed());
		assertEquals(LeapPath.MAX_TICKS + 1, LeapPath.simulate(from(0, 1, 0, false, STONE), VANILLA, Push.NONE, OPEN, LeapPath.MAX_TICKS).points().size());
	}

	@Test
	void stopsWhereTheWorldIsNotLoaded() {
		LeapPath.World edge = new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround) {
				return x > 3 ? null : new double[] {dx, dy, dz};
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return false;
			}
		};
		Path path = LeapPath.simulate(from(2, 0.5, 0, false, STONE), VANILLA, Push.NONE, edge, LeapPath.MAX_TICKS);
		assertFalse(path.landed());
		assertEquals(3, path.points().size());
	}

	@Test
	void waterEndsThePath() {
		LeapPath.World pond = new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround) {
				return new double[] {dx, dy, dz};
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return y < -1;
			}
		};
		Path path = LeapPath.simulate(from(0, 0, 0, false, STONE), VANILLA, Push.NONE, pond, LeapPath.MAX_TICKS);
		assertTrue(path.landed());
		assertTrue(path.end().y() < -1 && path.end().y() > -2);
	}

	@Test
	void heldKeysTurnWithTheLook() {
		double step = (double) 0.98F * 0.02F;
		assertArrayEquals(new double[] {0, step}, LeapPath.input(0, 0.98F, 0, 0.02F), 1e-12);
		assertArrayEquals(new double[] {-step, 0}, LeapPath.input(0, 0.98F, 90, 0.02F), 1e-12);
		assertArrayEquals(new double[] {step, 0}, LeapPath.input(0.98F, 0, 0, 0.02F), 1e-12);
		assertArrayEquals(new double[] {0, 0}, LeapPath.input(0, 0, 45, 0.02F), 0);
		double[] both = LeapPath.input(2, 2, 0, 0.02F);
		assertEquals(0.02F, Math.hypot(both[0], both[1]), 1e-12);
	}

	@Test
	void pushSpeedsFollowVanilla() {
		Push walking = Push.of(0, 1, 0, false, 0.1F, STONE);
		assertEquals(0.02F, walking.airZ(), 1e-12);
		assertEquals(0.1F * (0.21600002F / (STONE * STONE * STONE)), walking.groundZ(), 1e-9);
		assertEquals(0.025999999F, Push.of(0, 1, 0, true, 0.1F, STONE).airZ(), 1e-12);
		assertEquals(0.1F, Push.of(0, 1, 0, false, 0.1F, 0.5F).groundZ(), 1e-12);
	}

	@Test
	void heldForwardCarriesFurther() {
		Path still = LeapPath.simulate(from(0, 0.6, 1, true, STONE), VANILLA, Push.NONE, room(0, 100, 100), LeapPath.MAX_TICKS);
		Path held = LeapPath.simulate(from(0, 0.6, 1, true, STONE), VANILLA, FORWARD, room(0, 100, 100), LeapPath.MAX_TICKS);
		assertEquals(touch(still), touch(held));
		assertEquals(1 + (double) 0.98F * (0.13F * (0.21600002F / (STONE * STONE * STONE))), held.points().get(1).z(), 1e-12);
		assertTrue(held.touch().z() > still.touch().z() + 1);
	}

	@Test
	void ringStaysAtTheLandingWithKeysHeld() {
		Push fast = Push.of(0, 0.98F, 0, true, 0.65F, STONE);
		Path path = LeapPath.simulate(from(0, 0.78, 2.4, true, STONE), VANILLA, fast, room(0, 100, 100), LeapPath.MAX_TICKS);
		int touch = touch(path);
		double last = path.points().get(touch).z() - path.points().get(touch - 1).z();
		double next = path.points().get(touch + 1).z() - path.points().get(touch).z();
		assertEquals(path.touch(), path.points().get(touch));
		assertEquals(last * 0.91F, next, 1e-9);
		assertTrue(path.end().z() - path.touch().z() < 1.2);
	}

	@Test
	void walkingOnUntilTheLaunchMovesTheRing() {
		LeapPath.World floor = room(0, 100, 100);
		double walk = 0.3;
		Start walking = from(0, -0.0784, walk * (STONE * 0.91F), true, STONE);
		Path early = LeapPath.simulate(walking, new Launch(0, 0, 0.78, 2.4), VANILLA, FORWARD, floor, LeapPath.MAX_TICKS);
		Path real = LeapPath.simulate(walking, new Launch(4, 0, 0.78, 2.4), VANILLA, FORWARD, floor, LeapPath.MAX_TICKS);
		double before = real.points().get(4).z();
		assertTrue(before > 1);
		assertEquals(0, real.points().get(4).y());
		assertEquals(early.touch().z() + before, real.touch().z(), 1e-6);
	}

	@Test
	void standingStillTheWaitChangesNothing() {
		Start still = from(0, -0.0784, 0, true, STONE);
		Path now = LeapPath.simulate(still, new Launch(0, 0, 0.78, 2.4), VANILLA, Push.NONE, room(0, 100, 100), LeapPath.MAX_TICKS);
		Path later = LeapPath.simulate(still, new Launch(4, 0, 0.78, 2.4), VANILLA, Push.NONE, room(0, 100, 100), LeapPath.MAX_TICKS);
		assertEquals(now.end(), later.end());
	}

	@Test
	void touchingTheFloorBeforeTheLaunchIsNoLanding() {
		Start falling = new Start(new Point(0, 0.1, 0), 0, -0.5, 0.2, false, STONE);
		Path path = LeapPath.simulate(falling, new Launch(3, 0, 0.78, 2.4), VANILLA, Push.NONE, room(0, 100, 100), LeapPath.MAX_TICKS);
		assertEquals(0, path.points().get(1).y());
		assertTrue(path.touch().z() > 5);
	}

	@Test
	void heldJumpLeavesTheFloorBeforeTheLaunch() {
		Push jumping = Push.NONE.jumping(Jump.of(0.42F, 0, true));
		Path path = LeapPath.simulate(from(0, -0.0784, 0, true, STONE), new Launch(2, 0, 0.78, 2.4), VANILLA, jumping, room(0, 100, 100),
				LeapPath.MAX_TICKS);
		assertEquals(0.42F, path.points().get(1).y(), 1e-12);
		assertEquals(0.2, path.points().get(1).z(), 1e-12);
		assertEquals(2.4 * 0.91F, path.points().get(4).z() - path.points().get(3).z(), 1e-9);
	}

	@Test
	void heldJumpUnderALowCeilingJumpsOnce() {
		Push jumping = Push.NONE.jumping(Jump.of(0.42F, 0, false));
		Path path = LeapPath.simulate(from(0, -0.0784, 0, true, STONE), new Launch(8, 0, 0.78, 2.4), VANILLA, jumping, room(0, 0.2, 100),
				LeapPath.MAX_TICKS);
		assertEquals(0.2, path.points().get(1).y());
		assertEquals(0, path.points().get(5).y());
		assertEquals(0, path.points().get(8).y());
	}

	private static int touch(Path path) {
		List<Point> points = path.points();
		for (int i = 1; i < points.size(); i++) {
			if (points.get(i).y() == 0) return i;
		}
		return -1;
	}

	@Test
	void slidesAfterLanding() {
		Path path = LeapPath.simulate(from(0, 0.6, 1, false, STONE), VANILLA, Push.NONE, room(0, 100, 100), LeapPath.MAX_TICKS);
		assertTrue(path.landed());
		int touch = touch(path);
		assertTrue(path.points().size() - 1 > touch);
		double atTouch = path.points().get(touch).z();
		assertTrue(path.end().z() > atTouch + 0.05);
		List<Point> points = path.points();
		assertEquals(points.get(points.size() - 2).z(), path.end().z(), 0.02);
	}

	@Test
	void iceSlidesFurther() {
		List<List<Point>> steps = new ArrayList<>();
		LeapPath.World stone = room(0, 100, 100);
		LeapPath.World ice = new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround) {
				return stone.move(x, y, z, dx, dy, dz, onGround);
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return false;
			}

			@Override
			public float friction(Point at, Point before, float fallback) {
				steps.add(List.of(before, at));
				return ICE;
			}
		};
		Path onStone = LeapPath.simulate(from(0, 0.6, 1, false, STONE), VANILLA, Push.NONE, stone, LeapPath.MAX_TICKS);
		Path onIce = LeapPath.simulate(from(0, 0.6, 1, false, STONE), VANILLA, Push.NONE, ice, LeapPath.MAX_TICKS);
		assertTrue(onIce.end().z() > onStone.end().z() + 1);
		List<Point> slide = onIce.points().subList(onIce.touchIndex() - 1, onIce.points().size());
		for (int i = 0; i < steps.size(); i++) assertEquals(slide.subList(i, i + 2), steps.get(i));
	}

	@Test
	void drawnStartGlidesAroundTheRealOne() {
		LeapPath.World room = room(0, 100, 2.1);
		Point first = new Point(1, 0, 0);
		Point second = new Point(1.3, 0, 0);
		Point third = new Point(1.6, 0, 0);
		assertEquals(second, LeapPath.glide(first, second, 0.5, true, room));
		assertEquals(1.15, LeapPath.glide(first, second, 0, true, room).x(), 1e-9);
		assertEquals(LeapPath.glide(first, second, 1, true, room).x(), LeapPath.glide(second, third, 0, true, room).x(), 1e-9);
		assertEquals(third, LeapPath.glide(third, third, 0.9, true, room));
		assertEquals(2.1, LeapPath.glide(third, new Point(2, 0, 0), 1, true, room).x(), 1e-9);
		assertEquals(0, LeapPath.glide(new Point(1, 1, 0), new Point(1, 0.1, 0), 1, false, room).y(), 1e-9);
	}

	@Test
	void aLeapFromTheGroundUnderALowCeilingSlidesOn() {
		LeapPath.World low = new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround) {
				if (dy > 0) return onGround ? new double[] {dx, 0, dz} : new double[] {0, dy, 0};
				return new double[] {dx, Math.max(-y, dy), dz};
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return false;
			}
		};
		Path path = LeapPath.simulate(from(2, 0.7, 0, true, STONE), VANILLA, Push.NONE, low, LeapPath.MAX_TICKS);
		assertEquals(2, path.touchIndex());
		assertEquals(0, path.end().y());
		assertTrue(path.end().x() > 3);
	}

	@Test
	void sneakStopsAtTheEdge() {
		LeapPath.World ledge = new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround) {
				return new double[] {dx, Math.max(0, y + dy) - y, dz};
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return false;
			}

			@Override
			public double[] backOff(double x, double y, double z, double dx, double dz) {
				return new double[] {dx, Math.min(dz, 2 - z)};
			}
		};
		Path path = LeapPath.simulate(from(0, 0.6, 1, false, STONE), VANILLA, Push.NONE, ledge, LeapPath.MAX_TICKS);
		assertTrue(path.end().z() <= 2 + 1e-9);
	}
}
