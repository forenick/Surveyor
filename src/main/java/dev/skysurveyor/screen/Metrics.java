package dev.skysurveyor.screen;

// goes by the window, not by the GUI scale: scale 2 in a small window needs the narrow page too
public record Metrics(int margin, int gap, int navPad, int groupTop, int button, int row, int heading, int pad, int cellPad, int card, int strip, int line, boolean folds) {
	private static final Metrics WIDE = new Metrics(8, 8, 8, 9, 20, 18, 21, 8, 8, 226, 0, 12, false);
	private static final Metrics NARROW = new Metrics(8, 6, 6, 7, 18, 18, 19, 6, 6, 0, 32, 11, false);
	private static final Metrics SMALL = new Metrics(6, 4, 4, 6, 16, 17, 16, 5, 5, 0, 30, 10, true);
	private static final int WIDE_FROM = 860;
	private static final int WIDE_HEIGHT = 420;
	private static final int NARROW_FROM = 560;
	private static final int NARROW_HEIGHT = 300;

	public static Metrics of(int width, int height) {
		if (width >= WIDE_FROM && height >= WIDE_HEIGHT) return WIDE;
		return width >= NARROW_FROM && height >= NARROW_HEIGHT ? NARROW : SMALL;
	}

	// for a table with more columns than room
	Metrics cellPad(int pad) {
		return new Metrics(margin, gap, navPad, groupTop, button, row, heading, this.pad, pad, card, strip, line, folds);
	}

	// the answer has a panel of its own on the right, else it's a strip on top of the list
	public boolean wide() {
		return card > 0;
	}
}
