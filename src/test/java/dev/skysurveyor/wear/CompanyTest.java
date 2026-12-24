package dev.skysurveyor.wear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanyTest {
	private static final double FRAME = 1 / 60.0;
	private final Company company = new Company();
	private double now = 100;
	private double z;

	private void run(double seconds, double speed) {
		for (double t = 0; t < seconds; t += FRAME) {
			now += FRAME;
			z += speed * FRAME;
			company.move(now, 0, 64, z, 0, false);
		}
	}

	@Test
	void petStaysAtTheRightAndABitBehind() {
		run(1, 0);
		assertTrue(company.x() < -0.5, "right of someone who looks at +z is -x");
		assertTrue(company.z() < 0);
		assertEquals(0, company.walk());
	}

	@Test
	void petWalksAlongAndStopsWithYou() {
		run(3, 4.3);
		assertEquals(1, company.walk());
		assertTrue(z - company.z() < 2, "it keeps up");
		run(3, 0);
		assertEquals(0, company.walk());
	}

	@Test
	void petComesAlongWithATeleport() {
		run(1, 0);
		z += 500;
		run(FRAME, 0);
		assertTrue(Math.abs(z - company.z()) < 1);
	}

	@Test
	void groundComesUpAfterStandingStill() {
		run(1, 4);
		run(9, 0);
		assertEquals(0, company.grown());
		run(3, 0);
		assertEquals(1, company.grown());
		run(0.5, 4);
		assertEquals(0, company.grown());
	}

	@Test
	void previewJustAheadDoesNotStartItAgain() {
		run(12, 0);
		company.move(now + 0.05, 0, 64, z, 0, false);
		run(FRAME, 0);
		assertEquals(1, company.grown());
	}

	@Test
	void groundWaitsAgainAfterYouWereOutOfSight() {
		run(12, 0);
		now += 5;
		run(1, 0);
		assertEquals(0, company.grown());
	}
}
