package dev.skysurveyor.leap;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.leap.LeapWatch.Leap;
import dev.skysurveyor.leap.LeapWatch.Use;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeapWatchTest {
	private static final String SWORD = "LEAPING_SWORD";

	private static Use use(String sword, double yaw, double pitch, long at) {
		return new Use(sword, yaw, pitch, true, false, at, 0);
	}

	@Test
	void motionAfterAUseIsTheLeap() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, -20, 1000));
		Leap leap = watch.onMotion(0, 0.9, 1.3, 1120);
		assertEquals(120, leap.delay());
		assertEquals(1.3, leap.forward(), 1e-12);
		assertEquals(0, leap.side(), 1e-12);
		assertTrue(leap.clean());
		assertEquals(new LeapBook.Sample(-20, 1.3, 0.9), leap.sample());
	}

	@Test
	void forwardFollowsTheYaw() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 90, 0, 0));
		Leap west = watch.onMotion(-1.5, 0.4, 0, 50);
		assertEquals(1.5, west.forward(), 1e-12);
		assertEquals(0, west.side(), 1e-12);
		watch.onUse(use(SWORD, -765, 0, 100));
		Leap wound = watch.onMotion(1.5 * Math.sin(Math.toRadians(45)), 0.4, 1.5 * Math.cos(Math.toRadians(45)), 150);
		assertEquals(1.5, wound.forward(), 1e-12);
		assertTrue(wound.clean());
	}

	@Test
	void motionWithoutAUseIsNoLeap() {
		LeapWatch watch = new LeapWatch();
		assertNull(watch.onMotion(0, 0.4, 0.4, 0));
		watch.onUse(use(SWORD, 0, 0, 0));
		assertNull(watch.onMotion(0, 0.4, 0.4, LeapWatch.WINDOW_MILLIS + 1));
		watch.onUse(use(SWORD, 0, 0, 5000));
		assertEquals(LeapWatch.WINDOW_MILLIS, watch.onMotion(0, 0.4, 0.4, 5000 + LeapWatch.WINDOW_MILLIS).delay());
	}

	@Test
	void oneUseExplainsOneMotion() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		watch.onUse(use(SWORD, 0, 0, 100));
		assertTrue(watch.onMotion(0, 0.4, 1, 150).clean());
		assertNull(watch.onMotion(0, 0.4, 1, 200));
	}

	@Test
	void clicksWhileTurningTeachNothing() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		watch.onUse(use(SWORD, 10, 0, 200));
		assertFalse(watch.onMotion(0, 0.4, 1, 250).clean());
		watch.onUse(use(SWORD, 0, 0, 2000));
		watch.onUse(use(SWORD, 0, 5, 2200));
		assertFalse(watch.onMotion(0, 0.4, 1, 2250).clean());
		watch.onUse(use(SWORD, 179, 0, 4000));
		watch.onUse(use(SWORD, -180, 0, 4200));
		assertTrue(watch.onMotion(0, 0.4, -1, 4250).clean());
	}

	@Test
	void twoSwordsAtOnceTeachNothing() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		watch.onUse(use("SILK_EDGE_SWORD", 0, 0, 200));
		Leap leap = watch.onMotion(0, 0.4, 1, 250);
		assertFalse(leap.clean());
		assertEquals("SILK_EDGE_SWORD", leap.use().sword());
	}

	@Test
	void sneakingBetweenClicksTeachesNothing() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		watch.onUse(new Use(SWORD, 0, 0, true, true, 200, 0));
		assertFalse(watch.onMotion(0, 1.15, 1.8, 250).clean());
	}

	@Test
	void aPushFromTheSideOrFrontTeachesNothing() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		assertFalse(watch.onMotion(0.4, 0.4, 1, 50).clean());
		watch.onUse(use(SWORD, 0, 0, 100));
		assertFalse(watch.onMotion(0, 0.4, -0.4, 150).clean());
		watch.onUse(use(SWORD, 0, -89, 200));
		assertFalse(watch.onMotion(0, 2, 0.03, 250).clean());
	}

	@Test
	void clearForgetsUses() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		watch.clear();
		assertNull(watch.onMotion(0, 0.4, 1, 50));
	}

	@Test
	void launchTurnsBackIntoTheWorld() {
		assertArrayEquals(new double[] {0, 0.9, 1.3}, LeapWatch.velocity(new LeapBook.Launch(1.3, 0.9), 0), 1e-12);
		assertArrayEquals(new double[] {-1.3, 0.9, 0}, LeapWatch.velocity(new LeapBook.Launch(1.3, 0.9), 90), 1e-12);
		assertArrayEquals(new double[] {1.3, 0.9, 0}, LeapWatch.velocity(new LeapBook.Launch(1.3, 0.9), -90), 1e-12);
	}

	@Test
	void aCooldownLineDropsTheUse() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		assertFalse(watch.onCooldown(80));
		assertNull(watch.onMotion(0, 0.4, 0.4, 200));
		assertNull(watch.confirmed(5000));
	}

	@Test
	void aCooldownLineAfterTheMotionTakesTheLeapBack() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		assertTrue(watch.onMotion(0, 0.4, 0.4, 40).clean());
		assertNull(watch.confirmed(40 + LeapWatch.CONFIRM_MILLIS - 1));
		assertTrue(watch.onCooldown(120));
		assertNull(watch.confirmed(5000));
	}

	@Test
	void aSpamClickOnCooldownKeepsTheLeap() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, -20, 0));
		watch.onUse(use(SWORD, 0, -20, 60));
		Leap leap = watch.onMotion(0, 0.9, 1.3, 100);
		assertFalse(watch.onCooldown(130));
		assertEquals(leap, watch.confirmed(100 + LeapWatch.CONFIRM_MILLIS));
		assertNull(watch.confirmed(100 + LeapWatch.CONFIRM_MILLIS));
	}

	@Test
	void twoFailedClicksTakeTheLeapBack() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		watch.onUse(use(SWORD, 0, 0, 60));
		watch.onMotion(0, 0.4, 0.4, 100);
		assertFalse(watch.onCooldown(120));
		assertTrue(watch.onCooldown(180));
	}

	@Test
	void aLateCooldownLineIsForALaterClick() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, -20, 0));
		Leap leap = watch.onMotion(0, 0.9, 1.3, 100);
		watch.onUse(use(SWORD, 0, -20, 400));
		assertFalse(watch.onCooldown(450));
		assertNull(watch.onMotion(0, 0.4, 0.4, 460));
		assertEquals(leap, watch.confirmed(100 + LeapWatch.CONFIRM_MILLIS));
	}

	@Test
	void anOddMotionIsNeverConfirmed() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		assertFalse(watch.onMotion(0.4, 0.4, 0, 50).clean());
		assertNull(watch.confirmed(5000));
		assertFalse(watch.onCooldown(60));
	}

	@Test
	void aWorldChangeForgetsTheOpenLeap() {
		LeapWatch watch = new LeapWatch();
		watch.onUse(use(SWORD, 0, 0, 0));
		watch.onMotion(0, 0.9, 1.3, 100);
		watch.clear();
		assertNull(watch.confirmed(5000));
	}
}
