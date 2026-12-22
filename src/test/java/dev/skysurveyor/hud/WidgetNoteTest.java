package dev.skysurveyor.hud;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.hud.HudData.SessionTotals;
import dev.skysurveyor.hud.HudData.Totals;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.util.MissingNote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WidgetNoteTest {
	@Test
	void pityNoteInsteadOfADash() {
		Box pity = HudLayout.defaults().boxes.get(4);
		assertEquals("pity", pity.id);
		HudData none = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		assertEquals(List.of("§7Pity: §b-"), HudFixtures.lines(pity, none, false), "no note till the tab list says so");
		assertEquals(WidgetNote.PITY.text(), HudFixtures.lines(pity, none.notes(Set.of(WidgetNote.PITY)), false));
		assertEquals(List.of("§7Pity: §b1,498/2,000"), HudFixtures.lines(pity, HudData.EXAMPLE, true), "editor shows the example");
		assertFalse(HudFixtures.lines(HudLayout.defaults().boxes.get(1), none.notes(Set.of(WidgetNote.PITY)), false).contains(WidgetNote.PITY.text().get(0)),
				"only boxes w/ pity");
		assertTrue(HudLayout.defaults().boxes.get(5).visible(true, true), "consumables in the defaults too");
	}

	@Test
	void pityNoteWaits() {
		MissingNote note = new MissingNote();
		note.update(0, true);
		assertFalse(note.on());
		note.update(MissingNote.AFTER_MILLIS, true);
		assertTrue(note.on());
		note.update(MissingNote.AFTER_MILLIS + 500, false);
		assertFalse(note.on(), "widget back");
		note.update(20_000, false);
		note.update(40_000, false);
		assertFalse(note.on());
		note.update(50_000, true);
		note.update(60_000, true);
		note.reset();
		assertFalse(note.on(), "warp clears it");
	}

	@Test
	void pityMissingOnlyInTheMines() {
		List<String> tab = List.of("Area: Dwarven Mines");
		TabListParser.Pity pity = new TabListParser.Pity(1_500, 2_000);
		assertTrue(TabListParser.pityMissing(tab, true, null));
		assertFalse(TabListParser.pityMissing(tab, true, pity), "widget there");
		assertFalse(TabListParser.pityMissing(tab, false, null), "no widget in shafts or elsewhere");
		assertFalse(TabListParser.pityMissing(List.of(), true, null), "tab still loading");
	}
}
