package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonElement;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;

// saved in config, never rename
public record LeftOut(List<Long> sessions, List<Long> shafts) {
	public static final LeftOut NONE = new LeftOut(null, null);

	public LeftOut {
		sessions = sessions == null ? List.of() : sessions.stream().distinct().toList();
		shafts = shafts == null ? List.of() : shafts.stream().distinct().toList();
	}

	public boolean isEmpty() {
		return sessions.isEmpty() && shafts.isEmpty();
	}

	public LeftOut withSession(long id) {
		return new LeftOut(plus(sessions, id), shafts);
	}

	public LeftOut withShaft(long enteredAt) {
		return new LeftOut(sessions, plus(shafts, enteredAt));
	}

	public LeftOut withoutSession(long id) {
		return new LeftOut(minus(sessions, id), shafts);
	}

	public LeftOut withoutShaft(long enteredAt) {
		return new LeftOut(sessions, minus(shafts, enteredAt));
	}

	private static List<Long> plus(List<Long> ids, long id) {
		List<Long> out = new ArrayList<>(ids);
		out.add(id);
		return out;
	}

	private static List<Long> minus(List<Long> ids, long id) {
		return ids.stream().filter(had -> had != id).toList();
	}

	public LeftOut known(List<JournalEntry> journal) {
		if (isEmpty()) return this;
		Set<Long> sessionIds = new HashSet<>();
		Set<Long> shaftIds = new HashSet<>();
		for (JournalEntry entry : journal) {
			sessionIds.add(entry.sessionId());
			shaftIds.add(entry.enteredAt());
		}
		return new LeftOut(sessions.stream().filter(sessionIds::contains).toList(), shafts.stream().filter(shaftIds::contains).toList());
	}

	List<SessionSummary> keptSessions(List<SessionSummary> all) {
		return sessions.isEmpty() ? all : all.stream().filter(session -> !sessions.contains(session.id())).toList();
	}

	List<JournalEntry> keptEntries(List<JournalEntry> all) {
		return sessions.isEmpty() ? all : all.stream().filter(entry -> !sessions.contains(entry.sessionId())).toList();
	}

	List<JournalEntry> teaching(List<JournalEntry> all) {
		List<JournalEntry> kept = keptEntries(all);
		return shafts.isEmpty() ? kept : kept.stream().filter(entry -> !shafts.contains(entry.enteredAt())).toList();
	}

	public String text() {
		List<String> parts = new ArrayList<>();
		if (!sessions.isEmpty()) parts.add(sessions.size() + (sessions.size() == 1 ? " session" : " sessions"));
		if (!shafts.isEmpty()) parts.add(shafts.size() + (shafts.size() == 1 ? " shaft" : " shafts"));
		return String.join(", ", parts) + " left out";
	}

	public static LeftOut read(JsonElement json) {
		if (json == null || !json.isJsonObject()) return NONE;
		return new LeftOut(ids(json.getAsJsonObject().get("sessions")), ids(json.getAsJsonObject().get("shafts")));
	}

	private static List<Long> ids(JsonElement json) {
		List<Long> out = new ArrayList<>();
		if (json == null || !json.isJsonArray()) return out;
		for (JsonElement id : json.getAsJsonArray()) {
			if (id.isJsonPrimitive() && id.getAsJsonPrimitive().isNumber()) out.add(id.getAsLong());
		}
		return out;
	}
}
