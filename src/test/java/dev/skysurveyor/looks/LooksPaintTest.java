package dev.skysurveyor.looks;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.settings.LooksSettings;
import dev.skysurveyor.settings.LooksSettings.Snow;
import dev.skysurveyor.settings.LooksSettings.Style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LooksPaintTest {
	private static List<El> boxes() {
		List<El> els = new ArrayList<>();
		els.add(new El("hud:session", El.Kind.HUD, 5, 39, 92, 47, 92, 47, 0));
		els.add(new El("hud:profit", El.Kind.HUD, 5, 90, 190, 128, 190, 128, 0));
		els.add(new El("hud:spawn", El.Kind.HUD, 5, 240, 60, 44, 60, 44, 0));
		return els;
	}

	@Test
	void paintsEveryStyleAndSize() {
		for (Style style : Style.values()) {
			for (Snow snow : Snow.values()) {
				for (int w = 6; w < 320; w += 37) {
					for (int h = 6; h < 200; h += 41) {
						El e = new El("hud:x" + w, El.Kind.HUD, w, h, w, h, w, h, 0);
						XmasPaint.plan(List.of(e));
						Buf b = XmasPaint.paint(e, new XmasPaint.Opts(style, 0xFF5555, 0.85, snow, 123_456_789L));
						assertTrue(b.width() >= w && b.height() >= h);
					}
				}
			}
		}
	}

	@Test
	void linksTheStuckBoxAndPicksTheBiggestAsHero() {
		List<El> els = boxes();
		XmasPaint.plan(els);
		assertTrue(els.get(1).hero);
		assertEquals(4, els.get(0).below.gap());
		assertEquals(4, els.get(1).above.gap());
	}

	@Test
	void autoFollowsTheDay() {
		Supplier<LocalDate> real = LiveLooks.today;
		try {
			LiveLooks.today = () -> LocalDate.of(2026, 12, 31);
			int december = new LiveLooks(() -> LooksSettings.DEFAULTS).version();
			LiveLooks.today = () -> LocalDate.of(2027, 1, 1);
			assertNotEquals(december, new LiveLooks(() -> LooksSettings.DEFAULTS).version());
		} finally {
			LiveLooks.today = real;
		}
	}

	private static boolean drawn(Buf b, int x, int y) {
		return b.argb(b.left() + x, b.top() + y) >>> 24 != 0;
	}

	@Test
	void aBoxUnderAnotherGetsADustingThereAndSnowBesideIt() {
		List<El> els = boxes();
		XmasPaint.plan(els);
		Buf b = XmasPaint.paint(els.get(1), new XmasPaint.Opts(Style.SNOWFALL, 0xFF5555, 0.85, Snow.OFF, 0));
		assertTrue(drawn(b, 40, -1));
		assertFalse(drawn(b, 40, -2));
		assertTrue(drawn(b, 150, -2));
	}

	@Test
	void aShortStripBesideTheBoxAboveStaysBare() {
		List<El> els = new ArrayList<>();
		els.add(new El("hud:top", El.Kind.HUD, 5, 39, 92, 47, 92, 47, 0));
		els.add(new El("hud:under", El.Kind.HUD, 5, 90, 102, 60, 102, 60, 0));
		XmasPaint.plan(els);
		for (Style style : Style.values()) {
			Buf b = XmasPaint.paint(els.get(1), new XmasPaint.Opts(style, 0xFF5555, 0.85, Snow.OFF, 0));
			for (int x = 92; x < 102; x++) assertFalse(drawn(b, x, -2), style + " at " + x);
		}
	}

	@Test
	void aBoxWithRoomAboveItKeepsItsDecoration() {
		List<El> els = new ArrayList<>();
		els.add(new El("hud:top", El.Kind.HUD, 5, 39, 92, 47, 92, 47, 0));
		els.add(new El("hud:under", El.Kind.HUD, 5, 96, 92, 60, 92, 60, 0));
		XmasPaint.plan(els);
		for (Style style : Style.values()) {
			Buf b = XmasPaint.paint(els.get(1), new XmasPaint.Opts(style, 0xFF5555, 0.85, Snow.OFF, 0));
			assertTrue(drawn(b, 40, -2), style.toString());
		}
	}

	@Test
	void iciclesStopAtTheBoxBelow() {
		List<El> els = boxes();
		XmasPaint.plan(els);
		Buf b = XmasPaint.paint(els.get(0), new XmasPaint.Opts(Style.SNOWFALL, 0xFF5555, 0.85, Snow.OFF, 0));
		for (int x = 0; x < 92; x++) assertFalse(drawn(b, x, 47 + 4), "icicle past the gap at " + x);
	}

	@Test
	void theBodyIsTheModsOwnDarkPanelAtTheOpacity() {
		El e = new El("hud:a", El.Kind.HUD, 0, 0, 80, 40, 80, 40, 0);
		XmasPaint.plan(List.of(e));
		for (Style style : Style.values()) {
			Buf b = XmasPaint.paint(e, new XmasPaint.Opts(style, 0xFF5555, 1, Snow.OFF, 0));
			assertEquals(0xFF141414, b.argb(b.left() + 40, b.top() + 25));
			Buf half = XmasPaint.paint(e, new XmasPaint.Opts(style, 0xFF5555, 0.5, Snow.OFF, 0));
			assertEquals(128, half.argb(half.left() + 40, half.top() + 25) >>> 24, 1);
		}
	}

	@Test
	void everyDrawnPieceHasEvenRows() {
		List<String[]> pieces = new ArrayList<>(List.of(XmasArt.ICE));
		pieces.add(XmasArt.TREE);
		pieces.add(XmasArt.GARLAND);
		pieces.add(XmasArt.BOW);
		for (String[] piece : pieces) {
			for (String row : piece) assertEquals(piece[0].length(), row.length(), row);
		}
	}

	@Test
	void snowmanDrawsForAMinuteWithoutThrowing() {
		Snowman man = new Snowman();
		for (Style style : Style.values()) {
			for (long t = 0; t < 400_000; t += 50) {
				List<El> els = boxes();
				XmasPaint.plan(els);
				for (El e : els) XmasPaint.paint(e, new XmasPaint.Opts(style, 0xFF5555, 0.85, Snow.LIGHT, t));
				int[] count = { 0 };
				man.draw(els, style, 0xFF5555, true, t, (x, y, argb) -> count[0]++);
				assertTrue(count[0] > 40, "snowman drawn at " + t);
			}
		}
	}

	@Test
	void autoIsDecemberOnly() {
		LooksSettings auto = LooksSettings.DEFAULTS;
		assertTrue(auto.on(LocalDate.of(2026, 12, 24)));
		assertTrue(!auto.on(LocalDate.of(2027, 1, 1)));
		assertTrue(auto.withLook(LooksSettings.Look.ON).on(LocalDate.of(2027, 6, 1)));
	}

	@Test
	void paintsAgainOnlyWhenSomethingChanged() {
		Painted painted = new Painted();
		XmasPaint.Opts opts = new XmasPaint.Opts(Style.GARLAND, 0xFF5555, 0.85, Snow.LIGHT, 1000);
		assertTrue(painted.update(List.of(board(90)), opts));
		Buf first = painted.buf(0);
		assertFalse(painted.update(List.of(board(90)), opts));
		assertSame(first, painted.buf(0));
		assertTrue(painted.update(List.of(board(99)), opts));
		assertTrue(painted.update(List.of(board(99)), new XmasPaint.Opts(Style.GARLAND, 0xFF5555, 0.85, Snow.LIGHT, 1050)));
	}

	private static El board(int height) {
		return new El("board", El.Kind.BOARD, 5, 5, 120, height, 120, height, 10);
	}
}
