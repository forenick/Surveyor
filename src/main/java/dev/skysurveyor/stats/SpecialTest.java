package dev.skysurveyor.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// expected values from scipy 1.x (scipy.stats.beta.cdf, gamma.cdf, norm.ppf, t.cdf, special.gammaln / digamma / polygamma)
class SpecialTest {
	@Test
	void betaCdf() {
		assertEquals(0.5798250000000003, Special.regBeta(0.3, 2, 5), 1e-13);
		assertEquals(0.07620388598073902, Special.regBeta(0.5, 30, 20), 1e-13);
		assertEquals(0.9999999114681687, Special.regBeta(0.99, 0.2, 3), 1e-13);
		assertEquals(0, Special.regBeta(0, 2, 5));
		assertEquals(1, Special.regBeta(1, 2, 5));
	}

	@Test
	void gammaCdf() {
		assertEquals(0.6937810815867212, Special.regGammaP(2.5, 3), 1e-13);
		assertEquals(0.726842194708074, Special.regGammaP(75, 80), 1e-13);
		assertEquals(0.8138118046743924, Special.regGammaP(0.3, 0.5), 1e-13);
		assertEquals(0.8414421105999932, Special.regGammaP(400, 420), 1e-12);
		assertEquals(1, Special.regGammaP(3, 2) + Special.regGammaQ(3, 2), 1e-14);
	}

	@Test
	void logGamma() {
		assertEquals(2.252712651734206, Special.logGamma(0.1), 1e-13);
		assertEquals(6.579251212010101, Special.logGamma(7), 1e-13);
		assertEquals(602.5139548705853, Special.logGamma(150.5), 1e-10);
	}

	@Test
	void normal() {
		assertEquals(-1.9599639845400545, Special.normalQuantile(0.025), 1e-13);
		assertEquals(-5.9978070150076865, Special.normalQuantile(1e-9), 1e-12);
		assertEquals(1.2815515655446004, Special.normalQuantile(0.9), 1e-13);
		assertEquals(0, Special.normalQuantile(0.5), 1e-15);
		for (double x : new double[] {-3, -0.4, 0.7, 2.2}) assertEquals(x, Special.normalQuantile(Special.normalCdf(x)), 1e-12);
	}

	@Test
	void studentCdf() {
		assertEquals(0.04385332350403278, Special.studentCdf(-2.5, 3), 1e-13);
		assertEquals(0.7783724479066361, Special.studentCdf(0.8, 9.5), 1e-13);
		assertEquals(0.9976849301079219, Special.studentCdf(3, 40), 1e-13);
		assertEquals(0.5, Special.studentCdf(0, 5), 1e-15);
	}

	@Test
	void digammaAndTrigamma() {
		assertEquals(-3.502524222200133, Special.digamma(0.3), 1e-13);
		assertEquals(3.198742512851974, Special.digamma(25), 1e-13);
		assertEquals(0.23699183867807333, Special.trigamma(4.7), 1e-12);
	}

	// big counts: the fractions need ~sqrt(shape) steps, a fixed cap used to hand back 0.16 off at shape 1e6 (scipy references)
	@Test
	void bigShapesStayRight() {
		assertEquals(0.5001329807608725, Special.regGammaP(1e6, 1e6), 1e-8);
		assertEquals(5.446644691873852e-24, Special.regGammaP(1e6, 9.9e5), 1e-20);
		assertEquals(0.8413487504471796, Special.regGammaP(1e4, 1.01e4), 1e-10);
		assertEquals(0.501261574460249, Special.regBeta(0.2, 5000, 20000), 1e-10);
		assertEquals(0.43839931890650563, Special.regBeta(0.1996, 5000, 20000), 1e-10);
		// 2 x 1e5 of shape cancels in the log of the beta function, about 1e-9 is what double precision leaves
		assertEquals(0.5, Special.regBeta(0.5, 1e5, 1e5), 1e-8);
	}

	@Test
	void tinyShapesStayRight() {
		assertEquals(0.9800547199039313, Special.regGammaP(1e-3, 1e-9), 1e-12);
		assertEquals(0.9536670748171567, Special.regBeta(1e-4, 0.01, 50), 1e-12);
		assertEquals(2.857646296945929e-12, Special.regBeta(0.999, 3e4, 2), 1e-18);
	}
}
