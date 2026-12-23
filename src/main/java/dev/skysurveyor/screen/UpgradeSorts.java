package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.skysurveyor.progression.ColumnSort;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.StatRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;

import static dev.skysurveyor.screen.ProgressionCells.payback;

// the order of every upgrade list, by the column title that was clicked
final class UpgradeSorts {
	static final String UPGRADES = "upgrades";
	static final String STAT = "stat";
	static final String USES = "uses";
	static final String PERKS = "perks";
	private static final Map<String, ColumnSort> FIRST_SORTS = Map.of(UPGRADES, new ColumnSort("pays", true), STAT, new ColumnSort("each", true), USES,
			new ColumnSort("net", false), PERKS, new ColumnSort("per", false));
	private static final Set<String> LOW_FIRST = Set.of("price", "pays", "each");
	private static final Map<String, Function<Row, Double>> ROW_VALUES = Map.of("price", r -> r.valued().price(), "adds", r -> r.valued().gain(), "pays",
			r -> payback(r.valued()));
	private static final Map<String, Function<StatRow, Double>> STAT_VALUES = Map.of("points", StatRow::points, "each", StatRow::perPoint, "adds",
			StatRow::gain, "pays", s -> payback(s.row().valued()));
	private static final Map<String, Function<UseRow, Double>> USE_VALUES = Map.of("price", UseRow::cost, "adds", u -> u.valued().gain(), "net",
			UseRow::net, "lasts", u -> u.use().minutes());
	private static final Map<String, Function<PerkRow, Double>> PERK_VALUES = Map.of("price", PerkRow::cost, "adds",
			p -> p.empty() ? null : p.valued().gain(), "per", p -> p.empty() || p.valued().gain() <= 0 ? null : p.perMillion());

	private final Map<String, ColumnSort> sorts = new HashMap<>();

	ColumnSort of(String list) {
		return sorts.getOrDefault(list, FIRST_SORTS.get(list));
	}

	void click(String list, String column) {
		sorts.put(list, of(list).click(column, LOW_FIRST.contains(column)));
	}

	private <T> List<T> sorted(String list, List<T> rows, Map<String, Function<T, Double>> values) {
		ColumnSort sort = of(list);
		return sort.equals(FIRST_SORTS.get(list)) ? rows : sort.sort(rows, values.get(sort.key()));
	}

	List<Row> rows(List<Row> rows) {
		return sorted(UPGRADES, rows, ROW_VALUES);
	}

	List<Row> main(ProgressionList.Result result) {
		return rows(result.prices() ? result.list() : result.noPrice());
	}

	List<UseRow> uses(ProgressionList.Result result) {
		return sorted(USES, result.uses(), USE_VALUES);
	}

	List<StatRow> stats(List<Row> main, Chip on) {
		return sorted(STAT, ProgressionList.byStat(main, on), STAT_VALUES);
	}

	Map<String, List<PerkRow>> perkGroups(ProgressionList.Result result) {
		Map<String, List<PerkRow>> byPowder = new LinkedHashMap<>();
		for (PerkRow p : result.perks()) byPowder.computeIfAbsent(p.perk().powder(), k -> new ArrayList<>()).add(p);
		byPowder.replaceAll((powder, perks) -> sorted(PERKS, perks, PERK_VALUES));
		return byPowder;
	}

	static List<Plain> notSeen(ProgressionList.Result result) {
		List<Plain> out = new ArrayList<>(result.notSeen());
		out.sort(Comparator.comparingInt(p -> {
			Menu menu = Owned.readFrom(p.upgrade()).menu();
			return menu == null ? Menu.values().length : menu.ordinal();
		}));
		return out;
	}
}
