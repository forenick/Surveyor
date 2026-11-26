package dev.skysurveyor.screen;

public final class RangeFit {
	public enum Fit {
		FULL, NO_WORD, NO_DOTS
	}

	// display choice
	static final int MIN_GAP = 6;

	private RangeFit() {
	}

	// name = widest, so cycling doesnt jump
	public static Fit fit(int room, int word, int name, int dots, int arrows) {
		if (word + name + MIN_GAP + dots + arrows <= room) return Fit.FULL;
		if (name + MIN_GAP + dots + arrows <= room) return Fit.NO_WORD;
		return Fit.NO_DOTS;
	}
}
