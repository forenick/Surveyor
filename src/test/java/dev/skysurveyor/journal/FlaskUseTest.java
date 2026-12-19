package dev.skysurveyor.journal;

import java.util.List;

import org.junit.jupiter.api.Test;

import static dev.skysurveyor.journal.EntryBuilder.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlaskUseTest {
	@Test
	void countsShaftsWithTheFlaskRunning() {
		FlaskUse use = FlaskUse.of(List.of(entry().fiesta(true, 300_000L).build(), entry().fiesta(true, 0L).build(),
				entry().fiesta(false, 0L).build(), entry().fiesta(true, 60_500L).build()));
		assertEquals(new FlaskUse(2, 4, 360_500), use);
		assertTrue(use.any());
	}

	@Test
	void olderShaftsDontCount() {
		FlaskUse use = FlaskUse.of(List.of(entry().build(), entry().fiesta(true, 120_000L).build()));
		assertEquals(new FlaskUse(1, 1, 120_000), use);
		assertFalse(FlaskUse.of(List.of(entry().build())).any());
	}

	@Test
	void stretchesOfShaftsInARow() {
		List<JournalEntry> shafts = List.of(entry().fiesta(true, 1_000L).build(), entry().fiesta(true, 2_000L).build(), entry().fiesta(false, 0L).build(),
				entry().fiesta(true, 500L).build(), entry().build(), entry().fiesta(true, 3_000L).build());
		assertEquals(List.of(new FlaskUse.Stretch(0, 1), new FlaskUse.Stretch(3, 3), new FlaskUse.Stretch(5, 5)), FlaskUse.stretches(shafts));
		assertEquals(2, FlaskUse.stretches(shafts).getFirst().size());
		assertEquals(List.of(), FlaskUse.stretches(List.of(entry().build(), entry().fiesta(true, 0L).build())));
	}
}
