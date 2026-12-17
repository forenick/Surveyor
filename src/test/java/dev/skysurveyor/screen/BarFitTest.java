package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.screen.BarFit.Fit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BarFitTest {
	private static final List<Integer> LEFT = List.of(48, 66, 86, 100);
	private static final int GAP = 3;
	private static final int ALL = 48 + 66 + 86 + 100 + 4 * GAP;
	private static final int WORD = 32;
	private static final int RIGHT = 80;

	@Test
	void oneRowWhenItFits() {
		assertEquals(new Fit(true, List.of(4)), BarFit.fit(WORD + ALL + RIGHT, WORD, LEFT, GAP, RIGHT));
		assertEquals(new Fit(false, List.of(4)), BarFit.fit(ALL + RIGHT, 0, LEFT, GAP, RIGHT));
	}

	@Test
	void wordGoesFirst() {
		assertEquals(new Fit(false, List.of(4)), BarFit.fit(WORD + ALL + RIGHT - 1, WORD, LEFT, GAP, RIGHT));
		assertEquals(new Fit(false, List.of(4)), BarFit.fit(ALL + RIGHT, WORD, LEFT, GAP, RIGHT));
	}

	@Test
	void thenTheLastOnesGoUnder() {
		assertEquals(new Fit(false, List.of(3, 1)), BarFit.fit(ALL + RIGHT - GAP - 1, WORD, LEFT, GAP, RIGHT));
		assertEquals(new Fit(false, List.of(1, 2, 1)), BarFit.fit(160, WORD, LEFT, GAP, RIGHT));
	}

	@Test
	void everyButtonStaysOnANarrowScreen() {
		assertEquals(new Fit(false, List.of(1, 1, 1, 1)), BarFit.fit(10, WORD, LEFT, GAP, RIGHT));
	}

	@Test
	void nothingOnTheLeft() {
		assertEquals(new Fit(false, List.of(0)), BarFit.fit(WORD, 0, List.of(), GAP, 16));
	}
}
