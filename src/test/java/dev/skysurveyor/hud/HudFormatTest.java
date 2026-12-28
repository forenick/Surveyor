package dev.skysurveyor.hud;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.hud.HudValue.Kind;
import dev.skysurveyor.hud.HudValue.Range;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudFormatTest {
	@Test
	void formatsEveryKind() {
		assertEquals("1:42", HudFormat.format(Kind.TIME, 0, 102_900L));
		assertEquals("1m 42s", HudFormat.format(Kind.TIME, 1, 102_000L));
		assertEquals("42s", HudFormat.format(Kind.TIME, 1, 42_000L));
		assertEquals("102s", HudFormat.format(Kind.TIME, 2, 102_000L));
		assertEquals("42m", HudFormat.format(Kind.TIME, 3, 2_532_000L));
		assertEquals("1h 0m", HudFormat.format(Kind.TIME, 3, 3_600_000L));
		assertEquals("3:15", HudFormat.format(Kind.TIME, 3, 195_000L));
		assertEquals(3, new HudLayout.Line(HudValue.PRISTINE_POTATO).format);
		assertEquals("43,436", HudFormat.format(Kind.INTEGER, 0, 43_436L));
		assertEquals("43.4k", HudFormat.format(Kind.INTEGER, 1, 43_436L));
		assertEquals("1.2M", HudFormat.format(Kind.INTEGER, 1, 1_204_310L));
		assertEquals("999", HudFormat.format(Kind.INTEGER, 1, 999L));
		assertEquals("999.9k", HudFormat.format(Kind.INTEGER, 1, 999_949L));
		assertEquals("1.0M", HudFormat.format(Kind.INTEGER, 1, 999_950L), "not 1000.0k");
		assertEquals("43436", HudFormat.format(Kind.INTEGER, 2, 43_436L));
		assertEquals("2,880.4", HudFormat.format(Kind.DECIMAL, 0, 2880.42));
		assertEquals("19.4", HudFormat.format(Kind.DECIMAL, 0, 19.42));
		assertEquals("19", HudFormat.format(Kind.DECIMAL, 1, 19.42));
		assertEquals("19.42", HudFormat.format(Kind.DECIMAL, 2, 19.42));
		assertEquals("-", HudFormat.format(Kind.DECIMAL, 0, null));
		assertEquals("19.4", HudFormat.format(Kind.DECIMAL, 9, 19.42), "an unknown format falls back to the first");
	}

	@Test
	void longTimesGetHours() {
		assertEquals("1:16:14", HudFormat.format(Kind.TIME, 0, 4_574_000L));
		assertEquals("1h 16m", HudFormat.format(Kind.TIME, 1, 4_574_000L));
		assertEquals("4574s", HudFormat.format(Kind.TIME, 2, 4_574_000L));
		assertEquals("59:59", HudFormat.format(Kind.TIME, 0, 3_599_000L), "under an hour stays the same");
	}

	@Test
	void thresholdsAsTyped() {
		assertEquals(90.0, HudFormat.parseThreshold(Kind.TIME, "1:30"));
		assertEquals(90.0, HudFormat.parseThreshold(Kind.TIME, " 90 "));
		assertNull(HudFormat.parseThreshold(Kind.TIME, "1:3"));
		assertNull(HudFormat.parseThreshold(Kind.TIME, "1:75"));
		assertEquals(-50.0, HudFormat.parseThreshold(Kind.TEXT, "-50"));
		assertEquals(43436.0, HudFormat.parseThreshold(Kind.INTEGER, "43,436"));
		assertNull(HudFormat.parseThreshold(Kind.DECIMAL, "abc"));
		assertEquals("1:30", HudFormat.thresholdText(Kind.TIME, 90));
		assertEquals("-50", HudFormat.thresholdText(Kind.TEXT, -50));
		assertEquals("2.5", HudFormat.thresholdText(Kind.DECIMAL, 2.5));
	}

	@Test
	void thresholdCommasAndMinus() {
		assertEquals(2.5, HudFormat.parseThreshold(Kind.DECIMAL, "2,5"), "a lone comma is a decimal point");
		assertEquals(1500.0, HudFormat.parseThreshold(Kind.INTEGER, "1,500"), "groups of three are thousands");
		assertEquals(1_204_310.0, HudFormat.parseThreshold(Kind.INTEGER, "1,204,310"));
		assertNull(HudFormat.parseThreshold(Kind.INTEGER, "1,2,3"));
		assertNull(HudFormat.parseThreshold(Kind.TIME, "1-2:30"));
		assertEquals(-30.0, HudFormat.parseThreshold(Kind.TIME, "-0:30"));
		assertNull(HudFormat.parseThreshold(Kind.DECIMAL, "1e5"));
		assertNull(HudFormat.parseThreshold(Kind.DECIMAL, "NaN"));
		assertNull(HudFormat.parseThreshold(Kind.TIME, "99999999999999999999:00"));
		assertEquals(0.5, HudFormat.parseThreshold(Kind.DECIMAL, ".5"));
	}

	@Test
	void coinThresholds() {
		assertEquals(List.of("0.0M", "#,##0", "0"), HudFormat.options(Kind.COINS));
		assertEquals(1_500_000.0, HudFormat.parseThreshold(Kind.COINS, "1.5M"));
		assertEquals(1_500_000.0, HudFormat.parseThreshold(Kind.COINS, "1,5m"));
		assertEquals(250_000.0, HudFormat.parseThreshold(Kind.COINS, "250k"));
		assertEquals(2_000_000_000.0, HudFormat.parseThreshold(Kind.COINS, "2b"));
		assertEquals(-500_000.0, HudFormat.parseThreshold(Kind.COINS, "-500k"));
		assertEquals(1_204_310.0, HudFormat.parseThreshold(Kind.COINS, "1,204,310"));
		assertNull(HudFormat.parseThreshold(Kind.INTEGER, "1.5M"), "only coins take k, M and B");
		assertNull(HudFormat.parseThreshold(Kind.COINS, "1.5x"));
		assertEquals("2.4M", HudFormat.thresholdText(Kind.COINS, 2_400_000));
		assertEquals("250k", HudFormat.thresholdText(Kind.COINS, 250_000));
		assertEquals("-3M", HudFormat.thresholdText(Kind.COINS, -3_000_000));
		assertEquals("2431000", HudFormat.thresholdText(Kind.COINS, 2_431_000), "not rounded away");
		assertEquals("950", HudFormat.thresholdText(Kind.COINS, 950));
		assertTrue(HudColors.comparable(HudValue.COINS, HudValue.COINS_PER_SHAFT));
		assertFalse(HudColors.comparable(HudValue.COINS, HudValue.SESSION_POWDER), "coins only vs coins");
	}

	@Test
	void formatCodesMatchTheFormats() {
		assertEquals(List.of("#,##0", "0.0k", "0"), HudFormat.options(Kind.INTEGER));
		assertEquals(List.of("0.0", "0", "0.00"), HudFormat.options(Kind.DECIMAL));
		assertEquals(List.of("m:ss", "m\"m\" s\"s\"", "s\"s\"", "m\"m\""), HudFormat.options(Kind.TIME));
		for (Kind kind : List.of(Kind.INTEGER, Kind.DECIMAL, Kind.TIME)) {
			assertEquals(HudFormat.options(kind).size(), HudFormat.names(kind).size(), kind + " names");
			for (int i = 0; i < HudFormat.options(kind).size(); i++) assertFalse(HudFormat.example(kind, i, "").isEmpty());
		}
		assertEquals("43.4kms, 1.2Mms", HudFormat.example(Kind.INTEGER, 1, HudBoxText.suffix(HudValue.PING, null)));
		assertEquals("43,436/h", HudFormat.example(Kind.INTEGER, 0, HudBoxText.suffix(HudValue.SESSION_POWDER, Range.PER_HOUR)));
	}
}
