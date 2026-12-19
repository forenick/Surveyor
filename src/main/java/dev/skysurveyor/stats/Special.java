package dev.skysurveyor.stats;

import java.util.function.DoubleUnaryOperator;

// the special functions the posteriors stand on. no deps, double precision (~1e-13 where the tests check)
// incomplete beta: integral of t^(a-1) (1-t)^(b-1) from 0 to x, over the beta function. that is the beta cdf
// incomplete gamma: integral of t^(a-1) e^-t from 0 to x, over gamma(a). that is the gamma cdf
public final class Special {
	private static final double EPS = 1e-15;
	private static final double TINY = 1e-300;
	// the fractions need ~sqrt(shape) steps near the middle, so the cap grows with it. past it we throw, a wrong number is worse
	private static int limit(double shape) {
		return (int) (1000 + 40 * Math.sqrt(shape));
	}
	// lanczos, g = 7, n = 9
	private static final double[] LANCZOS = {0.99999999999980993, 676.5203681218851, -1259.1392167224028, 771.32342877765313,
			-176.61502916214059, 12.507343278686905, -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7};

	private Special() {
	}

	// ln gamma(x), x > 0
	public static double logGamma(double x) {
		if (x < 0.5) return Math.log(Math.PI / Math.abs(Math.sin(Math.PI * x))) - logGamma(1 - x);
		double z = x - 1;
		double sum = LANCZOS[0];
		for (int i = 1; i < LANCZOS.length; i++) sum += LANCZOS[i] / (z + i);
		double t = z + 7.5;
		return 0.5 * Math.log(2 * Math.PI) + (z + 0.5) * Math.log(t) - t + Math.log(sum);
	}

	public static double logBeta(double a, double b) {
		return logGamma(a) + logGamma(b) - logGamma(a + b);
	}

	// beta cdf. continued fraction (modified lentz), flipped once x is past the mean so it converges fast
	public static double regBeta(double x, double a, double b) {
		if (x <= 0) return 0;
		if (x >= 1) return 1;
		double front = Math.exp(a * Math.log(x) + b * Math.log1p(-x) - logBeta(a, b));
		if (x < (a + 1) / (a + b + 2)) return front * betaFraction(x, a, b) / a;
		return 1 - front * betaFraction(1 - x, b, a) / b;
	}

	private static double betaFraction(double x, double a, double b) {
		double c = 1;
		double d = 1 - (a + b) * x / (a + 1);
		if (Math.abs(d) < TINY) d = TINY;
		d = 1 / d;
		double h = d;
		for (int m = 1; m <= limit(a + b); m++) {
			int m2 = 2 * m;
			double even = m * (b - m) * x / ((a + m2 - 1) * (a + m2));
			d = 1 + even * d;
			if (Math.abs(d) < TINY) d = TINY;
			c = 1 + even / c;
			if (Math.abs(c) < TINY) c = TINY;
			d = 1 / d;
			h *= d * c;
			double odd = -(a + m) * (a + b + m) * x / ((a + m2) * (a + m2 + 1));
			d = 1 + odd * d;
			if (Math.abs(d) < TINY) d = TINY;
			c = 1 + odd / c;
			if (Math.abs(c) < TINY) c = TINY;
			d = 1 / d;
			double delta = d * c;
			h *= delta;
			if (Math.abs(delta - 1) < EPS) return h;
		}
		throw new ArithmeticException("beta fraction didnt converge for " + a + ", " + b + " at " + x);
	}

	// gamma cdf p(a, x): series below a+1, continued fraction for q = 1-p above
	public static double regGammaP(double a, double x) {
		if (x <= 0) return 0;
		if (x < a + 1) return gammaSeries(a, x);
		return 1 - gammaFraction(a, x);
	}

	public static double regGammaQ(double a, double x) {
		if (x <= 0) return 1;
		if (x < a + 1) return 1 - gammaSeries(a, x);
		return gammaFraction(a, x);
	}

	private static double gammaSeries(double a, double x) {
		double term = 1 / a;
		double sum = term;
		for (int n = 1; n <= limit(a); n++) {
			term *= x / (a + n);
			sum += term;
			if (Math.abs(term) < Math.abs(sum) * EPS) return sum * Math.exp(-x + a * Math.log(x) - logGamma(a));
		}
		throw new ArithmeticException("gamma series didnt converge for " + a + " at " + x);
	}

	private static double gammaFraction(double a, double x) {
		double b = x + 1 - a;
		double c = 1 / TINY;
		double d = 1 / b;
		double h = d;
		for (int i = 1; i <= limit(a); i++) {
			double an = -i * (i - a);
			b += 2;
			d = an * d + b;
			if (Math.abs(d) < TINY) d = TINY;
			c = b + an / c;
			if (Math.abs(c) < TINY) c = TINY;
			d = 1 / d;
			double delta = d * c;
			h *= delta;
			if (Math.abs(delta - 1) < EPS) return h * Math.exp(-x + a * Math.log(x) - logGamma(a));
		}
		throw new ArithmeticException("gamma fraction didnt converge for " + a + " at " + x);
	}

	// standard normal cdf. erfc(z) = q(1/2, z^2) for z >= 0
	public static double normalCdf(double x) {
		double tail = 0.5 * regGammaQ(0.5, x * x / 2);
		return x >= 0 ? 1 - tail : tail;
	}

	// inverse normal cdf: acklam's rational guess, then one halley step on the exact cdf
	public static double normalQuantile(double p) {
		if (p <= 0) return Double.NEGATIVE_INFINITY;
		if (p >= 1) return Double.POSITIVE_INFINITY;
		double[] a = {-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02, 1.383577518672690e+02, -3.066479806614716e+01,
				2.506628277459239e+00};
		double[] b = {-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02, 6.680131188771972e+01, -1.328068155288572e+01};
		double[] c = {-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00, -2.549732539343734e+00, 4.374664141464968e+00,
				2.938163982698783e+00};
		double[] d = {7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00, 3.754408661907416e+00};
		double low = 0.02425;
		double x;
		if (p < low) {
			double q = Math.sqrt(-2 * Math.log(p));
			x = (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
		} else if (p <= 1 - low) {
			double q = p - 0.5;
			double r = q * q;
			x = (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q
					/ (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1);
		} else {
			double q = Math.sqrt(-2 * Math.log(1 - p));
			x = -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
		}
		// halley: e = cdf(x) - p, u = e / pdf(x)
		double e = normalCdf(x) - p;
		double u = e * Math.sqrt(2 * Math.PI) * Math.exp(x * x / 2);
		return x - u / (1 + x * u / 2);
	}

	// student t cdf, nu degrees of freedom. t^2/(nu+t^2) route keeps it in the beta cdf's good range
	public static double studentCdf(double t, double nu) {
		double tail = 0.5 * regBeta(nu / (nu + t * t), nu / 2, 0.5);
		return t >= 0 ? 1 - tail : tail;
	}

	// x with cdf(x) = p, cdf increasing on [lo, hi]. plain bisection, stops at 1e-14 relative so tiny quantiles keep their digits
	public static double invert(DoubleUnaryOperator cdf, double lo, double hi, double p) {
		double a = lo;
		double b = hi;
		for (int i = 0; i < 400 && b - a > 1e-14 * Math.abs(b); i++) {
			double mid = 0.5 * (a + b);
			if (cdf.applyAsDouble(mid) < p) a = mid;
			else b = mid;
		}
		return 0.5 * (a + b);
	}

	// upper end for a cdf on [0, inf): double until it passes p
	public static double bracket(DoubleUnaryOperator cdf, double start, double p) {
		double hi = Math.max(start, 1e-9);
		for (int i = 0; i < 2000 && cdf.applyAsDouble(hi) < p; i++) hi *= 2;
		return hi;
	}

	// digamma = d/dx ln gamma(x). shift up till x >= 12 (series error ~1e-15 there), then the asymptotic series
	public static double digamma(double x) {
		double out = 0;
		while (x < 12) {
			out -= 1 / x;
			x++;
		}
		double f = 1 / (x * x);
		return out + Math.log(x) - 0.5 / x - f * (1.0 / 12 - f * (1.0 / 120 - f * (1.0 / 252 - f * (1.0 / 240 - f / 132))));
	}

	// trigamma = d/dx digamma(x), same trick
	public static double trigamma(double x) {
		double out = 0;
		while (x < 12) {
			out += 1 / (x * x);
			x++;
		}
		double f = 1 / (x * x);
		return out + 1 / x + f / 2 + f / x * (1.0 / 6 - f * (1.0 / 30 - f * (1.0 / 42 - f / 30)));
	}
}
