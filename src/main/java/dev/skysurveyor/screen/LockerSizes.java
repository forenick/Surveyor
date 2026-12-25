package dev.skysurveyor.screen;

import dev.skysurveyor.locker.Place;

// in pixels of the screen's own scale. player = width of the part with the player, tag = scale of the nametag,
// fewColumns and fewTile = for a place with only a few things
record LockerSizes(int player, int slots, int slotPicture, boolean names, boolean plateNames, int columns, int fewColumns, int tile, int plateTile, int fewTile, int titleTile,
		int tag, int panel, int panelPad, int gem) {
	private static final LockerSizes WIDE = new LockerSizes(330, 141, 28, true, true, 3, 2, 62, 62, 98, 40, 2, 108, 10, 18);
	private static final LockerSizes NARROW = new LockerSizes(218, 34, 30, false, true, 4, 3, 57, 42, 74, 36, 1, 98, 7, 13);
	private static final LockerSizes SMALL = new LockerSizes(138, 28, 24, false, false, 4, 3, 46, 44, 60, 36, 1, 100, 5, 10);
	private static final int FEW = 7;
	private static final int FLAT_COLUMNS = 2;
	static final int NAME = 13;
	static final int LINE = 2;
	static final int GAP = 2;

	static LockerSizes of(Metrics look) {
		return look.wide() ? WIDE : look.folds() ? SMALL : NARROW;
	}

	// a place of null is a search, which has a bit of everything
	int columns(Place place) {
		if (place == Place.PLATE || place == Place.TITLE) return FLAT_COLUMNS;
		return isFew(place) ? fewColumns : columns;
	}

	int picture(Place place) {
		if (place == Place.TITLE) return titleTile;
		if (place == Place.PLATE) return plateTile;
		return isFew(place) ? fewTile : tile;
	}

	private static boolean isFew(Place place) {
		return place != null && place.items().size() < FEW;
	}

	// a title is its own name, and a narrow tile has it in a tooltip
	boolean named(Place place) {
		return place != Place.TITLE && (names || place == Place.PLATE && plateNames);
	}

	boolean isSmall() {
		return this == SMALL;
	}

	int height(Place place) {
		return picture(place) + (named(place) ? NAME : LINE);
	}
}
