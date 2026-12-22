package dev.skysurveyor.journal;

import java.nio.file.Path;
import java.util.concurrent.Executor;

public final class JournalFile extends JsonLinesFile<JournalEntry> {
	public JournalFile(Path file, Executor io) {
		super(file, JournalEntry.class, JournalFile::complete, io);
	}

	// the HUD and Stats don't check these for null, so a line without them is skipped
	private static boolean complete(JournalEntry entry) {
		return entry.exit() != null && entry.corpses() != null && entry.loots() != null && entry.mayhemBuffs() != null
				&& entry.campfiresAt() != null && entry.pristineItems() != null && entry.sacksAdded() != null
				&& entry.sacksRemoved() != null;
	}
}
