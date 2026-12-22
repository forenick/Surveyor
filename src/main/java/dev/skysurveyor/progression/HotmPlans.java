package dev.skysurveyor.progression;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class HotmPlans {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public record Saved(boolean show, Map<String, Integer> levels) {
	}

	private final Map<String, Saved> plans = new LinkedHashMap<>();

	public Saved get(String tree) {
		Saved saved = plans.get(tree);
		return saved == null || onlyUnknown(saved.levels()) ? null : saved;
	}

	private static boolean onlyUnknown(Map<String, Integer> levels) {
		return !levels.isEmpty() && levels.keySet().stream().allMatch(name -> HotmTree.defaults().perk(name) == null);
	}

	public void put(String tree, boolean show, HotmPlan plan) {
		Map<String, Integer> levels = new LinkedHashMap<>(plan.levels());
		Saved was = plans.get(tree);
		if (was != null) {
			was.levels().forEach((name, level) -> {
				if (HotmTree.defaults().perk(name) == null) levels.put(name, level);
			});
		}
		plans.put(tree, new Saved(show, Collections.unmodifiableMap(levels)));
	}

	public void remove(String tree) {
		Saved was = plans.remove(tree);
		if (was == null) return;
		// a perk this version doesn't know stays in the file, a later one may know it again
		Map<String, Integer> unknown = new LinkedHashMap<>(was.levels());
		unknown.keySet().removeIf(name -> HotmTree.defaults().perk(name) != null);
		if (!unknown.isEmpty()) plans.put(tree, new Saved(was.show(), Collections.unmodifiableMap(unknown)));
	}

	public boolean follow(HotmTree table, String tree, HotmNow before, HotmNow now) {
		Saved saved = get(tree);
		if (saved == null) return false;
		Map<String, Integer> levels = before == null ? saved.levels() : HotmPlan.follow(saved.levels(), before, now);
		HotmPlan plan = HotmPlan.of(table, now, levels);
		if (plan.levels().equals(now.levels())) remove(tree);
		else if (levels.equals(saved.levels())) return false;
		else put(tree, saved.show(), plan);
		return true;
	}

	public String json() {
		JsonObject all = new JsonObject();
		plans.forEach((tree, saved) -> {
			JsonObject levels = new JsonObject();
			saved.levels().forEach(levels::addProperty);
			JsonObject o = new JsonObject();
			o.addProperty("show", saved.show());
			o.add("levels", levels);
			all.add(tree, o);
		});
		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		root.add("plans", all);
		return GSON.toJson(root);
	}

	public static HotmPlans fromJson(String raw) {
		HotmPlans out = new HotmPlans();
		for (Map.Entry<String, JsonElement> e : JsonParser.parseString(raw).getAsJsonObject().getAsJsonObject("plans").entrySet()) {
			JsonObject o = e.getValue().getAsJsonObject();
			Map<String, Integer> levels = new LinkedHashMap<>();
			for (Map.Entry<String, JsonElement> level : o.getAsJsonObject("levels").entrySet()) levels.put(level.getKey(), level.getValue().getAsInt());
			out.plans.put(e.getKey(), new Saved(o.get("show").getAsBoolean(), Collections.unmodifiableMap(levels)));
		}
		return out;
	}
}
