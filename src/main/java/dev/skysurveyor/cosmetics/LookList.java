package dev.skysurveyor.cosmetics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class LookList {
	public static final LookList EMPTY = new LookList(List.of());

	// the name is the one from their last login
	public record Player(UUID uuid, String name, Look look) {
	}

	private final Map<UUID, Player> players = new HashMap<>();
	private final Map<String, UUID> names = new HashMap<>();

	public LookList(List<Player> list) {
		for (Player player : list) {
			players.put(player.uuid(), player);
			if (player.name() != null) names.put(player.name().toLowerCase(Locale.ROOT), player.uuid());
		}
	}

	static LookList parse(String json) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		List<Player> players = new ArrayList<>();
		for (JsonElement element : root.getAsJsonArray("looks")) {
			try {
				JsonObject player = element.getAsJsonObject();
				Look look = Look.parse(player.getAsJsonObject("look"));
				JsonElement name = player.get("name");
				if (!look.equals(Look.NONE)) players.add(new Player(uuid(player.get("uuid").getAsString()), name == null ? null : name.getAsString(), look));
			} catch (RuntimeException e) {
				// one broken player doesn't take the others along
			}
		}
		return new LookList(players);
	}

	static UUID uuid(String hex) {
		if (!hex.matches("[0-9a-f]{32}")) throw new IllegalArgumentException("not a uuid");
		return new UUID(Long.parseUnsignedLong(hex, 0, 16, 16), Long.parseUnsignedLong(hex, 16, 32, 16));
	}

	static String hex(UUID uuid) {
		return uuid.toString().replace("-", "");
	}

	public Look look(UUID player) {
		Player known = player == null ? null : players.get(player);
		return known == null ? Look.NONE : known.look();
	}

	UUID named(String name) {
		return names.get(name.toLowerCase(Locale.ROOT));
	}

	LookList without(UUID player) {
		return new LookList(players.values().stream().filter(p -> !p.uuid().equals(player)).toList());
	}
}
