package dev.skysurveyor.screen;

// the one big thing of a page. the strip has no room for all of it, so it can say it in other words
record Answer(String title, String side, String big, String line, String lineSide, String stripLine, String stripUnder, boolean better) {
	Answer(String title, String side, String big, String line, String lineSide) {
		this(title, side, big, line, lineSide, line, "§7" + ScreenParts.strip(title) + (side.isEmpty() ? "" : ", " + ScreenParts.strip(side)), false);
	}

	Answer strip(String line, String under) {
		return new Answer(title, side, big, this.line, lineSide, line, under, better);
	}

	// its line starts with an arrow up
	Answer better(boolean better) {
		return new Answer(title, side, big, line, lineSide, stripLine, stripUnder, better);
	}
}
