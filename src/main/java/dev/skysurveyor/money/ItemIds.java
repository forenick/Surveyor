package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.skysurveyor.data.SkyblockItems;
import dev.skysurveyor.detection.TextPatterns;

public final class ItemIds {
	private final Function<String, String> bundled;
	private final Map<String, String> fetched;

	public ItemIds(Function<String, String> bundled, Map<String, String> fetched) {
		this.bundled = bundled;
		this.fetched = fetched;
	}

	public static ItemIds bundled(Map<String, String> fetched) {
		SkyblockItems items = SkyblockItems.defaults();
		return new ItemIds(name -> {
			SkyblockItems.Info info = items.get(name);
			return info == null ? null : info.id();
		}, fetched);
	}

	public String id(String name) {
		String id = bundled.apply(name);
		if (id == null) id = book(name);
		return id != null ? id : fetched.get(name);
	}

	private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	public static String roman(int n) {
		return n >= 1 && n <= ROMAN.length ? ROMAN[n - 1] : Integer.toString(n);
	}

	static String book(String name) {
		Matcher m = TextPatterns.defaults().match("loot.book", name);
		if (m == null) return null;
		int level = java.util.Arrays.asList(ROMAN).indexOf(m.group("level")) + 1;
		if (level == 0) return null;
		return "ENCHANTMENT_" + m.group("enchant").toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]+", "_") + "_" + level;
	}

	public static Map<String, String> parseHypixelItems(JsonObject json) {
		Map<String, String> ids = new HashMap<>();
		Set<String> ambiguous = new HashSet<>();
		for (JsonElement element : json.getAsJsonArray("items")) {
			JsonObject item = element.getAsJsonObject();
			if (!item.has("name") || !item.has("id")) continue;
			String name = TextPatterns.strip(item.get("name").getAsString()).strip();
			// two items with one name: drop both, no price is better than the wrong one
			if (ids.putIfAbsent(name, item.get("id").getAsString()) != null) ambiguous.add(name);
		}
		ambiguous.forEach(ids::remove);
		return ids;
	}

	public static Map<String, String> parseTiers(JsonObject json) {
		return texts(json, "tier");
	}


	public static Map<String, Double> parseNpcPrices(JsonObject json) {
		Map<String, Double> prices = new HashMap<>();
		for (JsonElement element : json.getAsJsonArray("items")) {
			JsonObject item = element.getAsJsonObject();
			if (!item.has("id") || !item.has("npc_sell_price")) continue;
			double price = item.get("npc_sell_price").getAsDouble();
			if (price > 0) prices.put(item.get("id").getAsString(), price);
		}
		return prices;
	}

	public static Map<String, String> parseModels(JsonObject json) {
		return texts(json, "item_model");
	}


	private static Map<String, String> texts(JsonObject json, String key) {
		Map<String, String> out = new HashMap<>();
		for (JsonElement element : json.getAsJsonArray("items")) {
			JsonObject item = element.getAsJsonObject();
			if (item.has("id") && item.has(key)) out.put(item.get("id").getAsString(), item.get(key).getAsString());
		}
		return out;
	}

	public static Map<String, List<String>> parseSkins(JsonObject json, Set<String> keep) {
		Map<String, List<String>> skins = new HashMap<>();
		for (JsonElement element : json.getAsJsonArray("items")) {
			JsonObject item = element.getAsJsonObject();
			if (!item.has("id") || !item.has("skin") || !keep.contains(item.get("id").getAsString())) continue;
			JsonObject skin = item.getAsJsonObject("skin");
			if (!skin.has("value")) continue;
			List<String> parts = new ArrayList<>();
			parts.add(skin.get("value").getAsString());
			if (skin.has("signature")) parts.add(skin.get("signature").getAsString());
			skins.put(item.get("id").getAsString(), List.copyOf(parts));
		}
		return skins;
	}
}
