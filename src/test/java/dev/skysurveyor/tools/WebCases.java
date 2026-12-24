package dev.skysurveyor.tools;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.util.Resources;
import dev.skysurveyor.web.GearStats;
import dev.skysurveyor.web.WebGear;
import dev.skysurveyor.web.WebPage;
import dev.skysurveyor.web.WebSets;

// the answers the mod gives, for the website to check its own copy of the maths against
public final class WebCases {
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
	private static final long SEED = 20261224;
	private static final int MIXED = 250;
	private static final MathContext DIGITS = new MathContext(10);
	// low and high of what a player could type
	private static final Map<NumberId, double[]> TYPED = new EnumMap<>(Map.of(NumberId.SPAWN, new double[] {30, 400}, NumberId.NOT_MINING, new double[] {5, 90},
			NumberId.BACK_MINED, new double[] {5, 150}, NumberId.COINS_PER_SPAWN, new double[] {50_000, 5_000_000}, NumberId.EFFICIENCY, new double[] {0.3, 0.9},
			NumberId.SETUP, new double[] {10, 200}, NumberId.LAPIS_LOOT, new double[] {50_000, 500_000}, NumberId.OTHER, new double[] {10_000, 1_000_000}));

	private final Upgrades upgrades = Upgrades.defaults();
	private final WebSets sets;
	private final WebPage page;
	private final Random random = new Random(SEED);
	private final JsonArray cases = new JsonArray();

	private WebCases(WebSets sets) {
		this.sets = sets;
		page = new WebPage(upgrades, sets);
	}

	public static void main(String[] args) throws IOException {
		if (args.length != 1) {
			System.err.println("usage: webCases <file to write>");
			System.exit(2);
		}
		Path file = Path.of(args[0]);
		JsonObject out = make();
		Files.createDirectories(file.toAbsolutePath().getParent());
		Files.writeString(file, GSON.toJson(out).replace("{\"name\"", "\n{\"name\"") + "\n");
		System.out.println(out.getAsJsonArray("cases").size() + " cases in " + file);
	}

	public static WebSets sets() {
		return WebSets.parse(String.join("\n", Resources.lines("/skysurveyor/web-sets.json")));
	}

	static JsonObject make() {
		WebCases made = new WebCases(sets());
		made.everySet();
		made.onePieceAtATime();
		for (int i = 0; i < MIXED; i++) made.mixed(i);
		JsonObject out = new JsonObject();
		out.addProperty("sets_built", made.sets.built());
		out.addProperty("upgrades_built", made.upgrades.built());
		out.add("cases", made.cases);
		return out;
	}

	private void onePieceAtATime() {
		String top = sets.sets().getLast().id();
		WebGear gear = sets.gear(top);
		for (Upgrade u : upgrades.list()) {
			for (int tier = -1; tier < u.tiers().size(); tier++) {
				if (tier != gear.tier(u.id())) add(u.id() + " " + tier, top, Map.of(u.id(), tier), Map.of(), Fiesta.State.NONE, Map.of(), Map.of());
			}
		}
		add(GearStats.RELIC_GEMS + " -1", top, Map.of(GearStats.RELIC_GEMS, -1), Map.of(), Fiesta.State.NONE, Map.of(), Map.of());
		for (Upgrades.Perk perk : upgrades.perks()) add(perk.id(), top, Map.of(), Map.of(perk.id(), perk.max() / 2), Fiesta.State.NONE, Map.of(), Map.of());
	}

	private void mixed(int i) {
		String from = sets.sets().get(random.nextInt(sets.sets().size())).id();
		WebGear gear = sets.gear(from);
		// one change up to a whole other setup
		double share = Math.pow(random.nextDouble(), 2);
		Map<String, Integer> tiers = new LinkedHashMap<>();
		for (Upgrade u : upgrades.list()) {
			if (random.nextDouble() >= share) continue;
			int tier = random.nextInt(u.tiers().size() + 1) - 1;
			if (tier != gear.tier(u.id())) tiers.put(u.id(), tier);
		}
		Map<String, Integer> perks = new LinkedHashMap<>();
		for (Upgrades.Perk perk : upgrades.perks()) {
			if (random.nextDouble() < share) perks.put(perk.id(), random.nextInt(perk.max() + 1));
		}
		Map<String, Double> sold = new LinkedHashMap<>();
		sets.prices().forEach((id, price) -> {
			if (random.nextInt(3) > 0) sold.put(id, rounded(price * (0.4 + 1.2 * random.nextDouble())));
		});
		Map<NumberId, Double> typed = new EnumMap<>(NumberId.class);
		if (i % 2 == 1) {
			TYPED.forEach((id, range) -> {
				if (random.nextInt(3) == 0) typed.put(id, rounded(range[0] + random.nextDouble() * (range[1] - range[0])));
			});
		}
		Fiesta.State[] states = Fiesta.State.values();
		add("mixed " + i, from, tiers, perks, states[random.nextInt(states.length)], sold, typed);
	}

	private void everySet() {
		for (WebSets.NamedSet set : sets.sets()) {
			for (Fiesta.State state : Fiesta.State.values()) add(set.id() + " " + state, set.id(), Map.of(), Map.of(), state, Map.of(), Map.of());
		}
	}

	private void add(String name, String from, Map<String, Integer> tiers, Map<String, Integer> perks, Fiesta.State state, Map<String, Double> sold,
			Map<NumberId, Double> typed) {
		WebGear gear = sets.gear(from);
		for (Map.Entry<String, Integer> e : tiers.entrySet()) gear = gear.with(e.getKey(), e.getValue());
		for (Map.Entry<String, Integer> e : perks.entrySet()) gear = gear.withPerk(e.getKey(), e.getValue());
		JsonObject c = new JsonObject();
		c.addProperty("name", name);
		c.addProperty("from", from);
		c.add("upgrades", GSON.toJsonTree(tiers));
		c.add("perks", GSON.toJsonTree(perks));
		c.addProperty("state", state.name());
		c.add("sold", GSON.toJsonTree(sold));
		JsonObject own = new JsonObject();
		typed.forEach((id, x) -> own.addProperty(id.key(), x));
		c.add("typed", own);
		JsonObject asked = gear.json();
		for (String key : List.of("state", "sold", "typed")) asked.add(key, c.get(key));
		c.add("answer", shorter(page.answer(asked)));
		cases.add(c);
	}

	private static JsonElement shorter(JsonElement e) {
		if (e.isJsonObject()) {
			JsonObject out = new JsonObject();
			e.getAsJsonObject().entrySet().forEach(x -> out.add(x.getKey(), shorter(x.getValue())));
			return out;
		}
		if (e.isJsonArray()) {
			JsonArray out = new JsonArray();
			e.getAsJsonArray().forEach(x -> out.add(shorter(x)));
			return out;
		}
		if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return e;
		BigDecimal x = e.getAsBigDecimal().round(DIGITS).stripTrailingZeros();
		return new JsonPrimitive(x.scale() < 0 ? x.setScale(0) : x);
	}

	private static double rounded(double x) {
		return x < 10 ? Math.rint(x * 1000) / 1000 : Math.rint(x);
	}
}
