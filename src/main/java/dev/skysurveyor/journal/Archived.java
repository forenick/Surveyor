package dev.skysurveyor.journal;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

// sessions left out of everything but the files (archived.json), immutable so any thread reads it
// key = sessionId. ids w/o a session stay in the file
public final class Archived {
	public static final String FILE = "archived.json";
	public static final Archived NONE = new Archived(Set.of(), new JsonObject());
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	private final Set<Long> sessions;
	// unknown keys, kept on save
	private final JsonObject rest;

	private Archived(Set<Long> sessions, JsonObject rest) {
		this.sessions = sessions;
		this.rest = rest;
	}

	public static Archived of(Set<Long> ids) {
		return new Archived(Collections.unmodifiableSet(new LinkedHashSet<>(ids)), new JsonObject());
	}

	public boolean has(long sessionId) {
		return sessions.contains(sessionId);
	}

	public boolean isEmpty() {
		return sessions.isEmpty();
	}

	public Set<Long> sessions() {
		return sessions;
	}

	public Archived with(Collection<Long> ids) {
		Set<Long> now = new LinkedHashSet<>(sessions);
		now.addAll(ids);
		return new Archived(Collections.unmodifiableSet(now), rest);
	}

	public Archived without(Collection<Long> ids) {
		Set<Long> now = new LinkedHashSet<>(sessions);
		now.removeAll(ids);
		return new Archived(Collections.unmodifiableSet(now), rest);
	}

	// throws on a broken file. odd items in the list skipped
	public static Archived fromJson(String text) {
		JsonElement parsed = JsonParser.parseString(text);
		if (parsed == null || parsed.isJsonNull()) return NONE;
		if (!parsed.isJsonObject()) throw new JsonParseException("not an object");
		JsonObject json = parsed.getAsJsonObject().deepCopy();
		JsonElement list = json.remove("sessions");
		Set<Long> sessions = new LinkedHashSet<>();
		if (list != null && list.isJsonArray()) {
			for (JsonElement item : list.getAsJsonArray()) {
				if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isNumber()) sessions.add(item.getAsLong());
			}
		}
		return new Archived(Collections.unmodifiableSet(sessions), json);
	}

	public String toJson() {
		JsonObject json = new JsonObject();
		JsonArray list = new JsonArray();
		for (long at : sessions) list.add(at);
		json.add("sessions", list);
		for (String key : rest.keySet()) json.add(key, rest.get(key).deepCopy());
		return GSON.toJson(json);
	}
}
