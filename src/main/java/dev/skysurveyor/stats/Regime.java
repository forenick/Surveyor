package dev.skysurveyor.stats;

// patch changes: did the number move at the patch, or is the old data still good? ask the data, no cut off date
// two models, exact marginal likelihoods: same (one value before + after) vs moved (each side its own, both from the prior)
// the answer is the post patch posterior averaged over both, weighted by how well each explained the data
// no new data yet = the data cant tell, so the weight stays at the prior. same starts at 1 - pMoved
public final class Regime {
	// pSame = posterior chance the patch changed nothing. now = the number after the patch
	public record Split(double pSame, Dist now) {
	}

	private Regime() {
	}

	// a chance: hits of trials, before and after the patch
	public static Split chance(Beta prior, double hitsOld, double trialsOld, double hitsNew, double trialsNew, double pMoved) {
		double same = prior.logEvidence(hitsOld + hitsNew, trialsOld + trialsNew);
		double moved = prior.logEvidence(hitsOld, trialsOld) + prior.logEvidence(hitsNew, trialsNew);
		double pSame = weight(same, moved, pMoved);
		Beta pooled = prior.observe(hitsOld + hitsNew, trialsOld + trialsNew);
		Beta fresh = prior.observe(hitsNew, trialsNew);
		return new Split(pSame, new Mixture(pSame, pooled, fresh));
	}

	// bayes: chance of same = (1 - pMoved) e^same / ((1 - pMoved) e^same + pMoved e^moved), done in logs so big counts dont underflow
	static double weight(double logSame, double logMoved, double pMoved) {
		if (!(pMoved > 0 && pMoved < 1)) throw new IllegalArgumentException("pMoved not in (0, 1): " + pMoved);
		double a = Math.log1p(-pMoved) + logSame;
		double b = Math.log(pMoved) + logMoved;
		double top = Math.max(a, b);
		return Math.exp(a - top) / (Math.exp(a - top) + Math.exp(b - top));
	}
}
