package dev.skysurveyor.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.Layouts;
import dev.skysurveyor.calc.LeftOut;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.StatsRange;

public record CalculatorSettings(Map<String, Double> typed, KeyLoot keyLoot, MinedShafts minedShafts, StatsRange range, String spawnGem,
		List<String> folded, AverageSpawn averageSpawn, LeftOut leftOut, Boolean legacyCells) {
	public static final CalculatorSettings DEFAULTS = new CalculatorSettings(Map.of(), KeyLoot.WIKI, MinedShafts.NEWEST_5,
			StatsRange.LAST_5_SESSIONS, null, null, AverageSpawn.AVERAGE, null, null);

	public enum KeyLoot {
		@SerializedName("wiki")
		WIKI,
		@SerializedName("own")
		OWN,
		@SerializedName("pristine_only")
		PRISTINE_ONLY,
		@SerializedName("common")
		COMMON
	}

	public enum MinedShafts {
		@SerializedName("newest_5")
		NEWEST_5(5),
		@SerializedName("newest_10")
		NEWEST_10(10),
		@SerializedName("range")
		RANGE(0);

		private final int count;

		MinedShafts(int count) {
			this.count = count;
		}

		public int count() {
			return count;
		}
	}

	public enum AverageSpawn {
		@SerializedName("average")
		AVERAGE("Average"),
		@SerializedName("middle")
		MIDDLE("Middle");

		private final String displayName;

		AverageSpawn(String displayName) {
			this.displayName = displayName;
		}

		public String displayName() {
			return displayName;
		}
	}

	public CalculatorSettings {
		// keeps file order, not copyOf
		typed = Collections.unmodifiableMap(new LinkedHashMap<>(typed));
		if (keyLoot == null) keyLoot = KeyLoot.WIKI;
		if (minedShafts == null) minedShafts = MinedShafts.NEWEST_5;
		if (range == null) range = StatsRange.LAST_5_SESSIONS;
		// null so gson leaves it out
		folded = folded == null || folded.isEmpty() ? null : List.copyOf(folded);
		if (averageSpawn == null) averageSpawn = AverageSpawn.AVERAGE;
		if (leftOut != null && leftOut.isEmpty()) leftOut = null;
		if (!Boolean.TRUE.equals(legacyCells)) legacyCells = null;
	}

	public LeftOut leftOutOrNone() {
		return leftOut == null ? LeftOut.NONE : leftOut;
	}

	public CalculatorSettings withLeftOut(LeftOut value) {
		return new CalculatorSettings(typed, keyLoot, minedShafts, range, spawnGem, folded, averageSpawn, value, legacyCells);
	}

	public CalculatorSettings withKnown(List<JournalEntry> journal) {
		return withLeftOut(leftOutOrNone().known(journal));
	}

	static CalculatorSettings read(JsonElement json) {
		if (!json.isJsonObject()) return null;
		JsonElement typed = json.getAsJsonObject().get("typed");
		Map<String, Double> values = new LinkedHashMap<>();
		if (typed != null && typed.isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : typed.getAsJsonObject().entrySet()) {
				JsonElement value = e.getValue();
				NumberId id = Fiesta.idOf(e.getKey());
				if (id == null && Layouts.layoutOf(e.getKey()) != null) id = NumberId.EFFICIENCY;
				boolean route = Layouts.isRouteKey(e.getKey());
				if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && Double.isFinite(value.getAsDouble())
						&& (route ? Layouts.validRoute(value.getAsDouble()) : id == null || id.valid(value.getAsDouble()))) {
					String moved = Layouts.movedCrystalKey(e.getKey());
					if (moved != null) values.putIfAbsent(moved, value.getAsDouble());
					else values.put(e.getKey(), value.getAsDouble());
				}
			}
		}
		JsonElement gem = json.getAsJsonObject().get("spawnGem");
		String spawnGem = gem != null && gem.isJsonPrimitive() && gem.getAsJsonPrimitive().isString() ? gem.getAsString() : null;
		return new CalculatorSettings(values, pick(json.getAsJsonObject().get("keyLoot"), KeyLoot.class),
				pick(json.getAsJsonObject().get("minedShafts"), MinedShafts.class),
				JournalSettings.range(json.getAsJsonObject().get("range"), DEFAULTS.range), spawnGem, folded(json.getAsJsonObject().get("folded")),
				pick(json.getAsJsonObject().get("averageSpawn"), AverageSpawn.class), LeftOut.read(json.getAsJsonObject().get("leftOut")),
				pick(json.getAsJsonObject().get("legacyCells"), Boolean.class));
	}

	// titles old saves used
	private static final Map<String, String> FOLDED_TITLES = Map.of("How you play", "play", "Your gear", "gear", "Your shafts", "shafts",
			"Efficiency per layout", "layouts", "Route blocks per layout", "routes", "Past shafts", "past");

	private static List<String> folded(JsonElement json) {
		if (json == null || !json.isJsonArray()) return null;
		List<String> ids = new ArrayList<>();
		for (JsonElement e : json.getAsJsonArray()) {
			if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) continue;
			String id = FOLDED_TITLES.getOrDefault(e.getAsString(), e.getAsString());
			if (!ids.contains(id)) ids.add(id);
		}
		return ids;
	}

	// a throw here drops typed numbers
	private static <T> T pick(JsonElement json, Class<T> type) {
		try {
			return ConfigFile.GSON.fromJson(json, type);
		} catch (RuntimeException e) {
			return null;
		}
	}

	public CalculatorSettings withTyped(String key, Double value) {
		Map<String, Double> map = new LinkedHashMap<>(typed);
		if (value == null) map.remove(key);
		else map.put(key, value);
		return new CalculatorSettings(map, keyLoot, minedShafts, range, spawnGem, folded, averageSpawn, leftOut, legacyCells);
	}

	public CalculatorSettings reset() {
		Map<String, Double> kept = new LinkedHashMap<>();
		for (NumberId id : NumberId.values()) {
			if (id.place() == NumberId.Place.SETTINGS && typed.containsKey(id.key())) kept.put(id.key(), typed.get(id.key()));
		}
		return new CalculatorSettings(kept, keyLoot, minedShafts, range, null, folded, averageSpawn, null, legacyCells);
	}

	public double typedOr(NumberId id, double start) {
		Double value = typed.get(id.key());
		return value == null || !id.valid(value) ? start : value;
	}

	public CalculatorSettings withSetting(NumberId id, double value, double start) {
		return withTyped(id.key(), value == start ? null : value);
	}

	public boolean isFolded(String id) {
		return folded != null && folded.contains(id);
	}

	public CalculatorSettings withFolded(String id, boolean fold) {
		List<String> ids = folded == null ? new ArrayList<>() : new ArrayList<>(folded);
		ids.remove(id);
		if (fold) ids.add(id);
		return new CalculatorSettings(typed, keyLoot, minedShafts, range, spawnGem, ids, averageSpawn, leftOut, legacyCells);
	}

	public CalculatorSettings withKeyLoot(KeyLoot value) {
		return new CalculatorSettings(typed, value, minedShafts, range, spawnGem, folded, averageSpawn, leftOut, legacyCells);
	}

	public CalculatorSettings withMinedShafts(MinedShafts value) {
		return new CalculatorSettings(typed, keyLoot, value, range, spawnGem, folded, averageSpawn, leftOut, legacyCells);
	}

	public CalculatorSettings withSpawnGem(String value) {
		return new CalculatorSettings(typed, keyLoot, minedShafts, range, value, folded, averageSpawn, leftOut, legacyCells);
	}

	public CalculatorSettings withRange(StatsRange value) {
		return new CalculatorSettings(typed, keyLoot, minedShafts, value, spawnGem, folded, averageSpawn, leftOut, legacyCells);
	}

	public boolean legacy() {
		return Boolean.TRUE.equals(legacyCells);
	}

	public CalculatorSettings withLegacyCells(boolean value) {
		return new CalculatorSettings(typed, keyLoot, minedShafts, range, spawnGem, folded, averageSpawn, leftOut, value);
	}

	public CalculatorSettings withAverageSpawn(AverageSpawn value) {
		return new CalculatorSettings(typed, keyLoot, minedShafts, range, spawnGem, folded, value, leftOut, legacyCells);
	}
}
