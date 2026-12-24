package dev.skysurveyor.screen;

import java.util.List;

// the one big thing of a page. the strip has no room for all of it, so it can say it in other words
record Answer(String title, String side, String big, String line, String lineSide, String stripLine, String stripUnder, boolean better,
		List<String> bigTip, List<String> lineTip, List<String> lineShift, Icon icon) {
	// an item, by its SkyBlock id when it has one
	record Icon(String id, String name) {
	}

	Answer(String title, String side, String big, String line, String lineSide) {
		this(title, side, big, line, lineSide, line, "§7" + ScreenParts.strip(title) + (side.isEmpty() ? "" : ", " + ScreenParts.strip(side)), false, List.of(), List.of(), List.of(), null);
	}

	Answer strip(String line, String under) {
		return new Answer(title, side, big, this.line, lineSide, line, under, better, bigTip, lineTip, lineShift, icon);
	}

	// its line starts with an arrow up
	Answer better(boolean better) {
		return new Answer(title, side, big, line, lineSide, stripLine, stripUnder, better, bigTip, lineTip, lineShift, icon);
	}

	Answer tips(List<String> big, List<String> line) {
		return new Answer(title, side, this.big, this.line, lineSide, stripLine, stripUnder, better, big, line, lineShift, icon);
	}

	// what the line's tooltip says instead while Shift is held
	Answer shift(List<String> lines) {
		return new Answer(title, side, big, line, lineSide, stripLine, stripUnder, better, bigTip, lineTip, lines, icon);
	}

	// stands in front of the title, its side goes under it
	Answer icon(String id, String name) {
		return new Answer(title, side, big, line, lineSide, stripLine, stripUnder, better, bigTip, lineTip, lineShift, new Icon(id, name));
	}
}
