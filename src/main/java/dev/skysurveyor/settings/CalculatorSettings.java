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

import static dev.skysurveyor.settings.Records.with;

public record CalculatorSettings(Map<String, Double> typed, KeyLoot keyLoot, MinedShafts minedShafts, StatsRange range, String spawnGem,
		List<String> folded, AverageSpawn averageSpawn, LeftOut leftOut, Boolean legacyCells, Boolean fractionalTicks, Boolean openMetal) {
	public static final CalculatorSettings DEFAULTS = new CalculatorSettings(Map.of(), KeyLoot.WIKI, MinedShafts.NEWEST_5,
			StatsRange.LAST_5_SESSIONS, null, null, AverageSpawn.AVERAGE, null, null, null, null);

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
		// Map.copyOf has another order on every start, this keeps the file's
		typed = Collections.unmodifiableMap(new LinkedHashMap<>(typed));
		if (keyLoot == null) keyLoot = KeyLoot.WIKI;
		if (minedShafts == null) minedShafts = MinedShafts.NEWEST_5;
		if (range == null) range = StatsRange.LAST_5_SESSIONS;
		// null, not an empty list, so gson leaves it out of the file
		folded = folded == null || folded.isEmpty() ? null : List.copyOf(folded);
		if (averageSpawn == null) averageSpawn = AverageSpawn.AVERAGE;
		if (leftOut != null && leftOut.isEmpty()) leftOut = null;
		if (!Boolean.TRUE.equals(legacyCells)) legacyCells = null;
		if (!Boolean.FALSE.equals(fractionalTicks)) fractionalTicks = null;
		if (!Boolean.TRUE.equals(openMetal)) openMetal = null;
	}

	public LeftOut leftOutOrNone() {
		return leftOut == null ? LeftOut.NONE : leftOut;
	}

	public CalculatorSettings withLeftOut(LeftOut value) {
		return with(this, "leftOut", value);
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
				pick(json.getAsJsonObject().get("legacyCells"), Boolean.class), pick(json.getAsJsonObject().get("fractionalTicks"), Boolean.class),
				pick(json.getAsJsonObject().get("openMetal"), Boolean.class));
	}

	// older versions saved the panel titles, now it's ids that never change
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

	// null for a bad value: a throw resets the section, and the next save would lose the typed numbers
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
		return with(this, "typed", map);
	}

	public CalculatorSettings reset() {
		Map<String, Double> kept = new LinkedHashMap<>();
		for (NumberId id : NumberId.values()) {
			if (id.place() == NumberId.Place.SETTINGS && typed.containsKey(id.key())) kept.put(id.key(), typed.get(id.key()));
		}
		return with(this, "typed", kept).withSpawnGem(null).withLeftOut(null);
	}

	public double typedOr(NumberId id, double start) {
		Double value = typed.get(id.key());
		return value == null || !id.valid(value) ? start : value;
	}

	// the start value isn't saved, so a better one still reaches the player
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
		return with(this, "folded", ids);
	}

	public CalculatorSettings withKeyLoot(KeyLoot value) {
		return with(this, "keyLoot", value);
	}

	public CalculatorSettings withMinedShafts(MinedShafts value) {
		return with(this, "minedShafts", value);
	}

	public CalculatorSettings withSpawnGem(String value) {
		return with(this, "spawnGem", value);
	}

	public CalculatorSettings withRange(StatsRange value) {
		return with(this, "range", value);
	}

	public boolean legacy() {
		return Boolean.TRUE.equals(legacyCells);
	}

	public CalculatorSettings withLegacyCells(boolean value) {
		return with(this, "legacyCells", value);
	}

	public boolean countsFractionalTicks() {
		return fractionalTicks == null;
	}

	public CalculatorSettings withFractionalTicks(boolean value) {
		return with(this, "fractionalTicks", value);
	}

	public boolean opensMetal() {
		return Boolean.TRUE.equals(openMetal);
	}

	public CalculatorSettings withOpenMetal(boolean value) {
		return with(this, "openMetal", value);
	}

	public CalculatorSettings withAverageSpawn(AverageSpawn value) {
		return with(this, "averageSpawn", value);
	}
}
