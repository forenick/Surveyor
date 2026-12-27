package dev.skysurveyor.wear;

import java.util.Random;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class CompanyTest {
	private static final double FRAME = 1 / 60.0;
	private final Company company = new Company(Floor.FLAT, new Random(1));
	private final Shape cat = Shapes.read(Wearable.SHAFT_CAT);
	private double now = 100;
	private double z;

	private void run(double seconds, double speed) {
		for (double t = 0; t < seconds; t += FRAME) {
			now += FRAME;
			z += speed * FRAME;
			company.move(now, 0, 0, z, 0, true, cat);
		}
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
		company.move(now + 0.05, 0, 0, z, 0, true, cat);
		run(FRAME, 0);
		assertEquals(1, company.grown());
		assertNotNull(company.pet());
	}

	@Test
	void groundWaitsAgainAfterYouWereOutOfSight() {
		run(12, 0);
		now += 5;
		run(1, 0);
		assertEquals(0, company.grown());
	}

	@Test
	void takenOffPetIsGone() {
		run(1, 0);
		assertNotNull(company.pet());
		company.move(now + FRAME, 0, 0, z, 0, true, null);
		assertNull(company.pet());
	}
}
