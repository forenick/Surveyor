package dev.skysurveyor.sell;

import java.util.HashMap;
import java.util.HashSet;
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

// sacks.json: the keys and Source's names are saved, a rename loses the player's sacks
public record SackFile(String last, Map<String, Saved> profiles) {
	public static final String FILE = "sacks.json";
	public static final SackFile NONE = new SackFile(null, Map.of());
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	public SackFile with(Saved saved) {
		Map<String, Saved> all = new HashMap<>(profiles);
		all.put(saved.profile(), saved);
		return new SackFile(saved.profile(), Map.copyOf(all));
	}

	public Saved get(String profile) {
		return profile == null ? null : profiles.get(profile);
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
		return out;
	}

	public static SackFile fromJson(String text) {
		JsonObject root = JsonParser.parseString(text).getAsJsonObject();
		String last = root.has("last") ? root.get("last").getAsString() : null;
		Map<String, Saved> profiles = new HashMap<>();
		JsonObject all = root.getAsJsonObject("profiles");
		if (all != null) {
			for (Map.Entry<String, JsonElement> entry : all.entrySet()) {
				profiles.put(entry.getKey(), saved(entry.getKey(), entry.getValue().getAsJsonObject()));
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
		return new Saved(profile, Map.copyOf(sacks), Set.copyOf(gemSack), Map.copyOf(ignored), Map.copyOf(offers));
	}

	private static JsonObject object(JsonObject in, String key) {
		JsonObject out = in.getAsJsonObject(key);
		return out == null ? new JsonObject() : out;
	}
}
