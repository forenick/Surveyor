package dev.skysurveyor.card;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.FiestaUse;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.CoinBreakdown.Source;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.review.Line;
import dev.skysurveyor.review.ReviewText;
import dev.skysurveyor.review.SessionReview;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.screen.JournalText;
import dev.skysurveyor.util.Format;

// what the card says. usual is null without enough sessions to know one, mined and corpses stand there then
public record ShareCard(long start, long timeMillis, FiestaUse fiesta, String place, String coins, String perHour, String gem, List<Row> numbers,
		List<ItemCount> loot, CardShafts shafts, Usual usual, List<Row> mined, List<Row> corpses, List<Row> from) {
	static final int SOURCES = 6;
	static final int FEWEST_SESSIONS = 5;
	private static final int BEST = 10;
	private static final Map<String, String> SHORT = Map.of("Quicker start in shafts", "Quicker start", "Slower start in shafts", "Slower start",
			"No shaft left early", "None left early", Part.GLOSSY.displayName(), "Glossy", Part.SCRAP.displayName(), "Scrap");

	public record Row(String name, String value) {
	}

	public record Usual(String difference, List<Row> kinds, List<Row> well, List<Row> wrong) {
	}

	// rates is Coins / h of every session that is long enough to compare
	public record Money(Worth worth, MoneyStats stats, Function<JournalEntry, Double> shaft, List<Double> rates, int metalTier) {
	}

	public static ShareCard of(SessionSummary session, Money money, SessionReview review) {
		List<JournalEntry> entries = session.entries();
		Worth worth = money.worth();
		return new ShareCard(session.start(), worth.moneyMillis(), FiestaUse.of(entries), place(worth.perHour(), money.rates()),
				JournalText.coinText(worth.coins()), worth.perHour() == null ? null : JournalText.rate(worth.perHour()).replace("§6", "§f"),
				gem(entries, money.shaft()), numbers(session, worth), loot(entries), CardShafts.of(entries, money.shaft(), money.metalTier()),
				usual(ReviewText.beside(worth.perHour(), review)), mined(entries, money.metalTier()), corpses(entries), from(money.stats()));
	}

	// only worth telling when it's one of the better ones
	static String place(Double rate, List<Double> rates) {
		if (rate == null || rates.size() < FEWEST_SESSIONS || !rates.contains(rate)) return null;
		int place = 1 + (int) rates.stream().filter(other -> other > rate).count();
		if (place > BEST || place > rates.size() / 2) return null;
		if (place == 1) return "Best of " + rates.size() + " sessions";
		return place + (place == 2 ? "nd" : place == 3 ? "rd" : "th") + " best of " + rates.size();
	}

	// of the shaft that made the most, null when no gem was mined
	private static String gem(List<JournalEntry> entries, Function<JournalEntry, Double> coins) {
		return entries.stream().filter(entry -> entry.gems() != null && coins.apply(entry) != null).max(Comparator.comparing(coins))
				.map(entry -> entry.gems().gem()).orElse(null);
	}

	private static List<Row> numbers(SessionSummary session, Worth worth) {
		JournalText.Card card = JournalText.Card.of(session, worth);
		String efficiency = JournalText.cardValue("eff", card);
		return List.of(new Row("Avg spawn", JournalText.spawnCell(session.averageSearchMillis())), new Row("Shafts / h", JournalText.cardValue("rate", card)),
				new Row("Efficiency", efficiency == null ? "§7-" : efficiency), new Row("Fine", CardShafts.fine(session.entries())),
				new Row("Powder", JournalText.cardValue("powder", card)));
	}

	private static List<ItemCount> loot(List<JournalEntry> entries) {
		LootSummary loot = LootSummary.of(entries.stream().flatMap(entry -> entry.loots().stream()).toList(), TextPatterns.defaults());
		List<ItemCount> items = new ArrayList<>();
		if (loot.gems() != null) items.add(new ItemCount(loot.gems().parts().getFirst().item(), Math.max(1, Math.round(loot.gems().fine()))));
		items.addAll(loot.items());
		return List.copyOf(items);
	}

	private static Usual usual(SessionReview review) {
		if (!(review instanceof Reviewed reviewed)) return null;
		ReviewText text = ReviewText.of(reviewed);
		List<Row> kinds = text.parts().stream().sorted(Comparator.comparing(ReviewText.Part::kind))
				.map(part -> new Row(part.name(), ReviewText.amount(part))).toList();
		Map<Boolean, List<Row>> lines = ReviewText.every(reviewed).stream().filter(reason -> reason.line() != Line.NOT_MEASURED)
				.collect(Collectors.partitioningBy(reason -> reason.amount() > 0,
						Collectors.mapping(reason -> new Row(brief(reason.name()), ReviewText.coloured(reason.amount())), Collectors.toList())));
		return new Usual(ReviewText.coloured(text.difference()) + " / h", kinds, lines.get(true), lines.get(false));
	}

	private static String brief(String name) {
		return SHORT.getOrDefault(name, name);
	}

	private static List<Row> mined(List<JournalEntry> entries, int metalTier) {
		Map<String, Double> gems = new LinkedHashMap<>();
		Map<String, MetalYield> metals = new LinkedHashMap<>();
		for (JournalEntry entry : entries) {
			if (entry.gems() != null) gems.merge(entry.gems().gem(), entry.gems().fineEquivalent(), Double::sum);
			if (entry.metal() != null) metals.merge(entry.metal().metal(), entry.metal(), MetalYield::plus);
		}
		List<Row> rows = new ArrayList<>();
		gems.entrySet().stream().filter(gem -> Math.round(gem.getValue()) > 0).sorted(Map.Entry.<String, Double>comparingByValue().reversed())
				.forEach(gem -> rows.add(new Row(JournalText.minedColor(gem.getKey()) + gem.getKey(), "§f" + Format.number(Math.round(gem.getValue())) + " §7Fine")));
		metals.forEach((name, metal) -> rows.add(new Row(JournalText.minedColor(name) + name, "§f" + metal.amount(metalTier))));
		return List.copyOf(rows);
	}

	private static List<Row> corpses(List<JournalEntry> entries) {
		List<Row> rows = new ArrayList<>();
		for (Map.Entry<String, CorpseCount> type : CorpseCounts.of(entries).entrySet()) {
			rows.add(new Row(CardShafts.typeTitle(type.getKey()), "§f" + type.getValue().looted() + " §7of " + type.getValue().total()));
		}
		return List.copyOf(rows);
	}

	// adds up to the session's coins, so what doesn't fit is one row together
	static List<Row> from(MoneyStats stats) {
		List<Source> sources = CoinBreakdown.sources(stats, 0).stream().filter(source -> source.coins() != null && Math.round(source.coins()) != 0)
				.sorted(Comparator.comparingDouble((Source source) -> Math.abs(source.coins())).reversed()).toList();
		List<Source> shown = sources.size() <= SOURCES ? sources
				: sources.stream().filter(source -> !source.name().equals(Part.OTHER.displayName())).limit(SOURCES - 1).toList();
		List<Row> rows = new ArrayList<>();
		for (Source source : shown) rows.add(new Row(brief(source.name()), JournalText.coinText(source.coins())));
		double rest = sources.stream().filter(source -> !shown.contains(source)).mapToDouble(Source::coins).sum();
		if (shown.size() < sources.size()) rows.add(new Row("Other", JournalText.coinText(rest)));
		return List.copyOf(rows);
	}

	public List<String> typeTitles() {
		return shafts.types().stream().map(CardShafts::typeTitle).toList();
	}
}
