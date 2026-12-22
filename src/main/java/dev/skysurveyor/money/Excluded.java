package dev.skysurveyor.money;

import java.util.Set;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.util.KeptIds;

// only totals leave these shafts out, a shaft's own row, toast and summary still show its coins
public final class Excluded {
	public static final String FILE = "excluded.json";
	private static final String KEY = "shafts";
	public static final Excluded NONE = new Excluded(KeptIds.none(KEY));

	private final KeptIds shafts;

	private Excluded(KeptIds shafts) {
		this.shafts = shafts;
	}

	public static Excluded of(Set<Long> enteredAt) {
		return new Excluded(KeptIds.none(KEY).with(enteredAt));
	}

	public boolean has(JournalEntry entry) {
		return shafts.has(entry.enteredAt());
	}

	public boolean isEmpty() {
		return shafts.isEmpty();
	}

	public Set<Long> shafts() {
		return shafts.ids();
	}

	public static boolean canExclude(JournalEntry entry) {
		return entry != null && entry.exit() != null;
	}

	public Excluded toggle(JournalEntry entry) {
		if (!canExclude(entry)) return this;
		return new Excluded(shafts.toggle(entry.enteredAt()));
	}

	public static Excluded fromJson(String text) {
		KeptIds read = KeptIds.fromJson(KEY, text);
		return read == null ? NONE : new Excluded(read);
	}

	public String toJson() {
		return shafts.toJson();
	}
}
