package dev.skysurveyor.sell;

import java.util.Objects;

public final class SackKeeper {
	static final long SAVE_MS = 15_000;

	private final SackBook book;
	private SackFile saved = SackFile.NONE;
	private boolean loaded;
	private int savedChanges;
	private long savedAt;
	private volatile boolean writeFailed;

	public SackKeeper(SackBook book) {
		this.book = book;
	}

	public void load(SackFile read) {
		saved = read;
		loaded = true;
		restore(book.profile());
		savedChanges = book.changes();
	}

	public void profile(String id) {
		SackBook.Saved before = book.saved();
		String old = book.profile();
		boolean switched = book.profile(id);
		if (switched && loaded) saved = saved.with(before);
		if (switched || old == null) restore(id);
	}

	private void restore(String profile) {
		if (!loaded || profile == null || !book.sacks().isEmpty()) return;
		SackBook.Saved mine = saved.get(profile);
		if (mine != null) book.restore(mine);
	}

	public SackFile toSave(long now, boolean force) {
		boolean retry = writeFailed;
		if (!loaded || book.profile() == null) return null;
		if (!retry && (book.changes() == savedChanges || !force && now - savedAt < SAVE_MS)) return null;
		savedChanges = book.changes();
		SackBook.Saved mine = book.saved();
		if (!retry && mine.equals(saved.get(mine.profile())) && Objects.equals(mine.profile(), saved.last())) return null;
		writeFailed = false;
		saved = saved.with(mine);
		savedAt = now;
		return saved;
	}

	public void failed() {
		writeFailed = true;
	}
}
