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
	// off until the planner was tried on Hypixel: no page, no outline, and its file is left alone
	public static final boolean ON = Boolean.getBoolean("skysurveyor.planner");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public record Saved(boolean show, Map<String, Integer> levels) {
	}

	private final Map<String, Saved> plans = new LinkedHashMap<>();
	private final Map<String, Map<String, Integer>> trees = new LinkedHashMap<>();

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
		plans.forEach((tree, saved) -> {
			JsonObject o = new JsonObject();
			o.addProperty("show", saved.show());
			o.add("levels", levelsJson(saved.levels()));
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
			JsonObject o = e.getValue().getAsJsonObject();
			out.plans.put(e.getKey(), new Saved(o.get("show").getAsBoolean(), levels(o.getAsJsonObject("levels"))));
		}
		if (root.has("trees")) {
			for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("trees").entrySet()) out.trees.put(e.getKey(), levels(e.getValue().getAsJsonObject()));
		}
		return out;
	}
}
