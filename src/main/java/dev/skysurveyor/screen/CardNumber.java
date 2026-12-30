package dev.skysurveyor.screen;

import java.util.List;

// ids are saved in the card layout, renaming one drops it from players' cards
record CardNumber(String id, String label, int group) {
	static final List<CardNumber> ALL = List.of(
			new CardNumber("length", "Length", 1), new CardNumber("shafts", "Shafts", 1), new CardNumber("mined", "Shafts mined", 1),
			new CardNumber("rate", "Shafts / h", 1), new CardNumber("spawn", "Avg spawn", 1), new CardNumber("fastest", "Fastest spawn", 1),
			new CardNumber("inside", "Time inside", 1),
			new CardNumber("corpses", "Corpses", 2), new CardNumber("lapis", "Lapis looted", 2), new CardNumber("powder", "Powder", 2),
			new CardNumber("pristine", "Pristine procs", 2), new CardNumber("eff", "Efficiency", 2), new CardNumber("coleweight", "Coleweight", 2),
			new CardNumber("coins", "Coins", 3), new CardNumber("coinRate", "Coins / h", 3), new CardNumber("perShaft", "Coins / shaft", 3));

	static final int COINS = 3;

	static List<String> ids() {
		return ALL.stream().map(CardNumber::id).toList();
	}

	static CardNumber of(String id) {
		for (CardNumber number : ALL) {
			if (number.id().equals(id)) return number;
		}
		return null;
	}

	static List<CardNumber> picked(List<String> ids, List<String> defaults) {
		return LayoutEdit.shown(ids, ids(), defaults).stream().map(CardNumber::of).toList();
	}
}
