package dev.skysurveyor.screen;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.SessionBuilder;
import dev.skysurveyor.skills.SkillLevels;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class SessionXpTest {
	private static final long HALF_HOUR = 1_800_000;

	private static SessionSummary session(long id) {
		return SessionBuilder.session(id, List.of(EntryBuilder.entry(id, id).durationMillis(HALF_HOUR).build())).build();
	}

	@Test
	void sessionsWithoutXpDontSlowThePace() {
		SessionXp xp = SessionXp.of(List.of(session(1), session(100_000_000)), Map.of(1L, 500_000L)::get, null);
		assertEquals(500_000, xp.xp());
		assertEquals(1_000_000, xp.perHour(), 1);
	}

	@Test
	void nothingSeen() {
		SessionXp xp = SessionXp.of(List.of(session(1)), id -> null, null);
		assertFalse(xp.any());
		assertNull(xp.perHour());
	}

	@Test
	void nextLevels() {
		SkillLevels.Level level = SkillLevels.of(622_721_426L);
		SessionXp xp = SessionXp.of(List.of(session(1)), id -> 500_000L, level);
		assertEquals(List.of(90, 100), xp.steps().stream().map(step -> step.level()).toList());
		assertEquals(SkillLevels.total(90) - 622_721_426L, xp.steps().getFirst().xp());
	}
}
