package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.util.Resources;

// the numbers come from data/upgrades-<FORMAT>.json, every upgrade with its source, so none go in the code
// the jar's copy is read strict so a typo fails the tests, a downloaded one loose: it can be for a later version
public final class Upgrades {
	// also in the data file's name. goes up when saved tiers move, older versions keep reading their own file
	public static final int FORMAT = 3;
	public static final Set<String> STATS = Set.of("mining_speed", "gem_speed", "mining_fortune", "gemstone_fortune", "fortune_per_cold", "pristine",
			"gemstone_spread", "cold_resistance", "cold_saved", "msb_level", "cooldown_reduction", "shaft_chance", "extra_corpse_chance");
	public static final String SHAFT = "shaft:";
	public static final String TUNNEL = "tunnel:";

	public record Part(Kind kind, String id, double count, String rarity, Integer level) {
		public enum Kind {
			BAZAAR,
			BIN,
			ITEM,
			COINS
		}

		public String key() {
			if (kind == Kind.COINS) return null;
			if (rarity == null) return id;
			return id + ";" + rarity + (level == null ? "" : ";" + level);
		}
	}

	public record Reforge(Map<String, Double> stats, Map<String, Double> recomb) {
	}

	public record Recombed(Map<String, Double> stats, List<String> covers) {
	}

	public record OwnedAs(String name, List<String> items, Map<String, Double> stats) {
	}

	public record Tier(String name, Integer level, String is, String quality, String held, List<String> items, Map<String, Double> stats,
			Map<String, Double> recomb, List<Map<String, Double>> byRarity, Map<String, Double> bare, String with, List<Part> buy, List<Part> forge,
			Map<String, Reforge> reforges, Recombed recombed, List<OwnedAs> ownedAs, String rarity, String assumed, Map<String, Integer> comesWith, int hotm) {
	}

	public record Gem(String slot, String gem, boolean universal) {
	}

	public record Pet(String type, String tier, String held, String out) {
	}

	public record On(List<String> items, Map<String, Integer> rarity, String level, String value, Gem gem, Pet pet, boolean item, String typed,
			String path, boolean second, boolean loose, String slot, String main, String without) {
		// the rarity of the item this sits on. without one in the data: 1 with a Recombobulator, -1 without
		public int rarityOn(String item, boolean recombed) {
			Integer base = rarity.get(item);
			if (base == null) return recombed ? 1 : -1;
			return recombed ? base + 1 : base;
		}
	}

	public record Replace(String name, String is, Map<String, Double> stats, List<Map<String, Double>> byRarity) {
		public Map<String, Double> stats(int rarity) {
			if (byRarity == null || rarity < 0) return stats;
			return byRarity.get(Math.min(rarity, byRarity.size() - 1));
		}
	}

	public record Upgrade(String id, String name, String group, On on, List<Tier> tiers, boolean steps, List<Part> unlock, List<String> boosts,
			List<Replace> replaces, Map<String, List<Tier>> alt, boolean swap, boolean onlyTop, List<String> assumes, List<String> requires,
			String source, List<String> partly, String note, String assumed, int added, int addedIn, Map<String, Map<String, Double>> others,
			boolean anvil) {
		public Map<String, Double> stats(int tier, int rarity) {
			Tier t = tiers.get(tier);
			return t.byRarity() == null && rarity > 0 && t.recomb() != null ? t.recomb() : at(t, rarity);
		}

		Map<String, Double> other(Map<String, Double> stats, int from, int to) {
			for (Replace r : replaces) {
				if (r.stats(from).equals(stats)) return r.stats(to);
			}
			for (List<Tier> gems : alt.values()) {
				for (Tier t : gems) {
					if (at(t, from).equals(stats)) return at(t, to);
				}
			}
			return stats;
		}

		private static Map<String, Double> at(Tier t, int rarity) {
			if (t.byRarity() == null || rarity < 0) return t.stats();
			return t.byRarity().get(Math.min(rarity, t.byRarity().size() - 1));
		}

		int tierOf(String item) {
			if (item == null) return -1;
			for (int i = 0; i < tiers.size(); i++) {
				if (tiers.get(i).items().contains(item)) return i;
			}
			return -1;
		}

		public boolean forgedUp(int from, int to) {
			if (from < 0 || from >= to) return false;
			for (int t = from + 1; t <= to; t++) {
				int below = t - 1;
				if (tiers.get(t).forge().stream().noneMatch(p -> tierOf(p.id()) == below)) return false;
			}
			return true;
		}

		public Map<String, Double> recombStats(int tier, int rarity) {
			Tier t = tiers.get(tier);
			int at = rarity < 0 && on.rarity().isEmpty() ? 0 : rarity;
			if (t.byRarity() != null) return at < 0 || at + 1 >= t.byRarity().size() ? null : t.byRarity().get(at + 1);
			return t.recomb();
		}
	}

	public record LeftOut(String id, String why) {
	}

	public record Use(String id, String name, String effect, String item, Map<String, Double> stats, double minutes, List<Part> buy, Double shop,
			String source, int makes) {
	}

	public record Perk(String id, String name, String powder, int max, Map<String, Double> stats, Map<String, Double> first, double exponent, double offset,
			String source) {
		public Map<String, Double> at(int level) {
			Map<String, Double> out = new LinkedHashMap<>();
			if (level <= 0) return out;
			stats.forEach((key, x) -> out.put(key, x * level));
			first.forEach((key, x) -> out.merge(key, x, Double::sum));
			return out;
		}

		public double cost(int level) {
			return Math.floor(Math.pow(level + offset, exponent));
		}
	}

	public record Game(double baseDrops, double pityFull, double[] boostX, double[] boostSeconds, StatMap.Context start, int boostItems) {
		public double boostX(int level) {
			return boostX[level - 1];
		}

		public double boostSeconds(int level) {
			return boostSeconds[level - 1];
		}

		public boolean hasLevel(int level) {
			return level >= 1 && level <= boostSeconds.length;
		}

		// the starting level has a Blue Cheese omelette in it, that comes off before the player's own gear counts
		public int boostLevel(double fromGear) {
			return Math.clamp(start.boostLevel() - boostItems + (int) Math.round(fromGear), 1, boostX.length);
		}
	}

	private static Upgrades defaults;
	private static volatile Upgrades current;
	private static final ThreadLocal<Boolean> LOOSE = ThreadLocal.withInitial(() -> false);

	private final String built;
	private final Game game;
	private final List<Upgrade> list;
	private final Map<String, Upgrade> byId = new LinkedHashMap<>();
	private final List<LeftOut> leftOut;
	private final List<Use> uses;
	private final List<Perk> perks;
	private final List<LeftOut> perksLeftOut;
	private final List<Rules.Rule> rules;

	private Upgrades(String built, Game game, List<Upgrade> list, List<LeftOut> leftOut, List<Use> uses, List<Perk> perks, List<LeftOut> perksLeftOut,
			List<Rules.Rule> rules) {
		this.built = built;
		this.rules = List.copyOf(rules);
		this.game = game;
		this.list = List.copyOf(list);
		this.leftOut = List.copyOf(leftOut);
		this.uses = List.copyOf(uses);
		this.perks = List.copyOf(perks);
		this.perksLeftOut = List.copyOf(perksLeftOut);
		for (Upgrade u : list) {
			if (byId.put(u.id(), u) != null) throw new IllegalArgumentException("Upgrade twice: " + u.id());
		}
	}

	public static synchronized Upgrades defaults() {
		if (defaults == null) {
			List<String> lines = Resources.lines("/skysurveyor/upgrades.json");
			if (lines == null) throw new IllegalStateException("No upgrades.json");
			defaults = parse(String.join("\n", lines));
		}
		return defaults;
	}

	// newer data can come in at any time, so get it once per calculation
	public static Upgrades current() {
		Upgrades c = current;
		return c != null ? c : defaults();
	}

	public static synchronized boolean use(Upgrades newer) {
		if (newer.built().compareTo(current().built()) <= 0) return false;
		current = newer;
		return true;
	}

	static synchronized void reset() {
		current = null;
	}

	public String built() {
		return built;
	}

	public Game game() {
		return game;
	}

	public List<Upgrade> list() {
		return list;
	}

	public Upgrade get(String id) {
		return byId.get(id);
	}

	public List<LeftOut> leftOut() {
		return leftOut;
	}

	public List<Use> uses() {
		return uses;
	}

	public List<Perk> perks() {
		return perks;
	}

	public List<LeftOut> perksLeftOut() {
		return perksLeftOut;
	}

	public List<Rules.Rule> rules() {
		return rules;
	}

	public Rules.Rule rule(String id) {
		for (Rules.Rule r : rules) {
			if (r.id().equals(id)) return r;
		}
		return null;
	}

	public static Upgrades parse(String json) {
		return read(json, true);
	}

	public static Upgrades parseLoose(String json) {
		LOOSE.set(true);
		try {
			return read(json, false);
		} finally {
			LOOSE.remove();
		}
	}

	private static Upgrades read(String json, boolean strict) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		known(root, "_readme", "format", "built", "numbers", "upgrades", "left_out", "consumables", "perks", "perks_left_out", "rules");
		int format = root.has("format") ? root.get("format").getAsInt() : FORMAT;
		if (format != FORMAT) throw new IllegalArgumentException("upgrades.json format " + format + ", this reads " + FORMAT);
		List<Rules.Rule> rules = each(root, "rules", Upgrades::rule, strict);
		Game game = game(root.getAsJsonObject("numbers"));
		List<Upgrade> list = new ArrayList<>(each(root, "upgrades", Upgrades::upgrade, strict));
		List<LeftOut> left = each(root, "left_out", o -> new LeftOut(o.get("id").getAsString(), o.get("why").getAsString()), strict);
		List<Use> uses = each(root, "consumables", Upgrades::use, strict);
		List<Perk> perks = each(root, "perks", Upgrades::perk, strict);
		List<LeftOut> perksLeft = each(root, "perks_left_out", o -> new LeftOut(o.get("id").getAsString(), o.get("why").getAsString()), strict);
		Set<String> ruleIds = new HashSet<>();
		for (Rules.Rule r : rules) ruleIds.add(r.id());
		for (Iterator<Upgrade> it = list.iterator(); it.hasNext();) {
			Upgrade u = it.next();
			String missing = null;
			for (Tier t : u.tiers()) {
				for (String key : t.stats().keySet()) {
					if (key.startsWith(Rules.LEVEL) && !ruleIds.contains(key.substring(Rules.LEVEL.length()))) missing = key;
				}
			}
			if (missing == null) continue;
			if (strict) throw new IllegalArgumentException("upgrades.json " + u.id() + ": no rule for " + missing);
			it.remove();
		}
		if (!strict && list.isEmpty()) throw new IllegalArgumentException("upgrades.json has no upgrade this jar can read");
		return new Upgrades(root.has("built") ? root.get("built").getAsString() : "", game, list, left, uses, perks, perksLeft, rules);
	}

	private static <T> List<T> each(JsonObject root, String key, Function<JsonObject, T> read, boolean strict) {
		List<T> out = new ArrayList<>();
		if (!root.has(key)) return out;
		for (JsonElement e : root.getAsJsonArray(key)) {
			try {
				out.add(read.apply(e.getAsJsonObject()));
			} catch (RuntimeException x) {
				if (strict) throw x;
			}
		}
		return out;
	}

	private static Rules.Rule rule(JsonObject o) {
		known(o, "id", "name", "of", "per", "gives", "whole", "source", "why");
		String id = o.get("id").getAsString();
		try {
			JsonArray a = o.getAsJsonArray("per");
			double[] per = new double[a.size()];
			for (int i = 0; i < per.length; i++) {
				per[i] = a.get(i).getAsDouble();
				if (!(per[i] > 0)) throw new IllegalArgumentException("per must be above 0");
			}
			if (per.length == 0) throw new IllegalArgumentException("no per");
			String of = o.get("of").getAsString();
			if (!STATS.contains(of)) throw new IllegalArgumentException("unknown stat " + of);
			Map<String, Double> gives = stats(o.getAsJsonObject("gives"));
			if (gives.isEmpty()) throw new IllegalArgumentException("gives nothing");
			return new Rules.Rule(id, o.get("name").getAsString(), of, per, gives, flag(o, "whole"), o.get("source").getAsString());
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("upgrades.json rule " + id + ": " + e.getMessage(), e);
		}
	}

	private static Perk perk(JsonObject o) {
		known(o, "id", "name", "powder", "max", "stats", "first", "cost", "source");
		String id = o.get("id").getAsString();
		try {
			JsonObject cost = o.getAsJsonObject("cost");
			known(cost, "exponent", "offset");
			String powder = o.get("powder").getAsString();
			if (!List.of("mithril", "gemstone", "glacite").contains(powder)) throw new IllegalArgumentException("unknown powder " + powder);
			return new Perk(id, o.get("name").getAsString(), powder, o.get("max").getAsInt(), stats(o.getAsJsonObject("stats")),
					o.has("first") ? stats(o.getAsJsonObject("first")) : Map.of(), cost.get("exponent").getAsDouble(), cost.get("offset").getAsDouble(),
					o.get("source").getAsString());
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("upgrades.json perk " + id + ": " + e.getMessage(), e);
		}
	}

	private static Use use(JsonObject o) {
		known(o, "id", "name", "effect", "item", "stats", "minutes", "buy", "shop", "source", "sources", "makes");
		String id = o.get("id").getAsString();
		try {
			double minutes = o.has("minutes") ? o.get("minutes").getAsDouble() : 0;
			return new Use(id, o.get("name").getAsString(), text(o, "effect"), text(o, "item"), stats(o.getAsJsonObject("stats")), minutes,
					parts(o.getAsJsonArray("buy")), o.has("shop") ? o.get("shop").getAsDouble() : null, o.get("source").getAsString(),
					o.has("makes") ? Math.max(1, o.get("makes").getAsInt()) : 1);
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("upgrades.json " + id + ": " + e.getMessage(), e);
		}
	}

	private static Game game(JsonObject numbers) {
		StatMap.Context start = StatMap.Context.START.withStart(number(numbers, "start.cold_tunnel"), number(numbers, "start.pity_block"),
				number(numbers, "start.chance"), (int) number(numbers, "start.boost_level"), number(numbers, "start.boost_gem_speed"));
		return new Game(number(numbers, "base_drops"), number(numbers, "pity_full"), numbers(numbers, "boost_x"), numbers(numbers, "boost_seconds"), start,
				(int) number(numbers, "start.boost_level_items"));
	}

	private static double number(JsonObject numbers, String key) {
		JsonObject n = numbers.getAsJsonObject(key);
		if (n == null) throw new IllegalArgumentException("upgrades.json has no number " + key);
		return n.get("value").getAsDouble();
	}

	private static double[] numbers(JsonObject numbers, String key) {
		JsonArray a = numbers.getAsJsonObject(key).getAsJsonArray("value");
		double[] out = new double[a.size()];
		for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsDouble();
		return out;
	}

	private static Upgrade upgrade(JsonObject o) {
		known(o, "id", "name", "group", "on", "tiers", "steps", "unlock", "boosts", "replaces", "alt", "swap", "only_top", "assumes", "requires", "source",
				"partly", "note", "assumed", "added", "added_in", "others", "anvil");
		String id = o.get("id").getAsString();
		try {
			List<Tier> tiers = new ArrayList<>();
			for (JsonElement e : o.getAsJsonArray("tiers")) tiers.add(tier(e.getAsJsonObject()));
			if (tiers.isEmpty()) throw new IllegalArgumentException("no tiers");
			List<Replace> replaces = new ArrayList<>();
			if (o.has("replaces")) {
				for (JsonElement e : o.getAsJsonArray("replaces")) {
					JsonObject r = e.getAsJsonObject();
					known(r, "name", "is", "stats", "by_rarity");
					List<Map<String, Double>> by = null;
					if (r.has("by_rarity")) {
						by = new ArrayList<>();
						for (JsonElement x : r.getAsJsonArray("by_rarity")) by.add(stats(x.getAsJsonObject()));
						by = List.copyOf(by);
					}
					replaces.add(new Replace(r.get("name").getAsString(), r.get("is").getAsString(), stats(r.getAsJsonObject("stats")), by));
				}
			}
			Map<String, List<Tier>> alt = new LinkedHashMap<>();
			if (o.has("alt")) {
				for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("alt").entrySet()) {
					List<Tier> gems = new ArrayList<>();
					for (JsonElement t : e.getValue().getAsJsonArray()) gems.add(tier(t.getAsJsonObject()));
					alt.put(e.getKey(), List.copyOf(gems));
				}
			}
			Map<String, Map<String, Double>> others = new LinkedHashMap<>();
			if (o.has("others")) o.getAsJsonObject("others").entrySet().forEach(e -> others.put(e.getKey(), stats(e.getValue().getAsJsonObject())));
			return new Upgrade(id, o.get("name").getAsString(), o.get("group").getAsString(), on(o.getAsJsonObject("on")), List.copyOf(tiers), flag(o, "steps"),
					parts(o.getAsJsonArray("unlock")), strings(o.getAsJsonArray("boosts")), List.copyOf(replaces), Collections.unmodifiableMap(alt), flag(o, "swap"),
					flag(o, "only_top"), strings(o.getAsJsonArray("assumes")), strings(o.getAsJsonArray("requires")), o.get("source").getAsString(),
					strings(o.getAsJsonArray("partly")), text(o, "note"), text(o, "assumed"), o.has("added") ? o.get("added").getAsInt() : 0,
					o.has("added_in") ? o.get("added_in").getAsInt() : 2,
					Collections.unmodifiableMap(others), flag(o, "anvil"));
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("upgrades.json " + id + ": " + e.getMessage(), e);
		}
	}

	private static On on(JsonObject o) {
		known(o, "items", "rarity", "level", "value", "gem", "pet", "item", "typed", "path", "second", "loose", "slot", "main", "without");
		Map<String, Integer> rarity = new LinkedHashMap<>();
		if (o.has("rarity")) o.getAsJsonObject("rarity").entrySet().forEach(e -> rarity.put(e.getKey(), e.getValue().getAsInt()));
		Gem gem = null;
		if (o.has("gem")) {
			JsonObject g = o.getAsJsonObject("gem");
			known(g, "slot", "gem", "universal");
			gem = new Gem(g.get("slot").getAsString(), text(g, "gem"), flag(g, "universal"));
		}
		Pet pet = null;
		if (o.has("pet")) {
			JsonObject p = o.getAsJsonObject("pet");
			known(p, "type", "tier", "held", "out");
			pet = new Pet(p.get("type").getAsString(), text(p, "tier"), text(p, "held"), text(p, "out"));
		}
		return new On(strings(o.getAsJsonArray("items")), Collections.unmodifiableMap(rarity), text(o, "level"), text(o, "value"), gem, pet, flag(o, "item"),
				text(o, "typed"), text(o, "path"), flag(o, "second"), flag(o, "loose"), text(o, "slot"), text(o, "main"), text(o, "without"));
	}

	private static Tier tier(JsonObject o) {
		known(o, "name", "level", "is", "quality", "held", "items", "stats", "recomb", "by_rarity", "bare", "with", "buy", "forge", "reforges", "recombed",
				"owned_as", "rarity", "assumed", "comes_with", "hotm");
		List<Map<String, Double>> byRarity = null;
		if (o.has("by_rarity")) {
			byRarity = new ArrayList<>();
			for (JsonElement e : o.getAsJsonArray("by_rarity")) byRarity.add(stats(e.getAsJsonObject()));
			byRarity = List.copyOf(byRarity);
		}
		Map<String, Reforge> reforges = new LinkedHashMap<>();
		if (o.has("reforges")) {
			for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("reforges").entrySet()) {
				JsonObject r = e.getValue().getAsJsonObject();
				known(r, "stats", "recomb");
				reforges.put(e.getKey(), new Reforge(stats(r.getAsJsonObject("stats")), r.has("recomb") ? stats(r.getAsJsonObject("recomb")) : null));
			}
		}
		Recombed recombed = null;
		if (o.has("recombed")) {
			JsonObject r = o.getAsJsonObject("recombed");
			known(r, "stats", "covers");
			recombed = new Recombed(stats(r.getAsJsonObject("stats")), strings(r.getAsJsonArray("covers")));
		}
		List<OwnedAs> ownedAs = new ArrayList<>();
		if (o.has("owned_as")) {
			for (JsonElement e : o.getAsJsonArray("owned_as")) {
				JsonObject a = e.getAsJsonObject();
				known(a, "name", "items", "stats");
				ownedAs.add(new OwnedAs(a.get("name").getAsString(), strings(a.getAsJsonArray("items")), stats(a.getAsJsonObject("stats"))));
			}
		}
		Map<String, Integer> with = new LinkedHashMap<>();
		if (o.has("comes_with")) o.getAsJsonObject("comes_with").entrySet().forEach(e -> with.put(e.getKey(), e.getValue().getAsInt()));
		Map<String, Double> stats = o.has("stats") ? stats(o.getAsJsonObject("stats")) : null;
		if (stats == null) throw new IllegalArgumentException("tier w/o stats");
		return new Tier(text(o, "name"), o.has("level") ? o.get("level").getAsInt() : null, text(o, "is"), text(o, "quality"), text(o, "held"),
				strings(o.getAsJsonArray("items")), stats, o.has("recomb") ? stats(o.getAsJsonObject("recomb")) : null, byRarity,
				o.has("bare") ? stats(o.getAsJsonObject("bare")) : null, text(o, "with"), parts(o.getAsJsonArray("buy")), parts(o.getAsJsonArray("forge")),
				Collections.unmodifiableMap(reforges), recombed, List.copyOf(ownedAs), text(o, "rarity"), text(o, "assumed"), Collections.unmodifiableMap(with),
				o.has("hotm") ? o.get("hotm").getAsInt() : 0);
	}

	private static List<Part> parts(JsonArray a) {
		List<Part> out = new ArrayList<>();
		if (a == null) return List.of();
		for (JsonElement e : a) {
			JsonObject o = e.getAsJsonObject();
			known(o, "bazaar", "bin", "item", "coins", "count", "rarity", "level");
			double count = o.has("count") ? o.get("count").getAsDouble() : 1;
			Part part;
			if (o.has("coins")) part = new Part(Part.Kind.COINS, null, o.get("coins").getAsDouble(), null, null);
			else if (o.has("bazaar")) part = new Part(Part.Kind.BAZAAR, o.get("bazaar").getAsString(), count, null, null);
			else if (o.has("bin")) part = new Part(Part.Kind.BIN, o.get("bin").getAsString(), count, text(o, "rarity"),
					o.has("level") ? o.get("level").getAsInt() : null);
			else if (o.has("item")) part = new Part(Part.Kind.ITEM, o.get("item").getAsString(), count, null, null);
			else throw new IllegalArgumentException("part w/o a kind: " + o);
			out.add(part);
		}
		return List.copyOf(out);
	}

	static Map<String, Double> stats(JsonObject o) {
		Map<String, Double> out = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> e : o.entrySet()) {
			if (!knownStat(e.getKey())) throw new IllegalArgumentException("unknown stat " + e.getKey());
			double x = e.getValue().getAsDouble();
			if (!Double.isFinite(x)) throw new IllegalArgumentException(e.getKey() + " is no number");
			out.put(e.getKey(), x);
		}
		return Collections.unmodifiableMap(out);
	}

	public static boolean knownStat(String key) {
		return key.startsWith(Rules.LEVEL) || STATS.contains(name(key));
	}

	public static String name(String key) {
		if (key.startsWith(SHAFT)) return key.substring(SHAFT.length());
		if (key.startsWith(TUNNEL)) return key.substring(TUNNEL.length());
		return key;
	}

	private static void known(JsonObject o, String... keys) {
		if (LOOSE.get()) return;
		Set<String> ok = Set.of(keys);
		for (String key : o.keySet()) {
			if (!ok.contains(key)) throw new IllegalArgumentException("unknown key " + key);
		}
	}

	private static List<String> strings(JsonArray a) {
		if (a == null) return List.of();
		List<String> out = new ArrayList<>();
		for (JsonElement e : a) out.add(e.getAsString());
		return List.copyOf(out);
	}

	private static String text(JsonObject o, String key) {
		return o.has(key) ? o.get(key).getAsString() : null;
	}

	private static boolean flag(JsonObject o, String key) {
		return o.has(key) && o.get(key).getAsBoolean();
	}
}
