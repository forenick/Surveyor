package dev.skysurveyor.settings;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.Layouts;
import dev.skysurveyor.calc.NumberId;

// "calculator" in config.json, keys never rename
// gems_per_block, other + coins_per_spawn = no cole, _cole + _flask since 0.27.0-alpha.4
// efficiency = every layout, efficiency_<LAYOUT> = that one. route_<LAYOUT> = own blocks on its route, 0 = no limit
public record CalculatorSettings(Map<String, Double> typed, KeyLoot keyLoot) {
	// wiki table, nick 11-25 (research/16)
	public static final CalculatorSettings DEFAULTS = new CalculatorSettings(Map.of(), KeyLoot.WIKI);

	public enum KeyLoot {
		@SerializedName("wiki")
		WIKI,
		@SerializedName("own")
		OWN,
		@SerializedName("pristine_only")
		PRISTINE_ONLY
	}

	public CalculatorSettings {
		// keeps the file's order, copyOf shuffles it every launch
		typed = Collections.unmodifiableMap(new LinkedHashMap<>(typed));
		if (keyLoot == null) keyLoot = KeyLoot.WIKI;
	}

	// null = default, bad number skipped
	static CalculatorSettings read(JsonElement json) {
		if (!json.isJsonObject()) return null;
		JsonElement typed = json.getAsJsonObject().get("typed");
		Map<String, Double> values = new LinkedHashMap<>();
		if (typed != null && typed.isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : typed.getAsJsonObject().entrySet()) {
				JsonElement value = e.getValue();
				// 0 ticks would divide by 0. unknown keys kept
				NumberId id = Fiesta.idOf(e.getKey());
				// efficiency_PERI_2, per layout since 0.27.0-alpha.14
				if (id == null && Layouts.layoutOf(e.getKey()) != null) id = NumberId.EFFICIENCY;
				// route_CITR_1, per layout since 0.27.0-alpha.20
				boolean route = Layouts.isRouteKey(e.getKey());
				if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && Double.isFinite(value.getAsDouble())
						&& (route ? Layouts.validRoute(value.getAsDouble()) : id == null || id.valid(value.getAsDouble()))) {
					// crystals per bp since alpha.19, a typed new key wins
					String moved = Layouts.movedCrystalKey(e.getKey());
					if (moved != null) values.putIfAbsent(moved, value.getAsDouble());
					else values.put(e.getKey(), value.getAsDouble());
				}
			}
		}
		return new CalculatorSettings(values, keyLoot(json.getAsJsonObject().get("keyLoot")));
	}

	// a bad one throws, which would drop the typed numbers on the next save
	private static KeyLoot keyLoot(JsonElement json) {
		try {
			return ConfigFile.GSON.fromJson(json, KeyLoot.class);
		} catch (RuntimeException e) {
			return null;
		}
	}

	public CalculatorSettings withTyped(String key, Double value) {
		Map<String, Double> map = new LinkedHashMap<>(typed);
		if (value == null) map.remove(key);
		else map.put(key, value);
		return new CalculatorSettings(map, keyLoot);
	}

	public CalculatorSettings withoutTyped() {
		return new CalculatorSettings(Map.of(), keyLoot);
	}

	public CalculatorSettings withKeyLoot(KeyLoot value) {
		return new CalculatorSettings(typed, value);
	}
}
