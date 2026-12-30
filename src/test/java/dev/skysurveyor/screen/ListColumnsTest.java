package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.settings.JournalLayout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListColumnsTest {
	@Test
	void columnsAPlayerPickedStay() {
		JournalLayout layout = new JournalLayout(List.of("shaft", "powder", "right", "coins"), null, List.of("date", "lapis", "right", "coins"));
		assertEquals(List.of("lapis", "coins"), SessionColumns.shown(layout));
		assertEquals(List.of("powder", "coins"), ShaftColumns.shown(layout));
	}

	@Test
	void newColumnsForAPlayerWhoNeverPicked() {
		assertTrue(SessionColumns.shown(JournalLayout.DEFAULTS).contains(SessionColumns.GEMS));
		assertTrue(ShaftColumns.shown(JournalLayout.DEFAULTS).contains(ShaftColumns.MINED));
	}

	@Test
	void changingOneListKeepsTheOthersAndIdsOfANewerVersion() {
		JournalLayout layout = new JournalLayout(List.of("shaft", "fromLater", "coins"), List.of("rate"), List.of("date", "fromLater", "coins"));
		JournalLayout sessions = SessionColumns.with(layout, List.of("coins", "length"));
		assertEquals(List.of("date", "fromLater", "coins", "length"), sessions.sessionList());
		assertEquals(layout.shafts(), sessions.shafts());
		JournalLayout shafts = ShaftColumns.with(sessions, List.of("spawn"));
		assertEquals(List.of("shaft", "fromLater", "spawn"), shafts.shaftList());
		assertEquals(List.of("rate"), shafts.cardList());
		assertEquals(sessions.sessions(), shafts.sessions());
	}

	@Test
	void coleweightIsOnlyThereForWhoTurnsItOn() {
		assertFalse(SessionColumns.shown(JournalLayout.DEFAULTS).contains("coleweight"));
		JournalLayout on = SessionColumns.with(JournalLayout.DEFAULTS, List.of("gems", "coleweight", "coins"));
		assertEquals(List.of("gems", "coleweight", "coins"), SessionColumns.shown(on));
	}

	@Test
	void whatTheListDoesntHaveKeepsItsPlace() {
		JournalLayout saved = JournalLayout.DEFAULTS.withSessions(List.of("date", "length", "right", "coins"));
		assertEquals(List.of("length", "coins"), SessionColumns.shown(saved));
		assertEquals(List.of("date", "length", "right", "coins", "shafts"), SessionColumns.with(saved, List.of("length", "coins", "shafts")).sessions());
		assertEquals(List.of("date", "right", "coins"), SessionColumns.with(saved, List.of("coins")).sessions());
		JournalLayout shafts = JournalLayout.DEFAULTS.withShafts(List.of("shaft", "later", "spawn", "right", "coins"));
		assertEquals(List.of("shaft", "later", "spawn", "right", "coins", "exit"), ShaftColumns.with(shafts, List.of("spawn", "coins", "exit")).shafts());
	}

	@Test
	void thePlainOldColumnsCanBePicked() {
		List<String> old = JournalLayout.SESSIONS.stream().filter(SessionColumns.SET.ids()::contains).toList();
		assertEquals(old, SessionColumns.shown(SessionColumns.with(JournalLayout.DEFAULTS, old)));
		List<String> shafts = JournalLayout.SHAFTS.stream().filter(ShaftColumns.SET.ids()::contains).toList();
		assertEquals(shafts, ShaftColumns.shown(ShaftColumns.with(JournalLayout.DEFAULTS, shafts)));
	}
}
