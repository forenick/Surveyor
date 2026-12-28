package dev.skysurveyor.screen;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MinedGemsTest {
	private static List<MinedGems> gems(String... names) {
		return Stream.of(names).map(name -> new MinedGems(name, 100, 0)).toList();
	}

	@Test
	void aRowNamesTwoGemsAndCountsTheRest() {
		List<MinedGems> five = gems("Jasper", "Ruby", "Opal", "Topaz", "Jade");
		assertEquals(five.subList(0, 2), MinedGems.inRow(five));
		assertEquals("§7+3", MinedGems.more(five));
		assertEquals(gems("Jasper", "Ruby"), MinedGems.inRow(gems("Jasper", "Ruby")));
		assertEquals("", MinedGems.more(gems("Jasper", "Ruby")));
		assertEquals(List.of(), MinedGems.inRow(List.of()));
	}
}
