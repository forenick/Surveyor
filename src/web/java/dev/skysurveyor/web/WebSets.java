package dev.skysurveyor.web;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.progression.Upgrades;

public record WebSets(String built, Measured measured, List<NamedSet> sets, Map<String, Double> prices, Map<String, Double> npc, double bazaarTax) {
	public record NamedSet(String id, String name, WebGear gear) {
	}

	public record Layout(double efficiency, double route, double weight) {
	}

	// items = how many of each, by Hypixel's id: coins follow the prices of today
	public record PerState(double gemsPerBlock, double tunnelGemsPerBlock, Map<String, Double> spawnItems, Map<String, Double> otherItems) {
	}

	// one player's numbers with the gear they were measured in, every set is moved from here
	public record Measured(WebGear gear, boolean fractionalTicks, String spawnGem, Map<String, Double> spawnShare, Map<NumberId, Double> numbers, Map<Fiesta.State, PerState> states,
			Map<String, Double> lapisItems, Map<String, Layout> layouts, double coldShaft, double coldTunnel, double boostTunnel,
			Map<Double, Double> coldResistance) {
	}

	public static WebSets parse(String json) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		int format = root.get("upgrades_format").getAsInt();
		// the tiers are places in that file's lists
		if (format != Upgrades.FORMAT) throw new IllegalArgumentException("sets for upgrades format " + format + ", this reads " + Upgrades.FORMAT);
		List<NamedSet> sets = new ArrayList<>();
		for (JsonElement e : root.getAsJsonArray("sets")) {
			JsonObject o = e.getAsJsonObject();
			sets.add(new NamedSet(o.get("id").getAsString(), o.get("name").getAsString(), WebGear.read(o)));
		}
		return new WebSets(root.get("built").getAsString(), measured(root.getAsJsonObject("measured")), List.copyOf(sets),
				doubles(root.getAsJsonObject("prices")), doubles(root.getAsJsonObject("npc")), root.get("bazaar_tax").getAsDouble());
	}

	// bazaar = the highest buy order, by item. what you get for one is that after tax, or the NPC's price when that's more
	public Map<String, Double> sold(Map<String, Double> bazaar) {
		Map<String, Double> sold = new LinkedHashMap<>();
		for (String id : prices.keySet()) {
			Double order = bazaar.get(id);
			if (order != null) sold.put(id, Math.max(order * (1 - bazaarTax / 100), npc.getOrDefault(id, 0.0)));
		}
		return sold;
	}

	public WebGear gear(String id) {
		return sets.stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow().gear();
	}

	private static Measured measured(JsonObject o) {
		Map<Fiesta.State, PerState> states = new EnumMap<>(Fiesta.State.class);
		o.getAsJsonObject("states").entrySet().forEach(e -> {
			JsonObject s = e.getValue().getAsJsonObject();
			states.put(Fiesta.State.valueOf(e.getKey()), new PerState(s.get("gems_per_block").getAsDouble(), s.get("tunnel_gems_per_block").getAsDouble(),
					doubles(s.getAsJsonObject("per_spawn")),
					doubles(s.getAsJsonObject("per_minute"))));
		});
		Map<String, Layout> layouts = new LinkedHashMap<>();
		o.getAsJsonObject("layouts").entrySet().forEach(e -> {
			JsonArray a = e.getValue().getAsJsonArray();
			layouts.put(e.getKey(), new Layout(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()));
		});
		return new Measured(WebGear.read(o.getAsJsonObject("gear")), o.get("fractional_ticks").getAsBoolean(), o.get("spawn_gem").getAsString(),
				doubles(o.getAsJsonObject("spawn_share")), doubles(o.getAsJsonObject("numbers"), WebSets::number), states,
				doubles(o.getAsJsonObject("per_lapis_corpse")), layouts, o.get("cold_shaft").getAsDouble(), o.get("cold_tunnel").getAsDouble(), o.get("boost_tunnel").getAsDouble(),
				doubles(o.getAsJsonObject("cold_resistance"), Double::parseDouble));
	}

	private static NumberId number(String key) {
		NumberId id = NumberId.byKey(key);
		if (id == null) throw new IllegalArgumentException("no number " + key);
		return id;
	}

	private static Map<String, Double> doubles(JsonObject o) {
		return doubles(o, key -> key);
	}

	private static <K> Map<K, Double> doubles(JsonObject o, Function<String, K> key) {
		Map<K, Double> out = new LinkedHashMap<>();
		o.entrySet().forEach(e -> out.put(key.apply(e.getKey()), e.getValue().getAsDouble()));
		return out;
	}
}
