package dev.skysurveyor.calc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

// the hover on a box it couldnt read shows these, so they must parse
class NumberIdHintTest {
	@Test
	void hintExamplesParse() {
		assertNotNull(NumberId.SPAWN.parse("1:44"));
		assertNotNull(NumberId.SPAWN.parse("104"));
		assertNotNull(NumberId.SPAWN.parse("1m 44s"));
		assertNotNull(NumberId.FREEZE.parse("12:40"));
		assertNotNull(NumberId.FREEZE.parse("12m 40s"));
		assertNotNull(NumberId.EFFICIENCY.parse("64%"));
		assertNotNull(NumberId.EFFICIENCY.parse("64"));
		assertNotNull(NumberId.SPREAD.parse("16%"));
		assertNotNull(NumberId.CLOSE_CALL.parse("1.4M"));
		assertNotNull(NumberId.CLOSE_CALL.parse("500k"));
		assertNotNull(NumberId.CLOSE_CALL.parse("1500"));
		assertNotNull(NumberId.REFINED_MIND.parse("5"));
		assertNotNull(NumberId.GLOSSY_FORTUNE.parse("10"));
		for (NumberId id : NumberId.values()) assertNotNull(id.hint(), id.name());
	}

	@Test
	void theBandTakesAShareOrCoins() {
		assertEquals(0.05, NumberId.CLOSE_CALL.parse("5%"), 1e-12);
		assertEquals(0.05, NumberId.CLOSE_CALL.parse("5"), 1e-12);
		assertEquals(0.075, NumberId.CLOSE_CALL.parse("7,5 %"), 1e-12);
		assertEquals(0.0, NumberId.CLOSE_CALL.parse("0"));
		assertEquals(500_000.0, NumberId.CLOSE_CALL.parse("500k"));
		assertEquals(750_000.0, NumberId.CLOSE_CALL.parse("750,000"));
		assertNull(NumberId.CLOSE_CALL.parse("150%"));
		assertNull(NumberId.CLOSE_CALL.parse("100%"));
		assertEquals(50.0, NumberId.CLOSE_CALL.parse("0.05k"));
		assertNull(NumberId.CLOSE_CALL.parse("0.0001k"));
		assertEquals("5%", NumberId.CLOSE_CALL.format(0.05));
		assertEquals("7.5%", NumberId.CLOSE_CALL.format(0.075));
		assertEquals("500.0k", NumberId.CLOSE_CALL.format(500_000));
	}
}
