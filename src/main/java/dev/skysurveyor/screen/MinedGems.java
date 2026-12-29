package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.util.Format;

record MinedGems(String gem, double fine, long insideMillis) {
	// only a display choice: a few gems broken on the way to a corpse aren't a mined shaft
	private static final double SHOWN_FROM = 10;
	private static final int IN_A_ROW = 2;

	// with every gem drawn as the same item, the colour says which one it is
	private String colour(ItemIcons icons) {
		return icons.ownLook(GemYield.fineName(gem)) ? "§f" : JournalText.minedColor(gem);
	}

	String amount(ItemIcons icons) {
		return colour(icons) + Format.number(Math.round(fine));
	}

	static List<MinedGems> of(List<JournalEntry> shafts) {
		Map<String, MinedGems> gems = new LinkedHashMap<>();
		for (JournalEntry shaft : shafts) {
			if (shaft.gems() == null || shaft.gems().fineEquivalent() < SHOWN_FROM) continue;
			String gem = shaft.gems().gem();
			gems.merge(gem, new MinedGems(gem, shaft.gems().fineEquivalent(), shaft.durationMillis()),
					(a, b) -> new MinedGems(gem, a.fine + b.fine, a.insideMillis + b.insideMillis));
		}
		List<MinedGems> most = new ArrayList<>(gems.values());
		most.sort(Comparator.comparingDouble(MinedGems::fine).reversed());
		return most;
	}

	// the widest row sets the column for the whole list, every gem written out pushes other columns away
	static List<MinedGems> inRow(List<MinedGems> mined) {
		return mined.subList(0, Math.min(mined.size(), IN_A_ROW));
	}

	static String more(List<MinedGems> mined) {
		return mined.size() > IN_A_ROW ? "§7+" + (mined.size() - IN_A_ROW) : "";
	}
}
