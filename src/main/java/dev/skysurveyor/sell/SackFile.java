package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.sell.SackBook.Count;
import dev.skysurveyor.sell.SackBook.Saved;
import dev.skysurveyor.sell.SackBook.Source;
import dev.skysurveyor.sell.SackText.SellLine;
import dev.skysurveyor.sell.SackText.SellSacks;

// saved names, never rename
public record SackFile(String last, Map<String, Saved> profiles) {
	public static final String FILE = "sacks.json";
	public static final SackFile NONE = new SackFile(null, Map.of());
	private static final String NO_PROFILE = "";
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	public SackFile with(Saved saved) {
		Map<String, Saved> all = new HashMap<>(profiles);
		String key = key(saved.profile());
		if (!key.equals(NO_PROFILE)) all.remove(NO_PROFILE);
		all.put(key, saved);
		return new SackFile(saved.profile(), Map.copyOf(all));
	}

	public Saved lastSaved() {
		return profiles.get(key(last));
	}

	public Saved get(String profile) {
		return profiles.get(key(profile));
	}

	private static String key(String profile) {
		return profile == null ? NO_PROFILE : profile;
	}

	public String toJson() {
		JsonObject root = new JsonObject();
		if (last != null) root.addProperty("last", last);
		JsonObject all = new JsonObject();
		for (Map.Entry<String, Saved> entry : new TreeMap<>(profiles).entrySet()) all.add(entry.getKey(), profile(entry.getValue()));
		root.add("profiles", all);
		return GSON.toJson(root);
	}

	private static JsonObject profile(Saved saved) {
		JsonObject out = new JsonObject();
		JsonObject sacks = new JsonObject();
		for (Map.Entry<String, Count> entry : new TreeMap<>(saved.sacks()).entrySet()) {
			Count count = entry.getValue();
			JsonObject c = new JsonObject();
			c.addProperty("count", count.count());
			c.addProperty("atLeast", count.atLeast());
			c.addProperty("source", count.source().name());
			c.addProperty("at", count.at());
			sacks.add(entry.getKey(), c);
		}
		out.add("sacks", sacks);
		JsonArray gemSack = new JsonArray();
		for (String item : new TreeSet<>(saved.gemSack())) gemSack.add(item);
		out.add("gemSack", gemSack);
		JsonObject ignored = new JsonObject();
		for (Map.Entry<String, Boolean> entry : new TreeMap<>(saved.ignored()).entrySet()) ignored.addProperty(entry.getKey(), entry.getValue());
		out.add("ignored", ignored);
		JsonObject offers = new JsonObject();
		for (Map.Entry<String, Long> entry : new TreeMap<>(saved.offers()).entrySet()) offers.addProperty(entry.getKey(), entry.getValue());
		out.add("offers", offers);
		SellSacks lore = saved.sellSacks();
		if (lore != null) {
			JsonObject l = new JsonObject();
			JsonArray lines = new JsonArray();
			for (SellLine line : lore.lines()) {
				JsonObject one = new JsonObject();
				one.addProperty("item", line.item());
				one.addProperty("count", line.count());
				one.addProperty("coins", line.coins());
				lines.add(one);
			}
			l.add("lines", lines);
			l.addProperty("otherCount", lore.otherCount());
			l.addProperty("otherCoins", lore.otherCoins());
			l.addProperty("earn", lore.earn());
			out.add("sellSacks", l);
			out.addProperty("sellSacksAt", saved.sellSacksAt());
		}
		return out;
	}

	public static SackFile fromJson(String text) {
		JsonObject root = JsonParser.parseString(text).getAsJsonObject();
		String last = root.has("last") ? root.get("last").getAsString() : null;
		Map<String, Saved> profiles = new HashMap<>();
		JsonObject all = root.getAsJsonObject("profiles");
		if (all != null) {
			for (Map.Entry<String, JsonElement> entry : all.entrySet()) {
				String profile = entry.getKey().equals(NO_PROFILE) ? null : entry.getKey();
				profiles.put(entry.getKey(), saved(profile, entry.getValue().getAsJsonObject()));
			}
		}
		return new SackFile(last, Map.copyOf(profiles));
	}

	private static Saved saved(String profile, JsonObject in) {
		Map<String, Count> sacks = new HashMap<>();
		for (Map.Entry<String, JsonElement> entry : object(in, "sacks").entrySet()) {
			JsonObject c = entry.getValue().getAsJsonObject();
			Source source = Source.valueOf(c.get("source").getAsString());
			sacks.put(entry.getKey(), new Count(c.get("count").getAsLong(), c.get("atLeast").getAsBoolean(), source, c.get("at").getAsLong()));
		}
		Set<String> gemSack = new HashSet<>();
		if (in.has("gemSack")) for (JsonElement item : in.getAsJsonArray("gemSack")) gemSack.add(item.getAsString());
		Map<String, Boolean> ignored = new HashMap<>();
		for (Map.Entry<String, JsonElement> entry : object(in, "ignored").entrySet()) ignored.put(entry.getKey(), entry.getValue().getAsBoolean());
		Map<String, Long> offers = new HashMap<>();
		for (Map.Entry<String, JsonElement> entry : object(in, "offers").entrySet()) offers.put(entry.getKey(), entry.getValue().getAsLong());
		SellSacks lore = null;
		long loreAt = 0;
		if (in.has("sellSacks")) {
			JsonObject l = in.getAsJsonObject("sellSacks");
			List<SellLine> lines = new ArrayList<>();
			for (JsonElement e : l.getAsJsonArray("lines")) {
				JsonObject one = e.getAsJsonObject();
				lines.add(new SellLine(one.get("item").getAsString(), one.get("count").getAsLong(), one.get("coins").getAsDouble()));
			}
			lore = new SellSacks(List.copyOf(lines), l.get("otherCount").getAsLong(), l.get("otherCoins").getAsDouble(), l.get("earn").getAsDouble());
			loreAt = in.get("sellSacksAt").getAsLong();
		}
		return new Saved(profile, Map.copyOf(sacks), Set.copyOf(gemSack), Map.copyOf(ignored), Map.copyOf(offers), lore, loreAt);
	}

	private static JsonObject object(JsonObject in, String key) {
		JsonObject out = in.getAsJsonObject(key);
		return out == null ? new JsonObject() : out;
	}
}
