package dev.skysurveyor.journal;

import java.util.Collection;
import java.util.Set;

import dev.skysurveyor.util.KeptIds;

public final class Archived {
	public static final String FILE = "archived.json";
	private static final String KEY = "sessions";
	public static final Archived NONE = new Archived(KeptIds.none(KEY));

	private final KeptIds sessions;

	private Archived(KeptIds sessions) {
		this.sessions = sessions;
	}

	public boolean has(long sessionId) {
		return sessions.has(sessionId);
	}

	public boolean isEmpty() {
		return sessions.isEmpty();
	}

	public Set<Long> sessions() {
		return sessions.ids();
	}

	public Archived with(Collection<Long> ids) {
		return new Archived(sessions.with(ids));
	}

	public Archived without(Collection<Long> ids) {
		return new Archived(sessions.without(ids));
	}

	public static Archived fromJson(String text) {
		KeptIds read = KeptIds.fromJson(KEY, text);
		return read == null ? NONE : new Archived(read);
	}

	public String toJson() {
		return sessions.toJson();
	}
}
