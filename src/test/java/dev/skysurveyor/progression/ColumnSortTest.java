package dev.skysurveyor.progression;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColumnSortTest {
	private record Item(String name, Double value) {
	}

	private static final List<Item> ITEMS = List.of(new Item("a", 3.0), new Item("none", null), new Item("b", 1.0), new Item("c", 2.0),
			new Item("d", 1.0));
	private static final Function<Item, Double> VALUE = Item::value;

	private static List<String> names(List<Item> items) {
		return items.stream().map(Item::name).toList();
	}

	@Test
	void upGoesLowToHighWithEmptyLast() {
		assertEquals(List.of("b", "d", "c", "a", "none"), names(new ColumnSort("price", true).sort(ITEMS, VALUE)));
	}

	@Test
	void downGoesHighToLowWithEmptyLast() {
		assertEquals(List.of("a", "c", "b", "d", "none"), names(new ColumnSort("price", false).sort(ITEMS, VALUE)));
	}

	@Test
	void sameColumnFlips() {
		assertEquals(new ColumnSort("pays", false), new ColumnSort("pays", true).click("pays", true));
		assertEquals(new ColumnSort("pays", true), new ColumnSort("pays", false).click("pays", true));
	}

	@Test
	void otherColumnStartsItsOwnWay() {
		assertEquals(new ColumnSort("adds", false), new ColumnSort("pays", true).click("adds", false));
		assertEquals(new ColumnSort("price", true), new ColumnSort("pays", false).click("price", true));
	}

	@Test
	void leavesTheListAlone() {
		List<Item> items = Arrays.asList(ITEMS.toArray(Item[]::new));
		new ColumnSort("price", true).sort(items, VALUE);
		assertEquals(ITEMS, items);
	}
}
