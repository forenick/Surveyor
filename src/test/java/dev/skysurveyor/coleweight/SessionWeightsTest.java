package dev.skysurveyor.coleweight;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionWeightsTest {
	private static final Weights WEIGHTS = new Weights(Map.of());
	private final SessionWeights kept = new SessionWeights();

	private static MiningEntry umber(long at, long count) {
		return new MiningEntry(1, at, 1, Map.of("Umber", count), false, null);
	}

	private static SessionSummary session(MiningEntry... mined) {
		return new SessionSummary(1, List.of(), List.of(mined), List.of(), 0);
	}

	@Test
	void followsWhatTheSessionHasNow() {
		MiningEntry first = umber(1, 65_000);
		assertEquals(1, kept.of(session(first), WEIGHTS), 1e-9);
		assertEquals(1, kept.of(session(first), WEIGHTS), 1e-9);
		assertEquals(3, kept.of(session(first, umber(2, 130_000)), WEIGHTS), 1e-9, "mined more");
		assertEquals(2, kept.of(session(umber(1, 130_000)), WEIGHTS), 1e-9, "one entry replaced by another");
	}

	@Test
	void newCostsCountForOldSessions() {
		SessionSummary session = session(umber(1, 65_000));
		assertEquals(1, kept.of(session, WEIGHTS), 1e-9);
		assertEquals(0.5, kept.of(session, new Weights(Map.of("Umber", 130_000.0))), 1e-9);
	}
}
