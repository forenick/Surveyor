package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.progression.Upgrades.Part;
import dev.skysurveyor.progression.Upgrades.Tier;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.progression.Valued.Have;

// the progression tab's rows (design s2, s8, s10). plain java, the worker runs it
public final class ProgressionList {
	// display choice (design s10): paybacks within 15% are the same to the model
	static final double SAME = 0.15;
	private static final Set<String> GROUPS = Set.of("Armor", "Tool", "Equipment", "Accessory", "Pet", "Pet Item", "Deployable");

	private ProgressionList() {
	}

	// what the build reads. shaft + tunnels = Owned answers per upgrade id, base = whats where it goes (shaft side)
	// names: item id -> name, rarities: item id -> COMMON .. DIVINE, owned: upgrade id -> item id seen there
	// goal null = none, its row shows the goal's tier. running = effects/Consumable ids the timers run now
	// trees = hotm trees per place for the powder list, NONE = menu never read
	public record Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
			Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
			Map<String, String> owned, Goal goal, Set<String> running, Gear.Trees trees) {
		public Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
				Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
				Map<String, String> owned, Goal goal, Set<String> running) {
			this(player, all, shaft, tunnels, base, prices, names, rarities, owned, goal, running, Gear.Trees.NONE);
		}

		public Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
				Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
				Map<String, String> owned, Goal goal) {
			this(player, all, shaft, tunnels, base, prices, names, rarities, owned, goal, Set.of());
		}

		public Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
				Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
				Map<String, String> owned) {
			this(player, all, shaft, tunnels, base, prices, names, rarities, owned, null);
		}
	}

	// one item in a price. coins null = no price
	public record PricePart(String id, String name, double count, Double coins) {
		public String icon() {
			return iconOf(id);
		}

		// what the stand-in is picked by
		public String iconName() {
			return id != null && id.startsWith("ENCHANTMENT_") ? BOOK_NAME : name;
		}
	}

	// your numbers that move, formatted
	public record Change(String name, String from, String to) {
	}

	// why = the ? hover, null = no ?. sameAs = about the same payback (top row only)
	// marked = the player said it. rarity of the icons item, null = not known
	public record Row(Upgrade upgrade, int tier, String name, String where, String icon, String iconName, String rarity, Valued valued, List<PricePart> parts,
			boolean from, List<Change> changes, String why, String sameAs, boolean marked) {
		public String id() {
			return upgrade.id();
		}

		public boolean priced() {
			return valued.price() != null;
		}
	}

	// a consumable (design 8.2). valued.gain = what it adds / h, cost = price / hours it lasts, net = gain - cost
	// running = its timer runs, ur numbers have it already: gain is what it adds as it runs
	public record UseRow(Upgrades.Use use, String icon, String iconName, String rarity, Valued valued, double cost, double net, boolean running,
			List<PricePart> parts, List<Change> changes) {
		public String id() {
			return use.id();
		}

		public String name() {
			return use.name();
		}
	}

	// a fold row. tier -1 = nothing there yet
	public record Plain(Upgrade upgrade, int tier, String name, String where, String icon, String iconName, boolean marked) {
		public String id() {
			return upgrade.id();
		}
	}

	// key = the chip, stats = what it holds, point = 1 point of the first adds, coins/h
	public record Chip(String key, String name, List<String> stats, double point) {
	}

	// a by-stat row. perPoint null = no price
	public record StatRow(Row row, double points, Double perPoint, double gain) {
	}

	// leftOut = upgrade ids w/ something there the file has no stats for
	// uses = consumables, the most net / h first. perks = hotm, the most per 1M powder first. perksSeen = the menu was read
	public record Result(double now, List<Row> list, List<Row> notWorth, List<Row> noPrice, List<Plain> notSeen, List<Plain> owned,
			List<Chip> chips, List<String> leftOut, boolean prices, List<UseRow> uses, List<PowderList.PerkRow> perks, boolean perksSeen) {
		public static final Result EMPTY = new Result(0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), false, List.of(),
				List.of(), true);

		public PowderList.PerkRow perk(String id) {
			for (PowderList.PerkRow p : perks) {
				if (p.id().equals(id)) return p;
			}
			return null;
		}

		public UseRow use(String id) {
			for (UseRow u : uses) {
				if (u.id().equals(id)) return u;
			}
			return null;
		}

		// a row anywhere, null = none
		public Row row(String id) {
			for (List<Row> rows : List.of(list, notWorth, noPrice)) {
				for (Row r : rows) {
					if (r.id().equals(id)) return r;
				}
			}
			return null;
		}

		public Plain plain(String id) {
			for (List<Plain> rows : List.of(notSeen, owned)) {
				for (Plain p : rows) {
					if (p.id().equals(id)) return p;
				}
			}
			return null;
		}
	}

	// design s15 chips. per cold isnt a fortune point, so not in Fortune
	public static final List<Chip> CHIPS = List.of(new Chip("pristine", "Pristine", List.of("pristine"), 0),
			new Chip("fortune", "Fortune", List.of("mining_fortune", "gemstone_fortune"), 0),
			new Chip("speed", "Speed", List.of("mining_speed", "gem_speed"), 0),
			new Chip("cooldown", "Cooldown", List.of("cooldown_reduction"), 0),
			new Chip("cold", "Cold Resistance", List.of("cold_resistance"), 0));

	public static Result build(Input in) {
		Function<String, Have> shaftMine = id -> answer(in.shaft(), id).have();
		Function<String, Have> tunnelMine = id -> answer(in.tunnels(), id).have();
		List<Row> list = new ArrayList<>();
		List<Row> notWorth = new ArrayList<>();
		List<Row> noPrice = new ArrayList<>();
		List<Plain> notSeen = new ArrayList<>();
		List<Plain> owned = new ArrayList<>();
		List<String> leftOut = new ArrayList<>();
		for (Upgrade u : in.all().list()) {
			Owned.Answer a = answer(in.shaft(), u.id());
			boolean marked = "mark".equals(a.from());
			int last = u.tiers().size() - 1;
			if (a.state() == Owned.State.HAS) owned.add(plain(u, a.have().tier(), in, marked));
			if (a.state() == Owned.State.NOT_SEEN) {
				notSeen.add(plain(u, -1, in, false));
				continue;
			}
			if (a.state() == Owned.State.HAS && a.have().tier() >= last) continue;
			if (!marked) {
				Owned.Base base = in.base().getOrDefault(u.id(), Owned.Base.OK);
				if (base == Owned.Base.MISSING) continue;
				if (base == Owned.Base.UNKNOWN) {
					leftOut.add(u.id());
					continue;
				}
			}
			if (!required(u, in)) continue;
			int pin = in.goal() != null && in.goal().id().equals(u.id()) && in.goal().tier() > a.have().tier() ? in.goal().tier() : -1;
			Row row = row(u, a, in, shaftMine, tunnelMine, marked, pin);
			if (row == null) continue;
			if (row.valued().gain() <= 0) notWorth.add(row);
			// no item prices yet: gains only, coin-only rows too
			else if (!row.priced() || in.prices().isEmpty()) noPrice.add(row);
			else list.add(row);
		}
		// free = on top
		list.sort(Comparator.comparingDouble((Row r) -> r.valued().perMillion() == null ? Double.MAX_VALUE : r.valued().perMillion()).reversed());
		noPrice.sort(Comparator.comparingDouble((Row r) -> r.valued().gain()).reversed());
		notWorth.sort(Comparator.comparingDouble((Row r) -> r.valued().gain()).reversed());
		if (list.size() >= 2) list.set(0, same(list.get(0), list.get(1)));
		return new Result(in.player().leaving(), List.copyOf(list), List.copyOf(notWorth), List.copyOf(noPrice), List.copyOf(notSeen),
				List.copyOf(owned), chips(in.player(), list), List.copyOf(leftOut), !in.prices().isEmpty(), uses(in),
				PowderList.build(in.player(), in.all(), in.trees()), in.trees().shaft() != null);
	}

	// consumables, the most net / h first. no price = left out, a cost / h w/o one would be wrong
	// an hour = an hour of the loop: assumes u mine while it runs, the timers count on all of skyblock
	static List<UseRow> uses(Input in) {
		List<UseRow> out = new ArrayList<>();
		for (Upgrades.Use u : in.all().uses()) {
			Double price = usePrice(u, in.prices().prices());
			if (price == null || !(u.minutes() > 0)) continue;
			boolean running = u.effect() != null && in.running().contains(u.effect());
			// running: ur numbers have it, so worth = now - now w/o it, no 2nd count
			Valued v = running ? Valued.running(in.player(), u.stats(), price) : Valued.of(in.player(), u.stats(), price);
			YourNumbers now = in.player().numbers();
			List<Change> changes = running ? changes(in.player().without(u.stats()).numbers(), now) : changes(now, in.player().with(u.stats()));
			double cost = price / (u.minutes() / 60);
			String icon = u.item();
			out.add(new UseRow(u, icon, iconName(in.names(), icon, u.name()), icon == null ? null : in.rarities().apply(icon), v, cost, v.gain() - cost, running,
					useParts(u, in), changes));
		}
		out.sort(Comparator.comparingDouble(UseRow::net).reversed());
		return List.copyOf(out);
	}

	// npc price, else the parts (nick 12-14: npc ones have no market price). null = none
	public static Double usePrice(Upgrades.Use u, Map<String, Double> prices) {
		return u.shop() != null ? u.shop() : total(u.buy(), prices, Set.of());
	}

	// brewed: the parts. one item or the npc: none
	private static List<PricePart> useParts(Upgrades.Use u, Input in) {
		Map<String, Double> prices = in.prices().prices();
		Double buy = total(u.buy(), prices, Set.of());
		if (buy == null || u.shop() != null) return List.of();
		Map<String, double[]> counts = new LinkedHashMap<>();
		add(u.buy(), Set.of(), counts);
		List<PricePart> out = new ArrayList<>();
		counts.forEach((key, c) -> {
			Double each = prices.get(key);
			out.add(new PricePart(key, partName(in.names(), base(key)), c[0], each == null ? null : each * c[0]));
		});
		if (out.size() == 1 && out.getFirst().count() == 1) return List.of();
		return List.copyOf(out);
	}

	private static Owned.Answer answer(Map<String, Owned.Answer> answers, String id) {
		Owned.Answer a = answers.get(id);
		return a == null ? Owned.Answer.NOT_SEEN : a;
	}

	// a pet item w/o the pet. an id not in the file (the golem) counts as had
	private static boolean required(Upgrade u, Input in) {
		for (String id : u.requires()) {
			if (in.all().get(id) == null) continue;
			if (answer(in.shaft(), id).state() != Owned.State.HAS) return false;
		}
		return true;
	}

	// the tier w/ the most per 1M above urs. items + forged ladders go one step at a time (upgrades.json notes)
	// pin = the goal's tier, -1 = none
	private static Row row(Upgrade u, Owned.Answer a, Input in, Function<String, Have> shaftMine, Function<String, Have> tunnelMine, boolean marked,
			int pin) {
		Have have = a.have();
		int first = Math.max(0, have.tier() + 1);
		int last = u.tiers().size() - 1;
		if (!u.boosts().isEmpty()) last = Math.min(last, first);
		if (oneStep(u)) last = Math.min(last, first);
		if (pin >= first && pin < u.tiers().size()) {
			first = pin;
			last = pin;
		}
		// the lowest step w/ stats unless a priced one w/ a gain beats it
		int best = -1;
		double bestPer = 0;
		boolean won = false;
		Map<String, Double> bestStep = null;
		Double bestPrice = null;
		for (int t = first; t <= last; t++) {
			Map<String, Double> step = step(in.all(), u, t, shaftMine, tunnelMine);
			if (step.isEmpty()) continue;
			Double price = Valued.price(u, t, have, in.prices().prices());
			double per = price == null || price <= 0 ? 0 : in.player().gain(step) / price;
			boolean wins = per > 0 && (!won || per > bestPer);
			if (best >= 0 && !wins) continue;
			best = t;
			won = wins;
			bestPer = per;
			bestStep = step;
			bestPrice = price;
		}
		if (best < 0) return null;
		Valued v = Valued.of(in.player(), bestStep, bestPrice);
		Tier tier = u.tiers().get(best);
		String icon = icon(u, best);
		List<PricePart> parts = parts(u, best, have, in);
		boolean from = parts.stream().anyMatch(p -> p.id() != null && in.prices().from().contains(p.id())) || from(u, best, in.prices());
		return new Row(u, best, name(tier), where(u, name(tier)), icon, iconName(in.names(), icon, name(tier)), icon == null ? null : in.rarities().apply(icon), v, parts, from,
				changes(in.player(), bestStep), why(u, bestStep, in.player().rules()), null, marked);
	}

	private static boolean from(Upgrade u, int tier, UpgradePrices prices) {
		for (Part p : u.tiers().get(tier).buy()) {
			if (p.key() != null && prices.from().contains(p.key())) return true;
		}
		return false;
	}

	private static boolean oneStep(Upgrade u) {
		if (u.on().item() || u.on().pet() != null) return true;
		for (Tier t : u.tiers()) {
			if (!t.forge().isEmpty()) return true;
		}
		return false;
	}

	// shaft drill and tunnel drill can differ: each side from its own (design s6.2)
	static Map<String, Double> step(Upgrades all, Upgrade u, int tier, Function<String, Have> shaft, Function<String, Have> tunnels) {
		Map<String, Double> a = Valued.step(all, u, tier, shaft);
		Map<String, Double> b = Valued.step(all, u, tier, tunnels);
		if (a.equals(b)) return a;
		Map<String, Double> out = new LinkedHashMap<>();
		a.forEach((key, x) -> {
			if (key.startsWith(Upgrades.TUNNEL)) return;
			out.merge(key.startsWith(Upgrades.SHAFT) ? key : Upgrades.SHAFT + key, x, Double::sum);
		});
		b.forEach((key, x) -> {
			if (key.startsWith(Upgrades.SHAFT)) return;
			out.merge(key.startsWith(Upgrades.TUNNEL) ? key : Upgrades.TUNNEL + key, x, Double::sum);
		});
		return out;
	}

	// what a price is made of, when its more than one item. mirrors Valued.price
	static List<PricePart> parts(Upgrade u, int tier, Have have, Input in) {
		Map<String, Double> prices = in.prices().prices();
		Map<String, double[]> counts = new LinkedHashMap<>();
		if (u.steps()) {
			for (int t = Math.max(0, have.tier() + 1); t <= tier; t++) add(u.tiers().get(t).buy(), Set.of(), counts);
		} else {
			Tier target = u.tiers().get(tier);
			Set<String> mine = have.tier() >= 0 ? Set.copyOf(u.tiers().get(have.tier()).items()) : Set.of();
			Double buy = total(target.buy(), prices, Set.of());
			Double forge = target.forge().isEmpty() ? null : total(target.forge(), prices, mine);
			boolean forged = forge != null && (buy == null || forge < buy);
			add(forged ? target.forge() : target.buy(), forged ? mine : Set.of(), counts);
		}
		if (!have.unlocked()) add(u.unlock(), Set.of(), counts);
		List<PricePart> out = new ArrayList<>();
		counts.forEach((key, c) -> {
			String id = key.startsWith("$") ? null : key;
			Double each = id == null ? null : prices.get(id);
			out.add(new PricePart(id, id == null ? "Coins" : id.startsWith("ENCHANTMENT_") ? bookName(u, id) : partName(in.names(), base(id)), c[0], id == null ? (Double) c[1] : each == null ? null : each * c[0]));
		});
		if (out.size() == 1 && out.getFirst().count() == 1) return List.of();
		return List.copyOf(out);
	}

	// pets carry ;RARITY;LEVEL in their key
	private static String base(String key) {
		int semi = key.indexOf(';');
		return semi < 0 ? key : key.substring(0, semi);
	}

	// coins parts as "$", keyed apart
	private static void add(List<Part> parts, Set<String> free, Map<String, double[]> counts) {
		for (Part p : parts) {
			if (p.kind() == Part.Kind.COINS) {
				counts.computeIfAbsent("$", k -> new double[2])[1] += p.count();
				continue;
			}
			if (free.contains(p.id())) continue;
			counts.computeIfAbsent(p.key(), k -> new double[2])[0] += p.count();
		}
	}

	private static Double total(List<Part> parts, Map<String, Double> prices, Set<String> free) {
		if (parts.isEmpty()) return null;
		double sum = 0;
		for (Part p : parts) {
			if (p.kind() == Part.Kind.COINS) {
				sum += p.count();
				continue;
			}
			if (free.contains(p.id())) continue;
			Double each = prices.get(p.key());
			if (each == null) return null;
			sum += each * p.count();
		}
		return sum;
	}

	// calculator numbers that move, in NumberId order
	static List<Change> changes(Valued.Player player, Map<String, Double> step) {
		return changes(player.numbers(), player.with(step));
	}

	static List<Change> changes(YourNumbers now, YourNumbers then) {
		List<Change> out = new ArrayList<>();
		for (NumberId id : NumberId.values()) {
			if (now.num(id) == null || then.num(id) == null) continue;
			String a = id.format(now.get(id));
			String b = id.format(then.get(id));
			if (!a.equals(b)) out.add(new Change(id.displayName(), a, b));
		}
		return List.copyOf(out);
	}

	// design s10: a ? on a guess, an assumed rule or a gain that hangs on how u play
	static String why(Upgrade u, Map<String, Double> step, Rules.State rules) {
		if (u.source().equals("GUESS") || u.source().equals("MEMORY")) return "Rests on a guessed number";
		if (u.swap()) return "Assumes you swap drills";
		if (!u.partly().isEmpty()) return "Some of its stats aren't counted";
		if (Rules.guessed(step, rules)) return "Cold Resistance worked back from your Freeze after";
		return why(Rules.expand(step, rules));
	}

	static String why(Map<String, Double> step) {
		for (String key : step.keySet()) {
			if (Upgrades.name(key).equals("gemstone_spread")) return "Gemstone Spread: 1 point taken as 1% more blocks";
		}
		return null;
	}

	private static Row same(Row top, Row next) {
		Double a = top.valued().payback();
		Double b = next.valued().payback();
		if (a == null || b == null || b > a * (1 + SAME)) return top;
		return new Row(top.upgrade(), top.tier(), top.name(), top.where(), top.icon(), top.iconName(), top.rarity(), top.valued(), top.parts(), top.from(), top.changes(),
				top.why(), next.name(), top.marked());
	}

	// only stats an upgrade in the list gives (design s8)
	private static List<Chip> chips(Valued.Player player, List<Row> list) {
		List<Chip> out = new ArrayList<>();
		for (Chip chip : CHIPS) {
			boolean any = list.stream().anyMatch(r -> !byStat(r, chip).isEmpty());
			if (any) out.add(new Chip(chip.key(), chip.name(), chip.stats(), player.point(chip.stats().getFirst())));
		}
		return List.copyOf(out);
	}

	private static List<Valued.StatPart> byStat(Row r, Chip chip) {
		return r.valued().parts().stream().filter(p -> chip.stats().contains(p.stat()) && p.points() > 0).toList();
	}

	// cheapest point first, a points price = the part of the price that stat earns / points
	public static List<StatRow> byStat(List<Row> list, Chip chip) {
		List<StatRow> out = new ArrayList<>();
		for (Row r : list) {
			List<Valued.StatPart> parts = byStat(r, chip);
			if (parts.isEmpty()) continue;
			double points = parts.stream().mapToDouble(Valued.StatPart::points).sum();
			double gain = parts.stream().mapToDouble(Valued.StatPart::gain).sum();
			if (gain <= 0) continue;
			double positive = r.valued().parts().stream().mapToDouble(p -> Math.max(0, p.gain())).sum();
			Double price = r.valued().price();
			Double each = price == null || positive <= 0 ? null : price * gain / positive / points;
			out.add(new StatRow(r, points, each, gain));
		}
		out.sort(Comparator.comparing(StatRow::perPoint, Comparator.nullsLast(Comparator.naturalOrder())));
		return List.copyOf(out);
	}

	private static Plain plain(Upgrade u, int tier, Input in, boolean marked) {
		int shown = tier < 0 ? u.tiers().size() - 1 : tier;
		String seen = in.owned().get(u.id());
		String icon = tier >= 0 && seen != null ? seen : icon(u, shown);
		// wisp: "Deployable" is the group, say the item
		String name = tier >= 0 ? name(u.tiers().get(tier)) : u.name().equals(u.group()) ? name(u.tiers().get(shown)) : name(u.name());
		return new Plain(u, tier, name, where(u, name), icon, iconName(in.names(), icon, name), marked);
	}

	// "Jaded reforge" reads as Jaded (mockup v2)
	public static String name(Tier tier) {
		return name(tier.name());
	}

	static String name(String name) {
		return name.endsWith(" reforge") ? name.substring(0, name.length() - " reforge".length()) : name;
	}

	// where it goes: Drill, Divan's Helmet, Necklace
	static final String BOOK_NAME = "Enchanted Book";

	// ur ability level: the starting one w/o nicks blue cheese, plus what ur own gear adds. no ur gear = w/o it
	public static int boostLevel(Upgrades all, Map<String, Owned.Answer> shaft) {
		Upgrades.Game game = all.game();
		double own = 0;
		for (Upgrade u : all.list()) {
			Owned.Answer a = shaft.get(u.id());
			if (a == null || a.state() != Owned.State.HAS) continue;
			Have have = a.have();
			Map<String, Double> stats = have.stats() != null ? have.stats() : have.tier() >= 0 ? u.stats(have.tier(), have.rarity()) : Map.of();
			own += stats.getOrDefault("msb_level", 0.0);
		}
		int level = game.start().boostLevel() - game.boostItems() + (int) Math.round(own);
		return Math.clamp(level, 1, game.boostX().length);
	}

	// rule id -> the level ur gear gives it (a tier carries it as rule:<id>)
	public static Map<String, Integer> ruleLevels(Upgrades all, Map<String, Owned.Answer> shaft) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (Upgrade u : all.list()) {
			Owned.Answer a = shaft.get(u.id());
			if (a == null || a.state() != Owned.State.HAS) continue;
			Have have = a.have();
			Map<String, Double> stats = have.stats() != null ? have.stats() : have.tier() >= 0 ? u.stats(have.tier(), have.rarity()) : Map.of();
			stats.forEach((key, x) -> {
				if (key.startsWith(Rules.LEVEL)) out.merge(key.substring(Rules.LEVEL.length()), (int) Math.round(x), Integer::sum);
			});
		}
		return out;
	}

	public static String iconOf(String id) {
		return id != null && id.startsWith("ENCHANTMENT_") ? "ENCHANTED_BOOK" : id;
	}

	// item name for the stand-in, the row name when there's no item (frozen skin)
	static String iconName(Function<String, String> names, String icon, String fallback) {
		if (icon == null) return fallback;
		if (icon.equals("ENCHANTED_BOOK")) return BOOK_NAME;
		return partName(names, base(icon));
	}

	// game name of a book: the tier that is just that book (ENCHANTMENT_PRISTINE_1 is Prismatic I)
	static String bookName(Upgrade u, String id) {
		for (Tier t : u.tiers()) {
			if (t.buy().size() == 1 && id.equals(t.buy().getFirst().id()) && t.buy().getFirst().count() == 1) return name(t);
		}
		java.util.regex.Matcher book = java.util.regex.Pattern.compile("ENCHANTMENT_.+_(\\d+)").matcher(id);
		return book.matches() ? u.name() + " " + roman(Integer.parseInt(book.group(1))) : partName(n -> null, id);
	}

	private static String roman(int n) {
		return n >= 1 && n <= 10 ? List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X").get(n - 1) : Integer.toString(n);
	}

	// no item list yet (first start, offline): GOBLIN_OMELETTE -> Goblin Omelette
	static String partName(Function<String, String> names, String id) {
		String name = names.apply(id);
		if (name != null) return name;
		// books aren't in the item list: ENCHANTMENT_PRISMATIC_1 -> Prismatic I
		String level = "";
		java.util.regex.Matcher book = java.util.regex.Pattern.compile("ENCHANTMENT_(.+)_(\\d+)").matcher(id);
		if (book.matches()) {
			id = book.group(1);
			int n = Integer.parseInt(book.group(2));
			level = " " + roman(n);
			if (id.startsWith("ULTIMATE_")) id = id.substring("ULTIMATE_".length());
		}
		StringBuilder out = new StringBuilder();
		for (String word : id.toLowerCase(java.util.Locale.ROOT).split("_")) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return out + level;
	}

	// "Divan's Helmet Helmet", wisp "Deployable Deployable": said once
	static String where(Upgrade u, String name) {
		String where = where(u);
		return name.toLowerCase(java.util.Locale.ROOT).endsWith(where.toLowerCase(java.util.Locale.ROOT)) ? "" : where;
	}

	public static String where(Upgrade u) {
		if (!GROUPS.contains(u.group())) return u.group();
		String slot = u.on().slot();
		if (slot == null) return u.group();
		return Character.toUpperCase(slot.charAt(0)) + slot.substring(1);
	}

	// item id the icon shows (design s8 Icons): the item, the reforge stone, a book for an enchant, the gem. null = stand-in
	public static String icon(Upgrade u, int tier) {
		Tier t = u.tiers().get(tier);
		if (u.on().pet() != null && t.held() != null) return t.held();
		if (u.on().item() && !t.items().isEmpty()) return t.items().getFirst();
		for (Part p : t.buy()) {
			if (p.kind() == Part.Kind.COINS) continue;
			return p.id().startsWith("ENCHANTMENT_") ? "ENCHANTED_BOOK" : p.id();
		}
		return t.items().isEmpty() ? null : t.items().getFirst();
	}

	// skins kept in items.json, only these
	public static Set<String> iconIds(Upgrades upgrades) {
		Set<String> ids = new HashSet<>();
		for (Upgrade u : upgrades.list()) {
			for (int i = 0; i < u.tiers().size(); i++) {
				String id = icon(u, i);
				if (id != null) ids.add(id);
				ids.addAll(u.tiers().get(i).items());
			}
		}
		for (Upgrades.Use u : upgrades.uses()) {
			if (u.item() != null) ids.add(u.item());
		}
		return ids;
	}
}
