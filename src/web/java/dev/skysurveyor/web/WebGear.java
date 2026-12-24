package dev.skysurveyor.web;

import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

// tiers = upgrade id to its place in the upgrade's list, not in there = not owned
// other = something else in an upgrade's place, by the name in its replaces: another reforge
public record WebGear(Map<String, Integer> tiers, Map<String, String> other, Map<String, Integer> perks) {
	public int tier(String id) {
		return tiers.getOrDefault(id, -1);
	}

	public WebGear with(String id, int tier) {
		Map<String, Integer> next = new LinkedHashMap<>(tiers);
		if (tier < 0) next.remove(id);
		else next.put(id, tier);
		Map<String, String> left = new LinkedHashMap<>(other);
		left.remove(id);
		return new WebGear(next, left, perks);
	}

	public WebGear withPerk(String id, int level) {
		Map<String, Integer> next = new LinkedHashMap<>(perks);
		next.put(id, level);
		return new WebGear(tiers, other, next);
	}

	static WebGear read(JsonObject o) {
		Map<String, Integer> tiers = new LinkedHashMap<>();
		Map<String, String> other = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("upgrades").entrySet()) {
			JsonPrimitive value = e.getValue().getAsJsonPrimitive();
			if (value.isNumber()) tiers.put(e.getKey(), value.getAsInt());
			else other.put(e.getKey(), value.getAsString());
		}
		Map<String, Integer> perks = new LinkedHashMap<>();
		o.getAsJsonObject("perks").entrySet().forEach(e -> perks.put(e.getKey(), e.getValue().getAsInt()));
		return new WebGear(tiers, other, perks);
	}

	public JsonObject json() {
		JsonObject upgrades = new JsonObject();
		tiers.forEach(upgrades::addProperty);
		other.forEach(upgrades::addProperty);
		JsonObject levels = new JsonObject();
		perks.forEach(levels::addProperty);
		JsonObject out = new JsonObject();
		out.add("upgrades", upgrades);
		out.add("perks", levels);
		return out;
	}
}
