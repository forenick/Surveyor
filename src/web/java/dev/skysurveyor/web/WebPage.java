package dev.skysurveyor.web;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.Verdict;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.progression.Upgrades;

// JSON in, JSON out: the page and the check cases both go through here, so the check covers what the page gets
public final class WebPage {
	private static final double SECONDS_IN_HOUR = 3600;

	private final Upgrades upgrades;
	private final WebSets sets;
	private final WebCalc calc;

	public WebPage(Upgrades upgrades, WebSets sets) {
		this.upgrades = upgrades;
		this.sets = sets;
		calc = new WebCalc(upgrades, sets);
	}

	// asked: upgrades and perks as in the sets file, state, sold (coins by item) and typed (by the number's key)
	public JsonObject answer(JsonObject asked) {
		WebGear gear = WebGear.read(asked);
		Fiesta.State state = Fiesta.State.valueOf(asked.get("state").getAsString());
		Map<String, Double> sold = new LinkedHashMap<>();
		asked.getAsJsonObject("sold").entrySet().forEach(e -> sold.put(e.getKey(), e.getValue().getAsDouble()));
		Map<NumberId, Double> typed = new EnumMap<>(NumberId.class);
		for (Map.Entry<String, JsonElement> e : asked.getAsJsonObject("typed").entrySet()) {
			NumberId id = NumberId.byKey(e.getKey());
			if (id == null) throw new IllegalArgumentException("no number " + e.getKey());
			typed.put(id, e.getValue().getAsDouble());
		}
		JsonObject out = table(calc.guide(gear, state, sold, typed));
		YourNumbers numbers = calc.numbers(gear, state, sold, typed);
		JsonObject own = new JsonObject();
		for (NumberId id : numbers.numbers().keySet()) own.addProperty(id.key(), numbers.get(id));
		out.add("numbers", own);
		out.add("gives", stats(GearStats.of(upgrades, gear)));
		return out;
	}

	// what one item gives, with everything on it
	public JsonObject gives(JsonObject asked, List<String> ids) {
		return stats(GearStats.only(upgrades, WebGear.read(asked), ids));
	}

	public JsonObject sold(JsonObject bazaar) {
		Map<String, Double> orders = new LinkedHashMap<>();
		bazaar.entrySet().forEach(e -> orders.put(e.getKey(), e.getValue().getAsDouble()));
		return stats(sets.sold(orders));
	}

	private static JsonObject stats(Map<String, Double> stats) {
		JsonObject out = new JsonObject();
		stats.forEach(out::addProperty);
		return out;
	}

	private static JsonObject table(ShaftModel.Guide g) {
		JsonObject out = new JsonObject();
		out.addProperty("green_only", g.greenOnly() * SECONDS_IN_HOUR);
		out.addProperty("skip_all", g.skipAll() * SECONDS_IN_HOUR);
		JsonObject rows = new JsonObject();
		for (ShaftModel.Row row : g.rows()) {
			// by Lapis corpses, from 0
			JsonArray gains = new JsonArray();
			JsonArray answers = new JsonArray();
			for (ShaftModel.Shaft shaft : row.lapis()) {
				gains.add(shaft.gain());
				answers.add(Verdict.State.of(shaft.gain(), g.band(shaft)).name());
			}
			JsonObject r = new JsonObject();
			r.addProperty("mine_from", row.mineFrom());
			r.add("gains", gains);
			r.add("answers", answers);
			rows.add(row.gem().code(), r);
		}
		out.add("rows", rows);
		return out;
	}
}
