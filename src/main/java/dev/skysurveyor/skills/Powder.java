package dev.skysurveyor.skills;

// saved inside powder.jsonl, the names can't change
public record Powder(long mithril, long gemstone, long glacite) {
	public static final Powder NONE = new Powder(0, 0, 0);

	Powder plus(Powder other) {
		return new Powder(mithril + other.mithril, gemstone + other.gemstone, glacite + other.glacite);
	}

	Powder minus(Powder other) {
		return new Powder(mithril - other.mithril, gemstone - other.gemstone, glacite - other.glacite);
	}

	boolean isGain(long most) {
		return Math.min(mithril, Math.min(gemstone, glacite)) >= 0 && Math.max(mithril, Math.max(gemstone, glacite)) <= most;
	}
}
