package dev.skysurveyor.screen;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.MetalCorpses;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CalculatorAnswerTest {
	private static Answer cell(double gain, boolean grey, boolean unsure) {
		return CalculatorAnswer.cell("§2Peridot", "2 Lapis", gain, 500_000, MetalCorpses.NONE, grey, unsure);
	}

	@Test
	void sayWhatToDoWithTheShaft() {
		assertEquals("§aMine", cell(901_000, false, false).big());
		assertEquals("§eYour call", cell(0, false, false).big());
		assertEquals("§cSkip", cell(-1, false, false).big());
		Answer mine = cell(901_000, false, false);
		assertEquals("§2Peridot §fwith 2 Lapis", mine.title());
		assertEquals("§a+901.0k §fover leaving", mine.line());
		assertEquals("§2Peridot §7with 2 Lapis", mine.stripUnder());
	}

	@Test
	void unsureCellKeepsItsMark() {
		assertEquals("§e+94.8k? §fover leaving", cell(94_800, false, true).stripLine());
	}

	@Test
	void startingValuesGetNoVerdict() {
		Answer grey = cell(901_000, true, false);
		assertEquals("§7+901.0k", grey.big());
		assertEquals("§7over leaving", grey.line());
	}

	@Test
	void anHourWithoutPricesIsADash() {
		assertEquals("§7-", CalculatorAnswer.hourly(null, null).big());
		assertEquals("", CalculatorAnswer.hourly(null, null).line());
		Answer hour = CalculatorAnswer.hourly(56_200_000.0, 51_100_000.0);
		assertEquals("§656.2M / h", hour.big());
		assertEquals("§fYou made 51.1M / h", hour.stripLine());
		assertEquals("§7Mining the green ones", hour.stripUnder());
	}
}
