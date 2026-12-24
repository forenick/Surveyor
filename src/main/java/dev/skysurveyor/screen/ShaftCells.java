package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.util.Format;

final class ShaftCells {
	private static final Map<String, String> MAYHEM = Map.of("Mining Fortune", "Fortune", "Suspicious Scrap chance", "Scrap",
			"Cold Resistance", "Cold Res.", "Pickaxe Ability cooldown", "Cooldown", "Mining Speed", "Speed");
	static final String NONE = "§8-";

	private ShaftCells() {
	}

	static boolean ascending(String key, boolean flipped) {
		boolean first = key.equals("shaft") || key.equals("spawn") || key.equals("exit") || key.equals("mayhem");
		return first != flipped;
	}

	static int[] shaftOrder(List<JournalEntry> shafts, List<Double> coins, String key, boolean flipped, int metalTier) {
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < shafts.size(); i++) order.add(i);
		if (key != null) {
			boolean ascending = ascending(key, flipped);
			order.sort((a, b) -> {
				Comparable<?> ka = sortKey(key, a, shafts.get(a), coins.get(a), metalTier);
				Comparable<?> kb = sortKey(key, b, shafts.get(b), coins.get(b), metalTier);
				if (ka == null || kb == null) return ka == kb ? Integer.compare(a, b) : ka == null ? 1 : -1;
				int compared = compare(ka, kb);
				if (!ascending) compared = -compared;
				return compared != 0 ? compared : Integer.compare(a, b);
			});
		}
		return order.stream().mapToInt(Integer::intValue).toArray();
	}

	@SuppressWarnings("unchecked")
	private static int compare(Comparable<?> a, Comparable<?> b) {
		return ((Comparable<Object>) a).compareTo(b);
	}

	private static Comparable<?> sortKey(String key, int index, JournalEntry entry, Double coins, int metalTier) {
		return switch (key) {
			case "shaft" -> ShaftNames.defaults().shaftName(entry.shaftId());
			case "spawn" -> entry.searchMillis();
			case "inside" -> entry.durationMillis();
			case "corpses" -> {
				int looted = 0;
				int total = 0;
				for (CorpseCount count : CorpseCounts.of(entry).values()) {
					looted += count.looted();
					total += count.total();
				}
				yield looted * 1000L + total;
			}
			case "powder" -> JournalStats.powder(entry);
			case "mined" -> entry.gems() != null ? (Comparable<?>) entry.gems().fineEquivalent()
					: entry.metal() != null ? entry.metal().in(metalTier) : null;
			case "coins" -> coins;
			case "eff" -> Efficiency.shown(entry.mining());
			case "campfire" -> campfires(entry) == 0 ? null : campfires(entry);
			case "exit" -> JournalText.exit(entry).substring(2);
			case "mayhem" -> entry.mayhemBuffs().isEmpty() ? null : mayhem(entry).substring(2);
			case "cold" -> entry.coldAtExit();
			case "pristine" -> entry.pristineProcs() == 0 ? null : entry.pristineProcs();
			case "scrap" -> entry.scrapFound() == 0 ? null : entry.scrapFound();
			case "blocks" -> mined(entry) ? entry.mining().blocks() : null;
			case "boost" -> boostShare(entry);
			default -> index;
		};
	}

	static int campfires(JournalEntry entry) {
		return JournalStats.campfireCount(entry);
	}

	static String mayhem(JournalEntry entry) {
		if (entry.mayhemBuffs().isEmpty()) return NONE;
		return "§e" + String.join(", ", entry.mayhemBuffs().stream().map(buff -> MAYHEM.getOrDefault(buff, buff)).toList());
	}

	static String cold(JournalEntry entry) {
		return JournalText.cold(entry);
	}

	static String pristine(JournalEntry entry) {
		return entry.pristineProcs() == 0 ? NONE : "§d" + Format.number(entry.pristineProcs());
	}

	static String scrap(JournalEntry entry) {
		return entry.scrapFound() == 0 ? NONE : "§f" + entry.scrapFound();
	}

	private static boolean mined(JournalEntry entry) {
		return entry.mining() != null && entry.mining().blocks() > 0;
	}

	static String blocks(JournalEntry entry) {
		return mined(entry) ? "§f" + Format.number(entry.mining().blocks()) : NONE;
	}

	static Double boostShare(JournalEntry entry) {
		if (!mined(entry) || entry.mining().boostBlocks() == null) return null;
		return entry.mining().boostBlocks() / (double) entry.mining().blocks();
	}

	static String boost(JournalEntry entry) {
		Double share = boostShare(entry);
		return share == null ? NONE : "§f" + Format.percent(share);
	}
}
