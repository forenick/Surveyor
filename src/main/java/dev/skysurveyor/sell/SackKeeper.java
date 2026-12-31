package dev.skysurveyor.sell;

import java.util.Map;
import java.util.Objects;

public final class SackKeeper {
	static final long SAVE_MS = 15_000;
	// Hypixel names the profile up to about 10 s after a world change, and not after every one
	static final long UNSURE_MS = 15_000;

	private final SackBook book;
	private SackFile saved = SackFile.NONE;
	private boolean loaded;
	private int savedChanges;
	private long savedAt;
	private volatile boolean writeFailed;
	// the counts from before a world change: what's read after it can be another profile's
	private SackBook.Saved before;
	private long changedAt;
	private long unsureUntil;

	public SackKeeper(SackBook book) {
		this.book = book;
	}

	public void load(SackFile read) {
		saved = read;
		loaded = true;
		restore(book.profile());
	}

	public void onWorldChange(long now) {
		if (book.profile() == null) return;
		if (before == null) before = book.saved();
		changedAt = now;
		unsureUntil = now + UNSURE_MS;
	}

	public void profile(String id) {
		SackBook.Saved own = before != null ? before : book.saved();
		Map<String, SackBook.Count> read = before != null ? book.readSince(changedAt) : Map.of();
		Map<String, Long> gained = before != null ? book.gainedSince(changedAt) : Map.of();
		before = null;
		String old = book.profile();
		boolean switched = book.profile(id);
		if (switched) book.seen(read, gained);
		if (switched && loaded) saved = saved.with(own);
		if (switched || old == null) restore(id);
	}

	private void restore(String profile) {
		SackBook.Saved mine = loaded ? saved.get(profile) : null;
		if (mine == null) return;
		if (book.sacks().isEmpty()) book.restore(mine);
		else book.fill(mine);
	}

	public SackFile toSave(long now, boolean force) {
		boolean retry = writeFailed;
		if (now >= unsureUntil) before = null;
		if (!loaded || book.profile() == null || before != null && !force) return null;
		if (!retry && (book.changes() == savedChanges || !force && now - savedAt < SAVE_MS)) return null;
		savedChanges = book.changes();
		SackBook.Saved mine = before != null ? before : book.saved();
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
