package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.util.TextLimit;

public final class SessionBook {
	public static final String FILE = "sessions.json";
	public static final int MAX_NAME = 32;
	public static final int MAX_NOTE = 500;
	public static final String DEFAULT_COLOR = "f";
	public static final SessionBook NONE = new SessionBook(Map.of(), List.of(), new JsonObject());

	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	// field names in sessions.json, old files use them
	private static final String SESSIONS = "sessions";
	private static final String GROUPS = "groups";
	private static final String NAME = "name";
	private static final String NOTE = "note";
	private static final String ENDED = "ended";
	private static final String COLOR = "color";

	public record Group(String name, String note, String color, List<Long> sessions, JsonObject rest) {
		public boolean has(long sessionId) {
			return sessions.contains(sessionId);
		}

		private Group without(Set<Long> ids) {
			return new Group(name, note, color, sessions.stream().filter(id -> !ids.contains(id)).toList(), rest);
		}
	}

	private record Info(String name, String note, Long ended, JsonObject rest) {
		static final Info NONE = new Info(null, null, null, new JsonObject());

		boolean isEmpty() {
			return name == null && note == null && ended == null && rest.isEmpty();
		}
	}

	private final Map<Long, Info> sessions;
	private final List<Group> groups;
	// fields this version doesn't know, written back so they aren't lost
	private final JsonObject rest;
	private final Map<Long, Long> ends;

	private SessionBook(Map<Long, Info> sessions, List<Group> groups, JsonObject rest) {
		this.sessions = sessions;
		this.groups = groups;
		this.rest = rest;
		Map<Long, Long> ended = new HashMap<>();
		sessions.forEach((id, info) -> {
			if (info.ended() != null) ended.put(id, info.ended());
		});
		this.ends = Map.copyOf(ended);
	}

	public boolean isEmpty() {
		return sessions.isEmpty() && groups.isEmpty();
	}

	public String name(long sessionId) {
		return info(sessionId).name();
	}

	public String note(long sessionId) {
		return info(sessionId).note();
	}

	public boolean ended(long sessionId) {
		return info(sessionId).ended() != null;
	}

	public Long endedAt(long sessionId) {
		return info(sessionId).ended();
	}

	public Map<Long, Long> ends() {
		return ends;
	}

	public Group group(long sessionId) {
		for (Group group : groups) if (group.has(sessionId)) return group;
		return null;
	}

	public List<Group> groups() {
		return groups;
	}

	public SessionBook withName(long sessionId, String name) {
		Info had = info(sessionId);
		return with(sessionId, new Info(name(name), had.note(), had.ended(), had.rest()));
	}

	public SessionBook withNote(long sessionId, String note) {
		Info had = info(sessionId);
		return with(sessionId, new Info(had.name(), note(note), had.ended(), had.rest()));
	}

	public SessionBook withEnded(long sessionId, long at) {
		Info had = info(sessionId);
		return with(sessionId, new Info(had.name(), had.note(), at, had.rest()));
	}

	public SessionBook withGroup(Collection<Long> sessionIds, String name, String color) {
		Set<Long> ids = new LinkedHashSet<>(sessionIds);
		if (ids.isEmpty()) return this;
		List<Group> now = new ArrayList<>();
		for (Group group : groups) {
			Group left = group.without(ids);
			if (!left.sessions().isEmpty()) now.add(left);
		}
		now.add(new Group(name(name), null, color(color), List.copyOf(ids), new JsonObject()));
		return new SessionBook(sessions, List.copyOf(now), rest);
	}

	public SessionBook withGroupEdit(long sessionId, String name, String note, String color) {
		Group had = group(sessionId);
		if (had == null) return this;
		List<Group> now = new ArrayList<>(groups);
		now.set(groups.indexOf(had), new Group(name(name), note(note), color(color), had.sessions(), had.rest()));
		return new SessionBook(sessions, List.copyOf(now), rest);
	}

	public SessionBook withoutGroup(long sessionId) {
		Group had = group(sessionId);
		if (had == null) return this;
		List<Group> now = new ArrayList<>(groups);
		now.remove(had);
		return new SessionBook(sessions, List.copyOf(now), rest);
	}

	private Info info(long sessionId) {
		return sessions.getOrDefault(sessionId, Info.NONE);
	}

	private SessionBook with(long sessionId, Info info) {
		Map<Long, Info> now = new LinkedHashMap<>(sessions);
		if (info.isEmpty()) now.remove(sessionId);
		else now.put(sessionId, info);
		return new SessionBook(Collections.unmodifiableMap(now), groups, rest);
	}

	public static String name(String text) {
		return clean(text, MAX_NAME, false);
	}

	static String note(String text) {
		return clean(text, MAX_NOTE, true);
	}

	static String color(String code) {
		if (code == null || code.length() != 1) return DEFAULT_COLOR;
		String lower = code.toLowerCase(Locale.ROOT);
		return HudLayout.COLOR_CODES.contains(lower) ? lower : DEFAULT_COLOR;
	}

	private static String clean(String text, int max, boolean lines) {
		if (text == null) return null;
		StringBuilder kept = new StringBuilder();
		int[] points = text.codePoints().toArray();
		for (int i = 0; i < points.length; i++) {
			int c = points[i];
			// half an emoji can't be written as UTF-8 and the whole save would fail
			if (c == '\r' || c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE) continue;
			if (c == '§') i++;
			else if (c == '\n' && lines) kept.append('\n');
			else if (Character.isISOControl(c)) kept.append(' ');
			else kept.appendCodePoint(c);
		}
		String plain = TextLimit.cut(kept.toString().strip(), max).strip();
		return plain.isEmpty() ? null : plain;
	}

	public static SessionBook fromJson(String text) {
		JsonElement parsed = JsonParser.parseString(text);
		if (parsed == null || parsed.isJsonNull()) return NONE;
		if (!parsed.isJsonObject()) throw new JsonParseException("not an object");
		JsonObject json = parsed.getAsJsonObject().deepCopy();
		JsonElement byId = json.remove(SESSIONS);
		JsonElement list = json.remove(GROUPS);
		if (byId != null && !byId.isJsonObject()) throw new JsonParseException(SESSIONS + " is not an object");
		if (list != null && !list.isJsonArray()) throw new JsonParseException(GROUPS + " is not a list");

		Map<Long, Info> sessions = new LinkedHashMap<>();
		if (byId != null) {
			for (Map.Entry<String, JsonElement> e : byId.getAsJsonObject().entrySet()) {
				Long id = id(e.getKey());
				if (id == null || !e.getValue().isJsonObject()) continue;
				JsonObject one = e.getValue().getAsJsonObject();
				Info info = new Info(name(text(one.remove(NAME))), note(text(one.remove(NOTE))), number(one.remove(ENDED)), one);
				if (!info.isEmpty()) sessions.put(id, info);
			}
		}
		List<Group> groups = new ArrayList<>();
		Set<Long> grouped = new HashSet<>();
		if (list != null) {
			for (JsonElement item : list.getAsJsonArray()) {
				if (!item.isJsonObject()) continue;
				JsonObject one = item.getAsJsonObject();
				String name = name(text(one.remove(NAME)));
				String note = note(text(one.remove(NOTE)));
				String color = color(text(one.remove(COLOR)));
				JsonElement members = one.remove(SESSIONS);
				List<Long> ids = new ArrayList<>();
				if (members != null && members.isJsonArray()) {
					for (JsonElement member : members.getAsJsonArray()) {
						Long id = number(member);
						if (id != null && grouped.add(id)) ids.add(id);
					}
				}
				if (!ids.isEmpty()) groups.add(new Group(name, note, color, List.copyOf(ids), one));
			}
		}
		return new SessionBook(Collections.unmodifiableMap(sessions), List.copyOf(groups), json);
	}

	public String toJson() {
		JsonObject json = new JsonObject();
		JsonObject byId = new JsonObject();
		sessions.forEach((id, info) -> {
			JsonObject one = new JsonObject();
			if (info.name() != null) one.addProperty(NAME, info.name());
			if (info.note() != null) one.addProperty(NOTE, info.note());
			if (info.ended() != null) one.addProperty(ENDED, info.ended());
			copy(info.rest(), one);
			byId.add(Long.toString(id), one);
		});
		json.add(SESSIONS, byId);
		JsonArray list = new JsonArray();
		for (Group group : groups) {
			JsonObject one = new JsonObject();
			if (group.name() != null) one.addProperty(NAME, group.name());
			if (group.note() != null) one.addProperty(NOTE, group.note());
			one.addProperty(COLOR, group.color());
			JsonArray members = new JsonArray();
			for (long id : group.sessions()) members.add(id);
			one.add(SESSIONS, members);
			copy(group.rest(), one);
			list.add(one);
		}
		json.add(GROUPS, list);
		copy(rest, json);
		return GSON.toJson(json);
	}

	private static void copy(JsonObject from, JsonObject to) {
		for (String key : from.keySet()) to.add(key, from.get(key).deepCopy());
	}

	private static Long id(String key) {
		try {
			return Long.parseLong(key);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static String text(JsonElement value) {
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
	}

	private static Long number(JsonElement value) {
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : null;
	}
}
