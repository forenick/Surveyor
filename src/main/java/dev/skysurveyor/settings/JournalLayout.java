package dev.skysurveyor.settings;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import static dev.skysurveyor.settings.Records.with;

// saved ids, never rename. what comes after "right" sits on the right side of the table
public record JournalLayout(List<String> shafts, List<String> card, List<String> sessions) {
	public static final String RIGHT = "right";
	public static final List<String> SHAFTS = List.of("number", "shaft", "time", "spawn", "inside", "corpses", "powder", "mined", "eff",
			RIGHT, "coins");
	public static final List<String> CARD = List.of("length", "shafts", "rate", "spawn", "corpses", "powder", "eff", "coleweight", "coins", "coinRate");
	public static final List<String> SESSIONS = List.of("date", "start", "length", "shafts", "spawn", "rate", "powder", "lapis", RIGHT,
			"coins", "coinRate");
	public static final JournalLayout DEFAULTS = new JournalLayout(null, null, null);

	public JournalLayout {
		shafts = kept(shafts, SHAFTS);
		card = kept(card, CARD);
		sessions = kept(sessions, SESSIONS);
	}

	private static List<String> kept(List<String> list, List<String> defaults) {
		return list == null || list.isEmpty() || list.equals(defaults) ? null : List.copyOf(list);
	}

	public List<String> shaftList() {
		return shafts == null ? SHAFTS : shafts;
	}

	public List<String> cardList() {
		return card == null ? CARD : card;
	}

	public List<String> sessionList() {
		return sessions == null ? SESSIONS : sessions;
	}

	static JournalLayout read(JsonElement json) {
		if (!json.isJsonObject()) return null;
		JsonObject layout = json.getAsJsonObject();
		return new JournalLayout(ids(layout.get("shafts")), ids(layout.get("card")), ids(layout.get("sessions")));
	}

	private static List<String> ids(JsonElement json) {
		if (json == null || !json.isJsonArray()) return null;
		List<String> ids = new ArrayList<>();
		for (JsonElement item : json.getAsJsonArray()) {
			if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) continue;
			String id = item.getAsString();
			if (!ids.contains(id)) ids.add(id);
		}
		return ids;
	}

	public JournalLayout withShafts(List<String> value) {
		return with(this, "shafts", value);
	}

	public JournalLayout withCard(List<String> value) {
		return with(this, "card", value);
	}

	public JournalLayout withSessions(List<String> value) {
		return with(this, "sessions", value);
	}
}
