package dev.skysurveyor.screen;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.EfficiencyStats;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.util.Format;

public final class JournalText {
	public record Card(SessionSummary session, Worth worth, EfficiencyStats.Group efficiency) {
		public static Card of(SessionSummary session, Worth worth) {
			return new Card(session, worth, EfficiencyStats.of(session.entries()).all());
		}
	}

	private static final ZoneId ZONE = ZoneId.systemDefault();

	private JournalText() {
	}

	public static String clock(long millis) {
		return DayText.clock(millis, ZONE);
	}

	public static String day(long millis) {
		return DayText.day(millis, ZONE, System.currentTimeMillis());
	}

	public static String cardValue(String id, Card card) {
		SessionSummary session = card.session();
		String shared = sessionNumber(id, session, card.worth());
		if (shared != null) return shared;
		return switch (id) {
			case "fastest" -> spawn(session.fastestSearchMillis());
			case "inside" -> "§f" + Format.duration(session.insideMillis());
			case "corpses" -> corpses(CorpseCounts.of(session.entries()));
			case "pristine" -> "§d" + Format.number(session.pristineProcs());
			case "eff" -> card.efficiency() == null ? null : "§f" + Format.percent(card.efficiency().median());
			case "coinRate" -> coinText(card.worth().perHour());
			case "perShaft" -> coinText(card.worth().perShaft());
			default -> null;
		};
	}

	public static String sessionNumber(String key, SessionSummary session, Worth worth) {
		return switch (key) {
			case "length" -> "§f" + Format.duration(session.lengthMillis());
			case "shafts" -> "§f" + session.shafts();
			case "mined" -> "§f" + session.minedShafts();
			case "rate" -> shaftRate(session.shaftsPerHour());
			case "spawn" -> spawn(session.averageSearchMillis());
			case "powder" -> "§b" + Format.number(session.powder());
			case "lapis" -> "§9" + session.looted(CorpseType.LAPIS.label());
			case "coins" -> coinText(worth.coins());
			default -> null;
		};
	}

	public static long slowestSpawn(List<JournalEntry> entries) {
		return entries.stream().filter(e -> e.searchMillis() != null).mapToLong(JournalEntry::searchMillis).max().orElse(1);
	}

	public static String coinText(Double coins) {
		return coinText(coins, null);
	}

	public static String coinText(Double coins, String color) {
		if (coins == null) return "§8-";
		if (Math.round(coins) == 0) return "§80";
		return color == null ? CoinBreakdown.coins(coins) : color + Coins.signed(coins);
	}

	public static String shaftRate(Double rate) {
		return rate == null ? "§8-" : "§f" + Format.decimal(rate);
	}

	public static String spawn(Long millis) {
		return millis == null ? "§8-" : "§a" + Format.duration(millis);
	}

	public static String spawnCell(Long millis) {
		return millis == null ? "§8-" : "§f" + Format.duration(millis);
	}

	public static String shaftCell(JournalEntry entry) {
		return entry.shaftId() == null ? "§7?" : ShaftNames.defaults().coloredName(entry.shaftId());
	}

	public static String corpses(JournalEntry entry) {
		return corpses(CorpseCounts.of(entry));
	}

	public static String corpses(Map<String, JournalStats.CorpseCount> counts) {
		return corpses(CorpseCounts.parts(counts));
	}

	public static String shortCorpses(JournalEntry entry) {
		return corpses(CorpseCounts.shortParts(CorpseCounts.of(entry)));
	}

	private static String corpses(List<CorpseCounts.Part> found) {
		List<String> parts = new ArrayList<>();
		for (CorpseCounts.Part part : found) parts.add("§" + part.color() + part.text());
		return parts.isEmpty() ? "§8-" : String.join(" ", parts);
	}

	public static String mined(JournalEntry entry, int metalTier) {
		if (NotMined.of(entry)) return "§8-";
		if (entry.gems() != null) return minedColor(entry.gems().gem()) + Format.decimal(entry.gems().fineEquivalent());
		if (entry.metal() != null) return minedColor(entry.metal().metal()) + entry.metal().amount(metalTier);
		return "§8-";
	}

	public static String minedColor(String name) {
		return "§" + ShaftNames.defaults().minedColor(name);
	}

	public static String cold(JournalEntry entry) {
		return entry.coldAtExit() == null ? "§8-" : "§b" + entry.coldAtExit();
	}

	public static String coldOrFroze(JournalEntry entry) {
		return entry.exitReason() == Shaft.ExitReason.DEATH ? exit(entry) : cold(entry);
	}

	public static String exit(JournalEntry entry) {
		Shaft.ExitReason exit = entry.exitReason();
		if (exit == null) return "§8?";
		return switch (exit) {
			case BYE -> "§7Left";
			case WARP -> "§7Warped";
			case DEATH -> "§bFroze";
			default -> "§8?";
		};
	}

	public static boolean fasterSpawn(long millis, Long average) {
		return average == null || millis < average;
	}

	public static String rate(Double coins) {
		if (coins == null) return "§8-";
		if (Math.round(coins) == 0) return "§80";
		return (Math.round(coins) < 0 ? "§c" : "§6") + Coins.format(coins);
	}

	public static String efficiency(JournalEntry entry) {
		return efficiency(entry, null);
	}

	public static String efficiency(JournalEntry entry, Double usual) {
		Double efficiency = Efficiency.shown(entry.mining());
		if (efficiency == null) return "§8-";
		return (EfficiencyStats.slow(efficiency, usual) ? "§c" : "§f") + Format.percent(efficiency);
	}
}
