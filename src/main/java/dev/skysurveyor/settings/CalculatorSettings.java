package dev.skysurveyor.settings;

import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonElement;

// "calculator" in config.json. typed = NumberId key -> the players own value (Docs/calculator-design.md). keys never rename
public record CalculatorSettings(Map<String, Double> typed) {
	public static final CalculatorSettings DEFAULTS = new CalculatorSettings(Map.of());

	public CalculatorSettings {
		typed = Map.copyOf(typed);
	}

	// null = default. by hand, a non number is skipped, the rest still load
	static CalculatorSettings read(JsonElement json) {
		if (!json.isJsonObject()) return null;
		JsonElement typed = json.getAsJsonObject().get("typed");
		Map<String, Double> values = new LinkedHashMap<>();
		if (typed != null && typed.isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : typed.getAsJsonObject().entrySet()) {
				JsonElement value = e.getValue();
				if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && Double.isFinite(value.getAsDouble())) {
					values.put(e.getKey(), value.getAsDouble());
				}
			}
		}
		return new CalculatorSettings(values);
	}

	public CalculatorSettings withTyped(String key, Double value) {
		Map<String, Double> map = new LinkedHashMap<>(typed);
		if (value == null) map.remove(key);
		else map.put(key, value);
		return new CalculatorSettings(map);
	}

	public CalculatorSettings withoutTyped() {
		return new CalculatorSettings(Map.of());
	}
}
