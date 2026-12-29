package dev.skysurveyor.data;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorpseSpotsTest {
	private static final List<String> LAYOUTS = List.of("AMBE_1", "AMET_1", "AQUA_1", "AQUA_2", "CITR_1", "CITR_2", "FAIR_1", "JADE_1",
			"JASP_1", "LITT_L", "ONYX_1", "ONYX_2", "OPAL_1", "PERI_1", "PERI_2", "RUBY_1", "RUBY_2", "SAPP_1", "TITA_1", "TOPA_1", "TUNG_1",
			"UMBE_1", "AQUA_C", "CITR_C", "JASP_C", "ONYX_C", "OPAL_C", "PERI_C", "RUBY_C");

	@Test
	void everyLayoutHasSpots() {
		CorpseSpots spots = CorpseSpots.defaults();
		for (String code : LAYOUTS) assertFalse(spots.get(code).isEmpty(), code);
		assertEquals(List.of(new CorpseSpots.Spot(-138.5, 3.5, -170.5)), spots.get("FAIR_1"));
		assertEquals(spots.get("JASP_C"), spots.get("RUBY_C"));
		assertEquals(3, spots.get("JASP_C").size());
		assertTrue(spots.get("LITT_1").isEmpty(), "littlefoot is LITT_L");
		assertTrue(spots.get(null).isEmpty());
	}

	@Test
	void skipsCommentsAndBadParts() {
		CorpseSpots spots = new CorpseSpots(List.of("# JADE_1 = 1 2 3", "TOPA_1 = 1 2, 4 5 6  # 2 visits", "*_C = -1.5 2 3.5"));
		assertEquals(List.of("TOPA_1", "*_C"), spots.codes());
		assertEquals(List.of(new CorpseSpots.Spot(4, 5, 6)), spots.get("TOPA_1"));
		assertEquals(List.of(new CorpseSpots.Spot(-1.5, 2, 3.5)), spots.get("AMET_C"));
		assertTrue(spots.get("JADE_1").isEmpty());
	}

	@Test
	void completeLayouts() {
		CorpseSpots spots = new CorpseSpots(List.of("TOPA_1 = 4 5 6", "*_C = 1 2 3", "complete = TOPA_1, *_C"));
		assertTrue(spots.complete("TOPA_1"));
		assertTrue(spots.complete("PERI_C"), "crystal map");
		assertFalse(spots.complete("JADE_1"));
		assertFalse(spots.complete(null));
		assertFalse(CorpseSpots.defaults().complete("RUBY_1"));
		assertFalse(CorpseSpots.defaults().complete("JASP_1"));
		assertTrue(CorpseSpots.defaults().complete("TOPA_1"));
	}

	@Test
	void opalHasTheFifthSpot() {
		assertTrue(CorpseSpots.defaults().get("OPAL_1").contains(new CorpseSpots.Spot(-184.6, 4.4, -173.6)));
		assertTrue(CorpseSpots.defaults().complete("OPAL_1"));
	}
}
