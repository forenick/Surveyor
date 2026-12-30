package dev.skysurveyor.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.settings.CalculatorSettings;

public final class CalcView {
	private CalcView() {
	}

	private static String corpses(ShaftModel.Guide guide, CalculatorSettings settings) {
		if (!settings.opensMetal()) return "lapis";
		return guide == null || guide.metal().opened() ? "all" : "all, but no key price so lapis";
	}

	public static List<String> lines(YourNumbers numbers, ShaftModel.Guide guide, CalculatorSettings settings) {
		List<String> lines = new ArrayList<>();
		lines.add("Range: " + settings.range().displayName() + ", mined shafts: " + settings.minedShafts().name().toLowerCase(java.util.Locale.ROOT)
				+ ", average spawn: " + settings.averageSpawn().name().toLowerCase(java.util.Locale.ROOT) + ", key loot: " + settings.keyLoot().name().toLowerCase(java.util.Locale.ROOT) + ", corpses: " + corpses(guide, settings)
				+ (numbers != null && numbers.fiesta() != null && numbers.fiesta().now() != null ? ", Mining Fiesta: " + numbers.fiesta().now().name().toLowerCase(java.util.Locale.ROOT) : ""));
		if (numbers == null) {
			lines.add("Not worked out yet");
			return lines;
		}
		if (numbers.spawnGem() != null) lines.add("Spawn gem: " + numbers.spawnGem());
		for (Map.Entry<NumberId, YourNumbers.Num> entry : numbers.numbers().entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
			NumberId id = entry.getKey();
			YourNumbers.Num num = entry.getValue();
			StringBuilder line = new StringBuilder(id.displayName()).append(": ").append(id.format(num.value())).append(" (").append(num.source().mark().label());
			if (num.source() != YourNumbers.Source.TRACKED && num.tracked() != null) line.append(", tracked ").append(id.format(num.tracked()));
			if (num.basis() > 0) line.append(", ").append(num.basis()).append(' ').append(num.unit());
			if (num.rejected() != null) line.append(", ").append(num.rejected().text(id));
			lines.add(line.append(')').toString());
		}
		if (numbers.level() != null) lines.add("Level against the routes: " + String.format(java.util.Locale.ROOT, "%.3f", numbers.level().value()) + " (" + numbers.level().source().mark().label() + ")");
		numbers.layouts().forEach((layout, n) -> lines.add("Layout " + layout + ": efficiency " + NumberId.EFFICIENCY.format(n.efficiency().value())
				+ " (" + n.efficiency().source().mark().label() + ", " + n.seen() + " seen"
				+ (n.efficiency().rejected() == null ? "" : ", " + n.efficiency().rejected().text(NumberId.EFFICIENCY)) + ")"));
		if (guide == null) {
			lines.add("No list yet (no prices?)");
			return lines;
		}
		lines.add("Best loop: " + Coins.format(guide.perHour(guide.leaving())) + " / h, Green shafts " + Coins.format(guide.perHour(guide.greenOnly()))
				+ " / h, skip all " + Coins.format(guide.perHour(guide.skipAll())) + " / h");
		lines.add("Freeze after " + Math.round(guide.freeze()) + " s, campfire adds " + Math.round(guide.campfire()) + " s, close call "
				+ GuideText.yellowUpTo(guide));
		for (ShaftModel.Row row : guide.rows()) {
			List<String> gains = new ArrayList<>();
			for (int lapis = guide.metal().least(); lapis < row.lapis().size(); lapis++) gains.add(lapis + ": " + Coins.signed(row.lapis().get(lapis).gain()));
			lines.add(row.gem().name() + ": mine from " + (row.mineFrom() == null ? "never" : GuideText.from(guide.metal(), row.mineFrom())) + ", gain "
					+ String.join(", ", gains) + (row.perFine() == null ? ", no price" : ""));
		}
		return lines;
	}

	public static JsonObject data(YourNumbers numbers, ShaftModel.Guide guide) {
		if (numbers == null) return null;
		JsonObject json = new JsonObject();
		if (numbers.spawnGem() != null) json.addProperty("spawnGem", numbers.spawnGem());
		JsonObject nums = new JsonObject();
		numbers.numbers().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
			YourNumbers.Num num = entry.getValue();
			JsonObject one = new JsonObject();
			put(one, "value", num.value());
			one.addProperty("source", num.source().name());
			if (num.tracked() != null) put(one, "tracked", num.tracked());
			if (num.basis() > 0) {
				one.addProperty("basis", num.basis());
				one.addProperty("unit", num.unit());
			}
			nums.add(entry.getKey().name(), one);
		});
		json.add("numbers", nums);
		if (numbers.level() != null) put(json, "level", numbers.level().value());
		JsonObject layouts = new JsonObject();
		numbers.layouts().forEach((layout, n) -> put(layouts, layout, n.efficiency().value()));
		json.add("layouts", layouts);
		if (guide == null) return json;
		put(json, "leaving", guide.perHour(guide.leaving()));
		put(json, "greenOnly", guide.perHour(guide.greenOnly()));
		put(json, "skipAll", guide.perHour(guide.skipAll()));
		put(json, "freeze", guide.freeze());
		put(json, "campfire", guide.campfire());
		JsonObject rows = new JsonObject();
		for (ShaftModel.Row row : guide.rows()) {
			JsonObject one = new JsonObject();
			if (row.mineFrom() != null) one.addProperty("mineFrom", row.mineFrom());
			JsonArray gains = new JsonArray();
			row.lapis().forEach(shaft -> gains.add(Double.isFinite(shaft.gain()) ? shaft.gain() : null));
			one.add("gains", gains);
			rows.add(row.gem().name(), one);
		}
		json.add("rows", rows);
		return json;
	}

	// gson can't write NaN
	private static void put(JsonObject json, String key, double value) {
		if (Double.isFinite(value)) json.addProperty(key, value);
	}
}
