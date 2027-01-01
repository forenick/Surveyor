package dev.skysurveyor.card;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.screen.JournalText;
import dev.skysurveyor.util.Format;

// a row per mined shaft and one for all that weren't. corpses is one cell per type
public record CardShafts(List<String> types, String minedTitle, List<Row> rows) {
	static final int MINED_ROWS = 5;
	private static final String NONE = "§7-";

	public record Row(String name, String inside, List<String> corpses, String mined, String coins) {
	}

	static CardShafts of(List<JournalEntry> entries, Function<JournalEntry, Double> coins, int metalTier) {
		List<String> types = List.copyOf(CorpseCounts.of(entries).keySet());
		List<JournalEntry> mined = entries.stream().filter(entry -> !NotMined.of(entry)).toList();
		List<JournalEntry> skipped = entries.stream().filter(NotMined::of).toList();
		Set<JournalEntry> shown = shown(mined, coins);
		List<Row> rows = new ArrayList<>();
		for (JournalEntry entry : mined) {
			if (!shown.contains(entry)) continue;
			rows.add(new Row(JournalText.shaftCell(entry), "§f" + Format.duration(entry.durationMillis()), corpses(types, List.of(entry)),
					amount(entry, metalTier), JournalText.coinText(coins.apply(entry))));
		}
		List<JournalEntry> more = mined.stream().filter(entry -> !shown.contains(entry)).toList();
		if (!more.isEmpty()) rows.add(together("§7+ " + more.size() + " more", types, more, coins, fine(more)));
		if (!skipped.isEmpty()) rows.add(together("§7" + skipped.size() + " not mined", types, skipped, coins, NONE));
		boolean metal = mined.stream().anyMatch(entry -> entry.metal() != null);
		return new CardShafts(types, metal ? "Mined" : "Fine", List.copyOf(rows));
	}

	// the best ones when they don't all fit
	private static Set<JournalEntry> shown(List<JournalEntry> mined, Function<JournalEntry, Double> coins) {
		if (mined.size() <= MINED_ROWS) return new HashSet<>(mined);
		Comparator<JournalEntry> best = Comparator.comparing(coins, Comparator.nullsFirst(Comparator.naturalOrder()));
		return new HashSet<>(mined.stream().sorted(best.reversed()).limit(MINED_ROWS - 1).toList());
	}

	private static Row together(String name, List<String> types, List<JournalEntry> entries, Function<JournalEntry, Double> coins, String mined) {
		long inside = entries.stream().mapToLong(JournalEntry::durationMillis).sum();
		List<Double> known = entries.stream().map(coins).filter(Objects::nonNull).toList();
		Double sum = known.isEmpty() ? null : known.stream().mapToDouble(Double::doubleValue).sum();
		return new Row(name, "§7" + Format.duration(inside), corpses(types, entries), mined, JournalText.coinText(sum));
	}

	private static List<String> corpses(List<String> types, List<JournalEntry> entries) {
		Map<String, CorpseCount> counts = CorpseCounts.of(entries);
		return types.stream().map(type -> {
			CorpseCount count = counts.get(type);
			return count == null ? NONE : (count.looted() > 0 ? "§f" : "§7") + count.looted() + "/" + count.total();
		}).toList();
	}

	private static String amount(JournalEntry entry, int metalTier) {
		if (entry.gems() != null) return fine(List.of(entry));
		return entry.metal() == null ? NONE : "§f" + entry.metal().amount(metalTier);
	}

	static String fine(List<JournalEntry> entries) {
		long fine = Math.round(entries.stream().filter(entry -> entry.gems() != null).mapToDouble(entry -> entry.gems().fineEquivalent()).sum());
		return fine == 0 ? NONE : "§f" + Format.number(fine);
	}

	static String typeTitle(String type) {
		// tungsten's own grey is the grey of every other title
		return (type.equals(CorpseType.TUNGSTEN.label()) ? "§f" : CorpseType.color(type)) + type;
	}
}
