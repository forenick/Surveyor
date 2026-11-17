package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.screen.TableColumns.Column;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// made up widths, every shaft column 10 wide so each one costs 10 + gap
class TableColumnsTest {
	private static final int GAP = 6;
	private static final List<Column> EVEN = TableColumns.SHAFTS.stream().map(c -> c.withWidth(10)).toList();

	private static List<String> keys(List<Column> columns) {
		return columns.stream().map(Column::key).toList();
	}

	private static int needed(List<Column> columns) {
		return columns.stream().mapToInt(Column::width).sum() + GAP * (columns.size() - 1);
	}

	@Test
	void allFit() {
		assertEquals(keys(EVEN), keys(TableColumns.fit(EVEN, needed(EVEN), GAP)));
	}

	@Test
	void dropsInNicksOrder() {
		List<String> dropped = new ArrayList<>();
		List<String> expected = List.of("campfire", "number", "time", "inside", "powder", "spawn");
		for (int step = 1; step <= expected.size(); step++) {
			List<String> shown = keys(TableColumns.fit(EVEN, needed(EVEN) - step * (10 + GAP), GAP));
			dropped.clear();
			for (String key : keys(EVEN)) if (!shown.contains(key)) dropped.add(key);
			// each step drops exactly the next one
			assertEquals(Set.copyOf(expected.subList(0, step)), Set.copyOf(dropped));
		}
	}

	@Test
	void shaftCorpsesMinedCoinsNeverDrop() {
		assertEquals(List.of("shaft", "corpses", "mined", "coins"), keys(TableColumns.fit(EVEN, 0, GAP)));
	}

	@Test
	void corpsesGetsNoSpareRoom() {
		List<Column> columns = List.of(new Column("shaft", "Shaft", 40, false, 0), new Column("corpses", "Corpses", 90, false, 0).asTight(),
				new Column("coins", "Coins", 20, true, 0));
		// 30 spare over the 60 wide stretchy ones: 2/3 to shaft, 1/3 to coins
		List<Column> fitted = TableColumns.fit(columns, 40 + 90 + 20 + 2 * GAP + 30, GAP);
		assertEquals(List.of(20, 0, 10), fitted.stream().map(Column::extra).toList());
	}

	@Test
	void spareCappedAtDoubleWidth() {
		List<Column> columns = List.of(new Column("shaft", "Shaft", 40, false, 0), new Column("corpses", "Corpses", 90, false, 0).asTight());
		List<Column> fitted = TableColumns.fit(columns, 1000, GAP);
		assertEquals(List.of(40, 0), fitted.stream().map(Column::extra).toList());
	}

	@Test
	void measuredNeverBelowFixed() {
		// vanilla font fits: width stays
		assertEquals(44, TableColumns.atLeast(44, 30));
		assertEquals(44, TableColumns.atLeast(44, 43));
		// wider font or "Nov 15 2025": grows, +1 slack
		assertEquals(45, TableColumns.atLeast(44, 44));
		assertEquals(61, TableColumns.atLeast(44, 60));
		// 0 = all measured
		assertEquals(31, TableColumns.atLeast(0, 30));
	}

	@Test
	void measureKeepsTheRest() {
		Column corpses = new Column("corpses", "Corpses", 40, false, 3).asTight();
		Column grown = TableColumns.measure(corpses, 50);
		assertEquals(51, grown.width());
		assertEquals(List.of("corpses", "Corpses", false, 3, true), List.of(grown.key(), grown.title(), grown.right(), grown.dropOrder(), grown.tight()));
		assertEquals(40, TableColumns.measure(corpses, 20).width());
	}

	@Test
	void sortOnlyWhileItsColumnShows() {
		List<Column> small = TableColumns.fit(EVEN, 0, GAP);
		assertEquals("coins", TableColumns.shownSort("coins", small));
		assertNull(TableColumns.shownSort("inside", small));
		assertEquals("inside", TableColumns.shownSort("inside", EVEN));
		assertNull(TableColumns.shownSort(null, EVEN));
	}
}
