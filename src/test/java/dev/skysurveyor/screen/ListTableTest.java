package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.screen.ListTable.Column;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ListTableTest {
	private static final List<Column> COLUMNS = List.of(new Column("name", "Name", false, 1, 0), new Column("length", "Length", true, 1, 1),
			new Column("shafts", "Shafts", true, 1, 2));

	private static List<String> keys(ListTable.Fit fit) {
		return fit.columns().stream().map(Column::key).toList();
	}

	@Test
	void roomIsSharedByWeight() {
		assertArrayEquals(new int[] {200, 100}, ListTable.spread(new int[] {10, 10}, new int[] {2, 1}, 300));
	}

	@Test
	void aColumnNeverGetsLessThanItsText() {
		assertArrayEquals(new int[] {180, 60, 60}, ListTable.spread(new int[] {180, 10, 10}, new int[] {1, 1, 1}, 300));
	}

	@Test
	void theWholeRoomIsUsed() {
		int sum = 0;
		for (int width : ListTable.spread(new int[] {10, 10, 10}, new int[] {1, 1, 1}, 100)) sum += width;
		assertEquals(100, sum);
	}

	@Test
	void columnsWithoutWeightKeepTheirSize() {
		assertArrayEquals(new int[] {30, 70}, ListTable.spread(new int[] {30, 10}, new int[] {0, 1}, 100));
	}

	@Test
	void theHighestDropGoesFirst() {
		int[] needs = {50, 40, 30};
		assertEquals(List.of("name", "length", "shafts"), keys(ListTable.fit(COLUMNS, needs, 120)));
		assertEquals(List.of("name", "length"), keys(ListTable.fit(COLUMNS, needs, 100)));
		assertEquals(List.of("name"), keys(ListTable.fit(COLUMNS, needs, 60)));
		assertEquals(List.of("name"), keys(ListTable.fit(COLUMNS, needs, 20)));
	}
}
