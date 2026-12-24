package dev.skysurveyor.cosmetics;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class LookList {
	public static final LookList EMPTY = new LookList(Map.of());

	private final Map<UUID, Title> titles;

	public LookList(Map<UUID, Title> titles) {
		this.titles = Map.copyOf(titles);
	}

	static LookList parse(String json) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		Map<UUID, Title> titles = new HashMap<>();
		for (JsonElement element : root.getAsJsonArray("looks")) {
			try {
				JsonObject player = element.getAsJsonObject();
				JsonElement id = player.getAsJsonObject("look").get("title");
				Title title = id == null ? Title.NONE : Title.of(id.getAsString());
				if (title != Title.NONE) titles.put(uuid(player.get("uuid").getAsString()), title);
			} catch (RuntimeException e) {
				// one broken player doesn't take the others along
			}
		}
		return new LookList(titles);
	}

	static UUID uuid(String hex) {
		if (!hex.matches("[0-9a-f]{32}")) throw new IllegalArgumentException("not a uuid");
		return new UUID(Long.parseUnsignedLong(hex, 0, 16, 16), Long.parseUnsignedLong(hex, 16, 32, 16));
	}

	static String hex(UUID uuid) {
		return uuid.toString().replace("-", "");
	}

	public Title title(UUID player) {
		return player == null ? Title.NONE : titles.getOrDefault(player, Title.NONE);
	}

	LookList without(UUID player) {
		Map<UUID, Title> rest = new HashMap<>(titles);
		rest.remove(player);
		return new LookList(rest);
	}
}
