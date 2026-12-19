package dev.skysurveyor.stats;

import java.util.random.RandomGenerator;

// gamma-poisson: a rate lambda (events per unit of exposure), prior gamma(shape, rate)
// + k events over exposure t = gamma(shape + k, rate + t). exposure = corpses, blocks, minutes, whatever the rate is "per"
// waits are the same model seen the other way round: n waits that sum to t, each gamma(k) with the rate as the unknown
// (k = 1 is the plain exponential wait of a poisson process) = gamma(shape + n k, rate + t)
public record Gamma(double shape, double rate) implements Dist {
	public Gamma {
		if (!(shape > 0) || !(rate > 0)) throw new IllegalArgumentException("Gamma needs shape, rate > 0: " + shape + ", " + rate);
	}

	// a guess for the rate, worth `strength` events
	public static Gamma prior(double mean, double strength) {
		if (!(mean > 0)) throw new IllegalArgumentException("prior mean not above 0: " + mean);
		return new Gamma(strength, strength / mean);
	}

	// events seen over this much exposure
	public Gamma observe(double events, double exposure) {
		if (events < 0 || exposure < 0) throw new IllegalArgumentException("negative events or exposure");
		return new Gamma(shape + events, rate + exposure);
	}

	// n waits of gamma(k) that add up to total
	public Gamma observeWaits(double k, int n, double total) {
		return new Gamma(shape + n * k, rate + total);
	}

	// posterior mean of the rate
	@Override
	public double mean() {
		return shape / rate;
	}

	// mean of 1/lambda = rate / (shape - 1). the average wait, which is what a coins per second loop wants. needs shape > 1
	public double meanWait() {
		return shape > 1 ? rate / (shape - 1) : Double.POSITIVE_INFINITY;
	}

	public double variance() {
		return shape / (rate * rate);
	}

	@Override
	public double cdf(double x) {
		return Special.regGammaP(shape, rate * x);
	}

	@Override
	public double quantile(double p) {
		if (p <= 0) return 0;
		if (p >= 1) return Double.POSITIVE_INFINITY;
		double hi = Special.bracket(this::cdf, mean(), p);
		return Special.invert(this::cdf, 0, hi, p);
	}

	@Override
	public double sample(RandomGenerator rng) {
		return draw(shape, rng) / rate;
	}

	// ln of the chance of `events` over `exposure` with lambda integrated out (the lambda^k e^(-lambda t) part, no k! term)
	// = shape ln rate + ln gamma(shape + k) - ln gamma(shape) - (shape + k) ln(rate + t)
	public double logEvidence(double events, double exposure) {
		return shape * Math.log(rate) + Special.logGamma(shape + events) - Special.logGamma(shape) - (shape + events) * Math.log(rate + exposure);
	}

	// density of the next wait t, gamma(k) waits with this posterior on the rate (a beta prime):
	// f(t) = rate^shape t^(k-1) / (beta(k, shape) (rate + t)^(shape + k))
	public double logPredictiveWait(double k, double t) {
		return shape * Math.log(rate) + (k - 1) * Math.log(t) - Special.logBeta(k, shape) - (shape + k) * Math.log(rate + t);
	}

	// marsaglia-tsang, shape < 1 boosted by u^(1/shape). unit scale
	static double draw(double shape, RandomGenerator rng) {
		if (shape < 1) return draw(shape + 1, rng) * Math.pow(1 - rng.nextDouble(), 1 / shape);
		double d = shape - 1.0 / 3;
		double c = 1 / Math.sqrt(9 * d);
		while (true) {
			double x = rng.nextGaussian();
			double v = 1 + c * x;
			if (v <= 0) continue;
			v = v * v * v;
			double u = 1 - rng.nextDouble();
			if (Math.log(u) < 0.5 * x * x + d - d * v + d * Math.log(v)) return d * v;
		}
	}

	// mle of the shape k of n waits, for the known-k waits above. solves ln k - digamma(k) = ln(mean) - mean(ln t) by newton
	public static double shapeOf(double[] waits) {
		double sum = 0;
		double logs = 0;
		for (double w : waits) {
			if (!(w > 0)) throw new IllegalArgumentException("waits have to be above 0");
			sum += w;
			logs += Math.log(w);
		}
		double s = Math.log(sum / waits.length) - logs / waits.length;
		if (!(s > 0)) throw new IllegalArgumentException("no spread in the waits");
		// minka's start, then newton on f(k) = ln k - digamma(k) - s, f' = 1/k - trigamma(k)
		double k = (3 - s + Math.sqrt((s - 3) * (s - 3) + 24 * s)) / (12 * s);
		for (int i = 0; i < 50; i++) {
			double next = k - (Math.log(k) - Special.digamma(k) - s) / (1 / k - Special.trigamma(k));
			if (Math.abs(next - k) < 1e-13 * k) return next;
			k = next;
		}
		return k;
	}
}
