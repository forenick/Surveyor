package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.PersonalBests.Def;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PbResultsTest {
	private static final Def A = new Def("shaft_coins", null, null, null);
	private static final Def B = new Def("shaft_gems", null, null, null);
	private static final Def C = new Def("session_shafts", null, null, null);

	@Test
	void movedLandsInTheGap() {
		assertEquals(List.of(B, C, A), PbResults.moved(List.of(A, B, C), 0, 3));
		assertEquals(List.of(B, A, C), PbResults.moved(List.of(A, B, C), 0, 2));
		assertEquals(List.of(C, A, B), PbResults.moved(List.of(A, B, C), 2, 0));
	}

	@Test
	void gapsBesideItKeepItsPlace() {
		assertEquals(List.of(A, B, C), PbResults.moved(List.of(A, B, C), 1, 1));
		assertEquals(List.of(A, B, C), PbResults.moved(List.of(A, B, C), 1, 2));
	}
}
