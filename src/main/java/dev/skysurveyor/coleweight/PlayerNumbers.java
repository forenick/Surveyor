package dev.skysurveyor.coleweight;

import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

// what Hypixel says about a player, from our server. null = the player's API settings hide it
public record PlayerNumbers(String name, long at, Double weight, Map<String, Double> parts, Long mineshafts, Long corpses, Long vanguards, Long hotm) {
	private static final int MOST_PARTS = 100;

	static PlayerNumbers parse(String json) {
		try {
			JsonObject root = JsonParser.parseString(json).getAsJsonObject();
			String name = root.get("name").getAsString();
			if (!name.matches("\\w{1,16}")) throw new JsonParseException("not a name");
			JsonObject coleweight = object(root, "coleweight");
			Map<String, Double> parts = new HashMap<>();
			if (coleweight != null) {
				for (Map.Entry<String, JsonElement> part : coleweight.getAsJsonObject("parts").entrySet()) {
					if (part.getKey().length() <= 40 && parts.size() < MOST_PARTS) parts.put(part.getKey(), part.getValue().getAsDouble());
				}
			}
			JsonObject corpses = object(root, "corpses");
			Long all = corpses == null ? null : corpses.entrySet().stream().mapToLong(kind -> kind.getValue().getAsLong()).sum();
			return new PlayerNumbers(name, root.get("at").getAsLong(), coleweight == null ? null : coleweight.get("total").getAsDouble(), Map.copyOf(parts),
					number(root, "mineshafts"), all, corpses == null ? null : number(corpses, "vanguard"), number(root, "hotm"));
		} catch (IllegalStateException | NullPointerException | NumberFormatException | ClassCastException | UnsupportedOperationException e) {
			throw new JsonParseException("not a player", e);
		}
	}

	private static JsonObject object(JsonObject from, String name) {
		JsonElement value = from.get(name);
		return value == null || value.isJsonNull() ? null : value.getAsJsonObject();
	}

	private static Long number(JsonObject from, String name) {
		JsonElement value = from.get(name);
		return value == null || value.isJsonNull() ? null : (Long) value.getAsLong();
	}
}
