package dev.skysurveyor.progression;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToLongFunction;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.skysurveyor.progression.Gear.Perk;

public final class GearTrees {
	public record Tree(long shaft, long outside, Map<String, Perk> perks, long top, long bottom, Map<String, Perk> singles, Bar bar) {
	}

	public record Bar(long at, Map<String, Long> free, Map<String, Long> refund) {
	}

	private final Map<String, Tree> trees = new LinkedHashMap<>();

	boolean put(String name, boolean inShaft, Map<String, Perk> shown, Map<String, Perk> shownSingles, Bar shownBar, boolean top, boolean bottom,
			long at) {
		Tree was = trees.get(name);
		Map<String, Perk> all = new LinkedHashMap<>(was == null ? Map.of() : was.perks());
		Map<String, Perk> singles = new LinkedHashMap<>(was == null ? Map.of() : was.singles());
		Bar bar = shownBar != null ? shownBar : was == null ? null : was.bar();
		boolean moved = shownBar != null && shownBar.refund().getOrDefault(HotmTree.TOKEN, 0L) == 0 && lockUnseen(all, singles, shown, shownSingles, at);
		moved |= putAll(all, shown) | putAll(singles, shownSingles);
		moved |= was == null || !sameCounts(was.bar(), bar);
		long shaft = inShaft ? at : was == null ? 0 : was.shaft();
		long outside = inShaft ? was == null ? 0 : was.outside() : at;
		long topAt = top ? at : was == null ? 0 : was.top();
		long bottomAt = bottom ? at : was == null ? 0 : was.bottom();
		trees.put(name, new Tree(shaft, outside, Collections.unmodifiableMap(all), topAt, bottomAt, Collections.unmodifiableMap(singles), bar));
		return moved;
	}

	// nothing is spent, so the half of the menu that isn't on screen is locked too
	private static boolean lockUnseen(Map<String, Perk> all, Map<String, Perk> singles, Map<String, Perk> shown, Map<String, Perk> shownSingles, long at) {
		boolean moved = false;
		for (HotmTree.Perk p : HotmTree.defaults().perks()) {
			if (p.kind() == HotmTree.Kind.CORE || shown.containsKey(p.name()) || shownSingles.containsKey(p.name())) continue;
			moved |= putAll(p.max() == 1 ? singles : all, Map.of(p.name(), new Perk(at, 0, p.max(), false, 0)));
		}
		return moved;
	}

	private static boolean putAll(Map<String, Perk> all, Map<String, Perk> shown) {
		boolean moved = false;
		for (Map.Entry<String, Perk> e : shown.entrySet()) {
			Perk old = all.put(e.getKey(), e.getValue());
			// an expired reading counts as not read, so reading the same again is news
			if (old == null || !Gear.samePerk(old, e.getValue()) || !Gear.fresh(old.at(), e.getValue().at())) moved = true;
		}
		return moved;
	}

	private static boolean sameCounts(Bar a, Bar b) {
		if (a == null || b == null) return a == b;
		return a.free().equals(b.free()) && a.refund().equals(b.refund());
	}

	Map<String, Tree> all() {
		return Collections.unmodifiableMap(trees);
	}

	// shaft and tunnels: the trees of the loadouts for them, null when no loadout says
	Gear.Trees sides(String shaft, String tunnels, long now) {
		if (shaft == null) shaft = newest(Tree::shaft, null, now);
		if (tunnels == null) tunnels = newest(Tree::outside, shaft, now);
		if (shaft == null) shaft = tunnels;
		if (tunnels == null) tunnels = shaft;
		if (shaft == null) return Gear.Trees.NONE;
		Map<String, Map<String, Perk>> perks = new LinkedHashMap<>();
		for (String name : new String[] {shaft, tunnels}) perks.put(name, Collections.unmodifiableMap(Gear.fresh(trees.get(name).perks(), now)));
		return new Gear.Trees(shaft, tunnels, Collections.unmodifiableMap(perks));
	}

	private String newest(ToLongFunction<Tree> opened, String not, long now) {
		String newest = null;
		for (Map.Entry<String, Tree> e : trees.entrySet()) {
			long at = opened.applyAsLong(e.getValue());
			if (at <= 0 || !Gear.fresh(at, now) || e.getKey().equals(not)) continue;
			if (newest == null || at > opened.applyAsLong(trees.get(newest))) newest = e.getKey();
		}
		return newest;
	}

	long[] ends(long now) {
		Tree newest = null;
		for (Tree t : trees.values()) {
			if (newest == null || Math.max(t.shaft(), t.outside()) > Math.max(newest.shaft(), newest.outside())) newest = t;
		}
		if (newest == null) return new long[] {0, 0};
		return new long[] {Gear.fresh(newest.top(), now) ? newest.top() : 0, Gear.fresh(newest.bottom(), now) ? newest.bottom() : 0};
	}

	JsonObject toJson() {
		JsonObject t = new JsonObject();
		trees.forEach((name, tree) -> {
			JsonObject o = new JsonObject();
			o.addProperty("shaft", tree.shaft());
			o.addProperty("outside", tree.outside());
			o.add("perks", Gear.perksJson(tree.perks()));
			if (tree.top() > 0) o.addProperty("top", tree.top());
			if (tree.bottom() > 0) o.addProperty("bottom", tree.bottom());
			if (!tree.singles().isEmpty()) o.add("singles", Gear.perksJson(tree.singles()));
			if (tree.bar() != null) {
				JsonObject bar = new JsonObject();
				bar.addProperty("at", tree.bar().at());
				bar.add("free", countsJson(tree.bar().free()));
				bar.add("refund", countsJson(tree.bar().refund()));
				o.add("bar", bar);
			}
			t.add(name, o);
		});
		return t;
	}

	void read(JsonObject json) {
		for (Map.Entry<String, JsonElement> e : json.entrySet()) {
			JsonObject o = e.getValue().getAsJsonObject();
			trees.put(e.getKey(), new Tree(o.get("shaft").getAsLong(), o.get("outside").getAsLong(), Collections.unmodifiableMap(Gear.perks(Gear.obj(o, "perks"))),
					o.has("top") ? o.get("top").getAsLong() : 0, o.has("bottom") ? o.get("bottom").getAsLong() : 0,
					Collections.unmodifiableMap(Gear.perks(Gear.obj(o, "singles"))), o.get("bar") instanceof JsonObject b
							? new Bar(b.get("at").getAsLong(), counts(Gear.obj(b, "free")), counts(Gear.obj(b, "refund"))) : null));
		}
	}

	private static JsonObject countsJson(Map<String, Long> counts) {
		JsonObject out = new JsonObject();
		counts.forEach(out::addProperty);
		return out;
	}

	private static Map<String, Long> counts(JsonObject o) {
		Map<String, Long> out = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> e : o.entrySet()) out.put(e.getKey(), e.getValue().getAsLong());
		return out;
	}
}
