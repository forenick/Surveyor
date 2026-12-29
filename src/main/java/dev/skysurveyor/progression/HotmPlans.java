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

	private final Map<String, Map<String, Integer>> plans = new LinkedHashMap<>();
	private final Map<String, Map<String, Integer>> trees = new LinkedHashMap<>();

	public Map<String, Integer> get(String tree) {
		Map<String, Integer> saved = plans.get(tree);
		return saved == null || onlyUnknown(saved) ? null : saved;
	}

	private static boolean onlyUnknown(Map<String, Integer> levels) {
		return !levels.isEmpty() && levels.keySet().stream().allMatch(name -> HotmTree.defaults().perk(name) == null);
	}

	public void put(String tree, HotmPlan plan) {
		Map<String, Integer> levels = new LinkedHashMap<>(plan.levels());
		Map<String, Integer> was = plans.get(tree);
		if (was != null) {
			was.forEach((name, level) -> {
				if (HotmTree.defaults().perk(name) == null) levels.put(name, level);
			});
		}
		plans.put(tree, Collections.unmodifiableMap(levels));
	}

	public void remove(String tree) {
		Map<String, Integer> was = plans.remove(tree);
		if (was == null) return;
		// a perk this version doesn't know stays in the file, a later one may know it again
		Map<String, Integer> unknown = new LinkedHashMap<>(was);
		unknown.keySet().removeIf(name -> HotmTree.defaults().perk(name) != null);
		if (!unknown.isEmpty()) plans.put(tree, Collections.unmodifiableMap(unknown));
	}

	public boolean follow(HotmTree table, String tree, HotmNow before, HotmNow now) {
		Map<String, Integer> saved = get(tree);
		if (saved == null) return false;
		Map<String, Integer> levels = before == null ? saved : HotmPlan.follow(saved, before, now);
		HotmPlan plan = HotmPlan.of(table, now, levels);
		if (plan.levels().equals(now.levels())) remove(tree);
		else if (levels.equals(saved)) return false;
		else put(tree, plan);
		return true;
	}

	public Map<String, Map<String, Integer>> trees() {
		return Collections.unmodifiableMap(trees);
	}

	public void putTree(String name, Map<String, Integer> levels) {
		trees.put(name, Collections.unmodifiableMap(new LinkedHashMap<>(levels)));
	}

	public void removeTree(String name) {
		trees.remove(name);
	}

	public String json() {
		JsonObject all = new JsonObject();
		plans.forEach((tree, levels) -> {
			JsonObject o = new JsonObject();
			o.add("levels", levelsJson(levels));
			all.add(tree, o);
		});
		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		root.add("plans", all);
		// only written once there are some, a file from before saved trees has to come back out the same
		if (!trees.isEmpty()) {
			JsonObject saved = new JsonObject();
			trees.forEach((name, levels) -> saved.add(name, levelsJson(levels)));
			root.add("trees", saved);
		}
		return GSON.toJson(root);
	}

	private static JsonObject levelsJson(Map<String, Integer> levels) {
		JsonObject out = new JsonObject();
		levels.forEach(out::addProperty);
		return out;
	}

	private static Map<String, Integer> levels(JsonObject from) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> level : from.entrySet()) out.put(level.getKey(), level.getValue().getAsInt());
		return Collections.unmodifiableMap(out);
	}

	public static HotmPlans fromJson(String raw) {
		HotmPlans out = new HotmPlans();
		JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
		for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("plans").entrySet()) {
			out.plans.put(e.getKey(), levels(e.getValue().getAsJsonObject().getAsJsonObject("levels")));
		}
		if (root.has("trees")) {
			for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("trees").entrySet()) out.trees.put(e.getKey(), levels(e.getValue().getAsJsonObject()));
		}
		return out;
	}
}
