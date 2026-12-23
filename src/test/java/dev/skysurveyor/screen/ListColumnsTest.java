package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.settings.JournalLayout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
		assertEquals(List.of("date", "start", "coins", "length", "fromLater"), sessions.sessionList());
		assertEquals(layout.shafts(), sessions.shafts());
		JournalLayout shafts = ShaftColumns.with(sessions, List.of("spawn"));
		assertEquals(List.of("shaft", "spawn", "fromLater"), shafts.shaftList());
		assertEquals(List.of("rate"), shafts.cardList());
		assertEquals(sessions.sessions(), shafts.sessions());
	}

	@Test
	void resetGoesBackToTheDefaults() {
		assertNull(SessionColumns.with(JournalLayout.DEFAULTS, List.of("coins")).withSessions(null).sessions());
	}
}
