package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.settings.JournalLayout;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.coinText;

// the columns after the shaft itself. ids are saved, so they never change
final class ShaftColumns {
	static final String CORPSES = "corpses";
	static final String EFFICIENCY = "eff";
	static final String COINS = "coins";
	static final String MINED = "mined";
	static final ListTable.Column SHAFT = new ListTable.Column("shaft", "Shaft", false, 13, 0);
	static final List<ListTable.Column> ALL = List.of(new ListTable.Column("number", "#", true, 0, 9),
			new ListTable.Column("time", "Entered", true, 8, 6), new ListTable.Column("spawn", "Spawn", true, 9, 4),
			new ListTable.Column("inside", "Inside", true, 9, 3), new ListTable.Column(CORPSES, "Corpses", false, 16, 0),
			new ListTable.Column("powder", "Powder", true, 9, 7), new ListTable.Column(MINED, "Mined (Fine)", true, 10, 0),
			new ListTable.Column(EFFICIENCY, "Efficiency", true, 9, 8), new ListTable.Column(COINS, "Coins", true, 10, 0),
			new ListTable.Column("campfire", "Campfire", true, 9, 10), new ListTable.Column("exit", "Exit", false, 8, 11),
			new ListTable.Column("mayhem", "Mayhem", false, 9, 12), new ListTable.Column("cold", "Cold", true, 7, 13),
			new ListTable.Column("pristine", "Pristine", true, 8, 14), new ListTable.Column("scrap", "Scrap", true, 7, 15),
			new ListTable.Column("blocks", "Blocks", true, 8, 16), new ListTable.Column("boost", "In boost", true, 8, 17));
	private static final List<String> DEFAULTS = List.of("spawn", "inside", CORPSES, MINED, COINS);

	private ShaftColumns() {
	}

	static List<String> ids() {
		return ALL.stream().map(ListTable.Column::key).toList();
	}

	static ListTable.Column of(String id) {
		return ALL.stream().filter(c -> c.key().equals(id)).findFirst().orElseThrow();
	}

	static List<String> shown(JournalLayout layout) {
		return layout.shafts() == null ? DEFAULTS : LayoutEdit.shown(layout.shafts(), ids(), DEFAULTS);
	}

	static JournalLayout with(JournalLayout layout, List<String> shown) {
		List<String> saved = new ArrayList<>(List.of(SHAFT.key()));
		saved.addAll(shown);
		for (String id : layout.shaftList()) if (!saved.contains(id) && !ids().contains(id)) saved.add(id);
		return layout.withShafts(saved);
	}

	static String text(String id, JournalEntry entry, int index, Double coins, Double usualEfficiency) {
		return switch (id) {
			case "number" -> "§7" + (index + 1);
			case "time" -> "§7" + clock(entry.enteredAt());
			case "spawn" -> JournalText.spawnCell(entry.searchMillis());
			case "inside" -> "§f" + Format.duration(entry.durationMillis());
			case "powder" -> "§b" + Format.number(JournalStats.powder(entry));
			case MINED -> "§f" + ScreenParts.strip(JournalText.mined(entry, Surveyor.MONEY.settings().metalTierUsed().tier()));
			case EFFICIENCY -> JournalText.efficiency(entry, usualEfficiency);
			case COINS -> coinText(coins);
			case "campfire" -> campfire(entry);
			case "exit" -> JournalText.exit(entry);
			case "mayhem" -> TableColumns.mayhem(entry);
			case "cold" -> TableColumns.cold(entry);
			case "pristine" -> TableColumns.pristine(entry);
			case "scrap" -> TableColumns.scrap(entry);
			case "blocks" -> TableColumns.blocks(entry);
			case "boost" -> TableColumns.boost(entry);
			default -> "";
		};
	}

	static String text(String id, NotMined.Sums sums) {
		return switch (id) {
			case "time" -> "§7" + clock(sums.firstEntered());
			case "spawn" -> sums.spawn() == null ? "§7-" : "§7" + Format.duration(sums.spawn());
			case "inside" -> "§7" + Format.duration(sums.inside());
			case "powder" -> "§7" + Format.number(sums.powder());
			case COINS -> coinText(sums.coins());
			case "campfire" -> count(sums.campfires());
			case "pristine" -> count(sums.pristine());
			case "scrap" -> count(sums.scrap());
			case "blocks" -> count(sums.blocks());
			case MINED -> "§7-";
			default -> "";
		};
	}

	private static String count(long count) {
		return count == 0 ? "§7-" : "§7" + Format.number(count);
	}

	private static String campfire(JournalEntry entry) {
		int count = TableColumns.campfires(entry);
		if (count == 0) return "§7-";
		if (entry.campfireColds() == null || entry.campfireColds().isEmpty()) return "§f" + count;
		String colds = String.join("§7, ", entry.campfireColds().stream().map(cold -> cold == null ? "§7?" : "§b" + cold + "❄").toList());
		return count > entry.campfireColds().size() ? "§f" + count + " §7at " + colds : colds;
	}

	// an own column with nothing in it for this session leaves its room to the others
	static boolean leavesWhenEmpty(String id) {
		return !DEFAULTS.contains(id);
	}

	static List<String> tips(String id) {
		if (id.equals(MINED)) return List.of("Gems in Fine, metal as " + SettingsList.label(Surveyor.MONEY.settings().metalTierUsed()));
		return TIPS.getOrDefault(id, List.of());
	}

	private static final Map<String, List<String>> TIPS = Map.ofEntries(Map.entry("spawn", List.of("Mining time until the shaft spawned")),
			Map.entry(CORPSES, List.of("Looted / in the shaft")),
			Map.entry("powder", List.of("Glacite Powder from shafts", "Corpse loot plus the bonus for leaving")),
			Map.entry(EFFICIENCY, List.of("Blocks you broke against nonstop mining", "From your first gem block, no Gemstone Spread")),
			Map.entry(COINS, List.of("Net coins from this shaft", "Keys and campfires taken off")),
			Map.entry("campfire", List.of("Campfires you placed, with your Cold at each")),
			Map.entry("exit", List.of("How you left: by the exit, warped out or frozen")), Map.entry("mayhem", List.of("Your Mineshaft Mayhem buff")),
			Map.entry("cold", List.of("Your Cold when you left")), Map.entry("pristine", List.of("Pristine procs while you mined here")),
			Map.entry("scrap", List.of("Suspicious Scrap you found")), Map.entry("blocks", List.of("Gem blocks you broke")),
			Map.entry("boost", List.of("Share of your blocks you broke in boost")));
}
