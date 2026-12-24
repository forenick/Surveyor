package dev.skysurveyor.tools;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.calc.LeftOut;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.TunnelNumbers;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.data.Patches;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.web.GearStats;
import dev.skysurveyor.web.WebCalc;
import dev.skysurveyor.web.WebGear;

public final class WebSetsTool {
	static final Path FILE = Path.of("src/web/resources/skysurveyor/web-sets.json");
	private static final int MINED_SHAFTS = 10;
	private static final Set<NumberId> COINS = EnumSet.of(NumberId.COINS_PER_SPAWN, NumberId.OTHER, NumberId.LAPIS_LOOT);
	private static final Set<NumberId> NOT_SAVED = EnumSet.of(NumberId.COINS_PER_SPAWN, NumberId.OTHER, NumberId.LAPIS_LOOT, NumberId.GEMS_PER_BLOCK,
			NumberId.KEY_LOOT, NumberId.KEY_CLOSE_CALL, NumberId.CAMPFIRE, NumberId.EXTRA_ROLL, NumberId.STEP_CLOSE, NumberId.STEP_MOVES,
			NumberId.REFINED_MIND, NumberId.GLOSSY_FORTUNE);
	// small: a number can be the middle of its shafts, and at 1% another shaft became that middle
	private static final double NUDGE = 1.0001;
	// an item worth less than this share of its number isn't listed
	private static final double SMALL = 0.0003;

	private final List<JournalEntry> entries;
	private final List<MiningEntry> mining;
	private final List<BreakEntry> breaks;
	private final PriceBook book;
	private final ItemIds ids;
	private final String spawnGem;
	private final JsonObject saved;
	private final long now;

	private WebSetsTool(Path dir) throws IOException {
		entries = ProgressionDump.lines(dir.resolve("journal.jsonl"), JournalEntry.class);
		mining = ProgressionDump.lines(dir.resolve("mining.jsonl"), MiningEntry.class);
		breaks = ProgressionDump.lines(dir.resolve("breaks.jsonl"), BreakEntry.class);
		JsonObject items = ProgressionDump.json(dir.resolve("items.json"));
		// the game saves NPC prices with the item names, not with the Bazaar's
		book = PriceBook.fromJson(ProgressionDump.json(dir.resolve("prices.json"))).withNpc(PriceBook.parseBins(items.getAsJsonObject("npc")));
		ids = ItemIds.bundled(ProgressionDump.map(items, "names"));
		spawnGem = LiveSettings.fromJson(ProgressionDump.json(dir.resolve("config.json"))).calculator().spawnGem();
		saved = ProgressionDump.json(dir.resolve("progression.json"));
		now = book.bazaarAt();
	}

	public static void main(String[] args) throws IOException {
		if (args.length != 1) {
			System.err.println("usage: webSets <skysurveyor data folder>. The sets in " + FILE + " stay as they are");
			System.exit(2);
		}
		JsonObject old = ProgressionDump.json(FILE);
		JsonObject out = new WebSetsTool(Path.of(args[0])).file();
		out.add("sets", old.get("sets"));
		Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(out).replace("  ", "\t") + "\n");
	}

	private PriceRules rules(ShaftValue.Prices prices) {
		return new PriceRules(prices, settings(), ids, TextPatterns.defaults());
	}

	private static MoneySettings settings() {
		JsonObject today = new JsonObject();
		today.addProperty("sellPrice", "insta_sell_or_npc");
		today.addProperty("oldShafts", "today");
		return new Gson().fromJson(today, MoneySettings.class);
	}

	private GuideRun.Result run(Fiesta.State state, ShaftValue.Prices prices) {
		Valuation valuation = new Valuation(prices, settings(), ids);
		GuideRun.Setup setup = new GuideRun.Setup(Map.of(), KeyLoot.WIKI, StatsRange.SINCE_PATCH, MINED_SHAFTS, spawnGem, state, now,
				Patches.defaults().newest().startMillis(), AverageSpawn.AVERAGE, LeftOut.NONE, true);
		return GuideRun.run(entries, mining, breaks, setup, valuation::value, valuation::value, rules(prices));
	}

	private JsonObject file() {
		JsonObject measured = new JsonObject();
		Map<Fiesta.State, GuideRun.Result> runs = new EnumMap<>(Fiesta.State.class);
		Set<String> asked = new TreeSet<>();
		for (Fiesta.State state : Fiesta.State.values()) {
			runs.put(state, run(state, id -> {
				asked.add(id);
				return book.get(id);
			}));
		}
		YourNumbers none = runs.get(Fiesta.State.NONE).numbers();
		TunnelNumbers tunnel = runs.get(Fiesta.State.NONE).tunnel();
		measured.add("gear", gear().json());
		measured.addProperty("fractional_ticks", true);
		measured.addProperty("spawn_gem", none.spawnGem());
		measured.add("spawn_share", object(new TreeMap<>(none.spawnShare())));
		JsonObject numbers = new JsonObject();
		for (NumberId id : NumberId.values()) {
			if (!NOT_SAVED.contains(id)) numbers.addProperty(id.key(), round(none.get(id)));
		}
		measured.add("numbers", numbers);

		JsonObject states = new JsonObject();
		Set<String> priced = new TreeSet<>();
		for (GameData.Gem gem : GameData.defaults().gems()) priced.add(WebCalc.gemId(gem));
		JsonObject lapis = null;
		for (Fiesta.State state : Fiesta.State.values()) {
			GuideRun.Result run = runs.get(state);
			Map<NumberId, Map<String, Double>> items = items(state, run, asked);
			JsonObject s = new JsonObject();
			s.addProperty("gems_per_block", round(run.numbers().get(NumberId.GEMS_PER_BLOCK)));
			s.addProperty("tunnel_gems_per_block", round(run.tunnel().gemsPerBlock()));
			s.add("per_spawn", object(items.get(NumberId.COINS_PER_SPAWN)));
			s.add("per_minute", object(items.get(NumberId.OTHER)));
			states.add(state.name(), s);
			items.values().forEach(map -> priced.addAll(map.keySet()));
			if (state == Fiesta.State.NONE) lapis = object(items.get(NumberId.LAPIS_LOOT));
		}
		measured.add("states", states);
		measured.add("per_lapis_corpse", lapis);
		measured.addProperty("cold_shaft", round(tunnel.coldShaft()));
		measured.addProperty("cold_tunnel", round(tunnel.coldTunnel()));
		measured.addProperty("boost_tunnel", round(tunnel.boost()));
		JsonObject cold = new JsonObject();
		tunnel.coldRes().forEach((value, blocks) -> cold.addProperty(String.valueOf(value), blocks));
		measured.add("cold_resistance", cold);
		JsonObject layouts = new JsonObject();
		none.layouts().forEach((id, l) -> {
			JsonArray a = new JsonArray();
			for (double x : new double[] {l.efficiency().value(), l.route().value(), l.weight()}) a.add(round(x));
			layouts.add(id, a);
		});
		measured.add("layouts", layouts);

		JsonObject out = new JsonObject();
		out.addProperty("_readme", "measured and prices come out of ./gradlew webSets, the gear of the sets is written by hand. Tiers are places in upgrades-3.json");
		out.addProperty("built", Instant.ofEpochMilli(now).toString().substring(0, 10));
		out.addProperty("upgrades_format", Upgrades.FORMAT);
		out.add("measured", measured);
		PriceRules rules = rules(book::get);
		JsonObject prices = new JsonObject();
		JsonObject npc = new JsonObject();
		for (String id : priced) {
			prices.addProperty(id, round(rules.sell(id)));
			Double sells = book.get(id).npcSell();
			if (sells != null) npc.addProperty(id, sells);
		}
		out.add("prices", prices);
		out.add("npc", npc);
		out.addProperty("bazaar_tax", settings().bazaarTax());
		return out;
	}

	// these numbers are sums of items times prices: a bit more on one price shows how many of it are in there
	private Map<NumberId, Map<String, Double>> items(Fiesta.State state, GuideRun.Result run, Set<String> asked) {
		Map<NumberId, Map<String, Double>> out = new EnumMap<>(NumberId.class);
		for (NumberId id : COINS) out.put(id, new TreeMap<>());
		PriceRules rules = rules(book::get);
		for (String item : asked) {
			Double each = rules.sell(item);
			if (each == null || each <= 0) continue;
			YourNumbers nudged = run(state, id -> id.equals(item) ? nudged(book.get(id)) : book.get(id)).numbers();
			for (NumberId id : COINS) {
				double coins = (nudged.get(id) - run.numbers().get(id)) / (NUDGE - 1);
				if (Math.abs(coins) > SMALL * run.numbers().get(id)) out.get(id).put(item, coins / each);
			}
		}
		for (NumberId id : COINS) {
			double sum = 0;
			for (Map.Entry<String, Double> e : out.get(id).entrySet()) sum += e.getValue() * rules.sell(e.getKey());
			double was = run.numbers().get(id);
			System.out.printf("%-6s %-16s %12.0f coins, the items make %12.0f (%.2f%%)%n", state, id.key(), was, sum, 100 * sum / was);
			// a guess: what's too small to list adds up to far less, a coin that isn't an item's to more
			if (Math.abs(sum - was) > 0.02 * was) throw new IllegalStateException(id.key() + " isn't a sum of its items");
		}
		return out;
	}

	private static ItemPrice nudged(ItemPrice p) {
		return p == null ? null : new ItemPrice(up(p.buyOrder()), up(p.sellOffer()), up(p.lowestBin()), up(p.npcSell()));
	}

	private static Double up(Double x) {
		return x == null ? null : x * NUDGE;
	}

	private WebGear gear() {
		Upgrades all = Upgrades.defaults();
		Gear own = Gear.fromJson(saved.toString());
		WebGear gear = gear(all, own, perks(all, saved.getAsJsonObject("trees")), now);
		return own.pageSeen(Gear.ACCESSORIES, now).stream().anyMatch(seen -> fullRelic(seen.item())) ? gear.with(GearStats.RELIC_GEMS, 0) : gear;
	}

	static boolean fullRelic(Gear.Item item) {
		if (item == null || !item.id().equals("POWER_RELIC") || !item.data().has("gems")) return false;
		// a gem is saved as {quality: PERFECT} or just PERFECT
		return item.data().getAsJsonObject("gems").asMap().values().stream()
				.filter(gem -> "PERFECT".equals((gem.isJsonObject() ? gem.getAsJsonObject().get("quality") : gem).getAsString())).count() == 12;
	}

	// a player swaps trees between the tunnels and a shaft, so a perk counts when one of them has it
	static Map<String, Integer> perks(Upgrades all, JsonObject trees) {
		Map<String, Integer> levels = new HashMap<>();
		for (JsonElement tree : trees.asMap().values()) {
			tree.getAsJsonObject().getAsJsonObject("perks").entrySet().forEach(e -> {
				JsonObject perk = e.getValue().getAsJsonObject();
				// the shown level has the +1 of a held drill with a Blue Cheese omelette, the level it offers to buy doesn't
				int level = perk.has("next") ? perk.get("next").getAsInt() - 1 : perk.get("level").getAsInt();
				if (perk.get("enabled").getAsBoolean()) levels.merge(e.getKey(), level, Math::max);
			});
		}
		Map<String, Integer> perks = new TreeMap<>();
		for (Upgrades.Perk perk : all.perks()) perks.put(perk.id(), Math.min(perk.max(), levels.getOrDefault(perk.name(), 0)));
		return perks;
	}

	public static WebGear gear(Upgrades all, Gear gear, Map<String, Integer> perks, long now) {
		Map<String, Integer> tiers = new TreeMap<>();
		Map<String, String> other = new TreeMap<>();
		Owned.of(all, gear).all(Owned.Place.SHAFT, now).forEach((id, a) -> {
			if (a.state() == Owned.State.HAS) tiers.put(id, a.have().tier());
			else if (a.have().stats() != null && !all.get(id).swap()) {
				all.get(id).replaces().stream().filter(r -> r.stats(a.have().rarity()).equals(a.have().stats())).findFirst().ifPresent(r -> other.put(id, r.is()));
			}
		});
		return new WebGear(tiers, other, perks);
	}

	private static JsonObject object(Map<String, Double> map) {
		JsonObject out = new JsonObject();
		map.forEach((key, x) -> out.addProperty(key, round(x)));
		return out;
	}

	private static BigDecimal round(double x) {
		BigDecimal out = new BigDecimal(x).round(new MathContext(6)).stripTrailingZeros();
		return out.scale() < 0 ? out.setScale(0) : out;
	}
}
