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
	// other: upgrade id -> ur item the file has no stats for, for the UNKNOWN ones
	// shares = UsedShare: effect id -> part of the measured blocks it was on. not in = not known, running stands in
	// pets: pet row id -> another pet thats out where it goes. the row is counted from no pet, so it gets a ?
	public record Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
			Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
			Map<String, String> owned, Goal goal, Set<String> running, Gear.Trees trees, Map<String, String> other, Map<String, Double> shares,
			Map<String, String> pets) {
		public Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
				Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
				Map<String, String> owned, Goal goal, Set<String> running, Gear.Trees trees, Map<String, String> other, Map<String, Double> shares) {
			this(player, all, shaft, tunnels, base, prices, names, rarities, owned, goal, running, trees, other, shares, Map.of());
		}

		public Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
				Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
				Map<String, String> owned, Goal goal, Set<String> running, Gear.Trees trees, Map<String, String> other) {
			this(player, all, shaft, tunnels, base, prices, names, rarities, owned, goal, running, trees, other, Map.of());
		}

		public Input(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels,
				Map<String, Owned.Base> base, UpgradePrices prices, Function<String, String> names, Function<String, String> rarities,
				Map<String, String> owned, Goal goal, Set<String> running, Gear.Trees trees) {
			this(player, all, shaft, tunnels, base, prices, names, rarities, owned, goal, running, trees, Map.of());
		}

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
	// bundle = the rows bought together to cross a step, empty = one upgrade. key = a bundles own id, null = the upgrades
	public record Row(Upgrade upgrade, int tier, String name, String where, String icon, String iconName, String rarity, Valued valued, List<PricePart> parts,
			boolean from, List<Change> changes, String why, String sameAs, boolean marked, List<Row> bundle, String key) {
		public Row(Upgrade upgrade, int tier, String name, String where, String icon, String iconName, String rarity, Valued valued, List<PricePart> parts,
				boolean from, List<Change> changes, String why, String sameAs, boolean marked) {
			this(upgrade, tier, name, where, icon, iconName, rarity, valued, parts, from, changes, why, sameAs, marked, List.of(), null);
		}

		public String id() {
			return key != null ? key : upgrade.id();
		}

		public boolean isBundle() {
			return !bundle.isEmpty();
		}

		public boolean priced() {
			return valued.price() != null;
		}
	}

	// a consumable (design 8.2). valued.gain = always on against never on / h, cost = price / hours it lasts, net = gain - cost
	// running = its timer runs now, for the Active mark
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

	// a row that cant be valued: item = whats there instead, the file has no stats for it
	public record Blocked(Plain row, String item) {
	}

	// key = the chip, stats = what it holds, point = 1 point of the first adds, coins/h
	public record Chip(String key, String name, List<String> stats, double point) {
	}

	// a by-stat row. perPoint null = no price
	public record StatRow(Row row, double points, Double perPoint, double gain) {
	}

	// a buy in the order: row valued on top of the ones b4 it, then = coins/h after it, spent = coins up to and w/ it
	public record PlanStep(Row row, double then, double spent) {
	}

	// leftOut = upgrades w/ something there the file has no stats for
	// plan = the buy order (rework design s3), best per coin first, each on top of the ones b4
	// uses = consumables, the most net / h first. perks = hotm, the most per 1M powder first. perksSeen = the menu was read
	public record Result(double now, List<Row> list, List<Row> notWorth, List<Row> noPrice, List<Plain> notSeen, List<Plain> owned,
			List<Chip> chips, List<Blocked> leftOut, boolean prices, List<UseRow> uses, List<PowderList.PerkRow> perks, boolean perksSeen,
			List<PlanStep> plan, Double goalPrice) {
		public static final Result EMPTY = new Result(0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), false, List.of(),
				List.of(), true, List.of(), null);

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
			Blocked b = blocked(id);
			return b == null ? null : b.row();
		}

		public Blocked blocked(String id) {
			for (Blocked b : leftOut) {
				if (b.row().id().equals(id)) return b;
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

	// display choice: how far the buy order looks
	static final int PLAN_STEPS = 10;
	// levels of a ladder count as looks, not steps
	static final int PLAN_LOOKS = 60;
	// display choice: a buy that takes longer to pay back is in the list, never in the order (nick 12-15)
	static final double PLAN_MAX_HOURS = 1000;

	// a row that can be valued: has a place, its item is there. pin = the goals tier, -1 = none
	private record Eligible(Upgrade u, boolean marked, int pin) {
	}

	// where the buy order stands: the player as valued now + what was bought on top of what was seen
	private record Buys(Valued.Player player, Map<String, Have> bought) {
		Have shaft(Input in, String id) {
			Have h = bought.get(id);
			return h != null ? h : answer(in.shaft(), id).have();
		}

		Have tunnels(Input in, String id) {
			Have h = bought.get(id);
			return h != null ? h : answer(in.tunnels(), id).have();
		}

		boolean has(Input in, String id) {
			Have h = bought.get(id);
			return h != null ? h.tier() >= 0 : answer(in.shaft(), id).state() == Owned.State.HAS;
		}
	}

	// one upgrade at a tier. gain = on top of the buys so far, coins/h
	private record Pick(Eligible e, Have have, int tier, Map<String, Double> step, Double price, double gain) {
	}

	// one buy: an upgrade, or a few that cross a step together (rule != null, target = the total they reach)
	private record Cand(List<Pick> picks, Map<String, Double> step, Double price, double gain, Rules.Rule rule, double target) {
		double perCoin() {
			return price == null ? 0 : price <= 0 ? Double.MAX_VALUE : gain / price;
		}

		boolean tooLong() {
			return price != null && gain > 0 && price / gain > PLAN_MAX_HOURS;
		}
	}

	public static Result build(Input in) {
		List<Row> list = new ArrayList<>();
		List<Row> notWorth = new ArrayList<>();
		List<Row> noPrice = new ArrayList<>();
		List<Plain> notSeen = new ArrayList<>();
		List<Plain> owned = new ArrayList<>();
		List<Blocked> leftOut = new ArrayList<>();
		List<Eligible> eligible = new ArrayList<>();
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
					leftOut.add(new Blocked(plain(u, -1, in, false), in.other().get(u.id())));
					continue;
				}
			}
			int pin = in.goal() != null && in.goal().id().equals(u.id()) && in.goal().tier() > a.have().tier() ? in.goal().tier() : -1;
			eligible.add(new Eligible(u, marked, pin));
		}
		Buys start = new Buys(in.player(), Map.of());
		List<Cand> singles = singles(in, eligible, start);
		List<Cand> cands = new ArrayList<>(singles);
		cands.addAll(bundles(in, eligible, start, singles));
		for (Cand c : cands) {
			Row row = row(c, in, start);
			// only a loss is not worth it, slow ones stay in (nick 12-15: some just max their stats)
			if (row.valued().gain() < 0) notWorth.add(row);
			// no item prices yet: gains only, coin-only rows too
			else if (!row.priced() || in.prices().isEmpty()) noPrice.add(row);
			else list.add(row);
		}
		// free = on top
		list.sort(Comparator.comparingDouble((Row r) -> r.valued().perMillion() != null ? r.valued().perMillion() : r.valued().gain() > 0 ? Double.MAX_VALUE : 0).reversed());
		noPrice.sort(Comparator.comparingDouble((Row r) -> r.valued().gain()).reversed());
		notWorth.sort(Comparator.comparingDouble((Row r) -> r.valued().gain()).reversed());
		if (list.size() >= 2) list.set(0, same(list.get(0), list.get(1)));
		return new Result(in.player().leaving(), List.copyOf(list), List.copyOf(notWorth), List.copyOf(noPrice), List.copyOf(notSeen),
				List.copyOf(owned), chips(in.player(), list), List.copyOf(leftOut), !in.prices().isEmpty(), uses(in),
				PowderList.build(in.player(), in.all(), in.trees()), in.trees().shaft() != null, in.prices().isEmpty() ? List.of() : plan(in, eligible, start),
				goalPrice(in));
	}

	// the goals price from the tier u had when setting it (Goal.from), at todays prices. null = no goal or no price
	// a level bought on the way stays in: its coins are in made too, so the bar doesnt jump ahead
	static Double goalPrice(Input in) {
		Goal g = in.goal();
		Upgrade u = g == null ? null : in.all().get(g.id());
		if (u == null) return null;
		Have now = answer(in.shaft(), g.id()).have();
		if (now.tier() >= g.tier()) return null;
		Have from = now;
		// one item a step (drills, necklaces) is priced from what u have, a forge uses it
		if (u.steps() && g.from() != Goal.UNKNOWN && g.from() < now.tier()) from = new Have(g.from(), now.rarity(), now.unlocked(), null);
		return Valued.price(u, g.tier(), from, in.prices().prices());
	}

	// every upgrade that can be valued now, at its best tier
	private static List<Cand> singles(Input in, List<Eligible> eligible, Buys now) {
		List<Cand> out = new ArrayList<>();
		for (Eligible e : eligible) {
			if (!required(e.u(), in, now)) continue;
			Pick p = pick(e, in, now);
			if (p != null) out.add(new Cand(List.of(p), p.step(), p.price(), p.gain(), null, 0));
		}
		return out;
	}

	// a planned buy b4 its valued: which tiers, and the rule + total a bundle reaches
	private record Spec(List<Eligible> who, List<Integer> tiers, Rules.Rule rule, double target) {
		boolean ladder() {
			return rule == null && who.getFirst().u().steps();
		}
	}

	// the buy order: the best per coin, bought, then everything valued again on top of it
	// ends when nothing left pays back inside the 1,000 h
	private static List<PlanStep> plan(Input in, List<Eligible> eligible, Buys start) {
		List<Spec> specs = new ArrayList<>();
		Buys now = start;
		for (int i = 0; i < PLAN_LOOKS; i++) {
			List<Cand> singles = singles(in, eligible, now);
			List<Cand> cands = new ArrayList<>(singles);
			cands.addAll(bundles(in, eligible, now, singles));
			Cand best = null;
			for (Cand c : cands) {
				if (c.price() == null || c.gain() <= 0 || c.tooLong()) continue;
				// a drill swap is a way to play, not a buy
				if (c.picks().stream().anyMatch(p -> p.e().u().swap())) continue;
				if (best == null || c.perCoin() > best.perCoin()) best = c;
			}
			if (best == null) break;
			Spec spec = new Spec(best.picks().stream().map(Pick::e).toList(), best.picks().stream().map(Pick::tier).toList(), best.rule(), best.target());
			if (!join(specs, spec)) {
				if (specs.size() >= PLAN_STEPS) break;
				specs.add(spec);
			}
			now = after(in, now, best);
		}
		// valued again in the order shown, a joined ladder moved up
		List<PlanStep> out = new ArrayList<>();
		now = start;
		double spent = 0;
		for (Spec spec : specs) {
			Buys at = now;
			List<Pick> picks = new ArrayList<>();
			Map<String, Double> all = new LinkedHashMap<>();
			double price = 0;
			boolean priced = true;
			for (int k = 0; k < spec.who().size(); k++) {
				Eligible e = spec.who().get(k);
				Have have = at.shaft(in, e.u().id());
				Map<String, Double> step = step(in.all(), e.u(), spec.tiers().get(k), id -> at.shaft(in, id), id -> at.tunnels(in, id));
				Double cost = Valued.price(e.u(), spec.tiers().get(k), have, in.prices().prices());
				if (cost == null) priced = false;
				else price += cost;
				picks.add(new Pick(e, have, spec.tiers().get(k), step, cost, at.player().gain(step)));
				all = Valued.merge(all, step);
			}
			if (!priced) continue;
			Cand cand = new Cand(List.copyOf(picks), all, price, at.player().gain(all), spec.rule(), spec.target());
			Row row = row(cand, in, at);
			now = after(in, at, cand);
			spent += price;
			out.add(new PlanStep(row, now.player().leaving(), spent));
		}
		return List.copyOf(out);
	}

	// more levels of a ladder thats in the order already read as one buy: wumpa i .. x = one row at the first ones place
	// not across a bundle that holds the same ladder, its tier would be passed
	private static boolean join(List<Spec> specs, Spec next) {
		if (!next.ladder()) return false;
		Upgrade u = next.who().getFirst().u();
		for (int i = specs.size() - 1; i >= 0; i--) {
			Spec s = specs.get(i);
			if (s.rule() != null && s.who().stream().anyMatch(e -> e.u() == u)) return false;
			if (s.rule() == null && s.who().getFirst().u() == u) {
				specs.set(i, new Spec(s.who(), next.tiers(), null, 0));
				return true;
			}
		}
		return false;
	}

	private static Buys after(Input in, Buys now, Cand bought) {
		Map<String, Have> have = new LinkedHashMap<>(now.bought());
		for (Pick p : bought.picks()) {
			Upgrade u = p.e().u();
			have.put(u.id(), new Have(p.tier(), p.have().rarity(), true, null));
			// a recomb: the rows it bumps are a rarity up from here
			for (String id : u.boosts()) {
				Have h = now.shaft(in, id);
				if (h.tier() >= 0 && h.rarity() >= 0) have.put(id, new Have(h.tier(), h.rarity() + 1, h.unlocked(), h.stats()));
			}
		}
		return new Buys(now.player().after(bought.step()), have);
	}

	// the cheapest set that reaches a rules next step, when no part gets there alone (rework design s3)
	private static List<Cand> bundles(Input in, List<Eligible> eligible, Buys now, List<Cand> singles) {
		List<Cand> out = new ArrayList<>();
		Rules.State state = now.player().rules();
		for (Rules.Rule rule : state.rules()) {
			Double need = state.missing(rule);
			if (need == null) continue;
			// per upgrade: every tier above urs that adds points and has a price
			List<List<Pick>> groups = new ArrayList<>();
			for (Eligible e : eligible) {
				if (e.u().swap() || !e.u().boosts().isEmpty() || !required(e.u(), in, now)) continue;
				List<Pick> options = new ArrayList<>();
				Have have = now.shaft(in, e.u().id());
				int first = Math.max(0, have.tier() + 1);
				int last = oneStep(e.u()) ? Math.min(first, e.u().tiers().size() - 1) : e.u().tiers().size() - 1;
				for (int t = first; t <= last; t++) {
					Map<String, Double> step = step(in.all(), e.u(), t, id -> now.shaft(in, id), id -> now.tunnels(in, id));
					Double price = Valued.price(e.u(), t, have, in.prices().prices());
					if (price == null || Rules.delta(step, rule.of(), rule.side()) <= 0) continue;
					options.add(new Pick(e, have, t, step, price, 0));
				}
				if (!options.isEmpty()) groups.add(options);
			}
			List<Pick> set = cheapest(groups, rule, need);
			if (set == null || set.isEmpty()) continue;
			if (set.size() == 1) {
				// the list has that row already
				Pick only = set.getFirst();
				if (singles.stream().anyMatch(c -> c.picks().getFirst().e().u() == only.e().u() && c.picks().getFirst().tier() == only.tier())) continue;
			}
			Map<String, Double> step = new LinkedHashMap<>();
			double price = 0;
			for (Pick p : set) {
				step = Valued.merge(step, p.step());
				price += p.price();
			}
			// only when the step is what makes it: more from the rules than its parts get alone
			double together = total(Rules.derived(step, state));
			double alone = 0;
			for (Pick p : set) alone += total(Rules.derived(p.step(), state));
			if (set.size() > 1 && together <= alone + 1e-9) continue;
			Double total = state.total(rule.total());
			out.add(new Cand(List.copyOf(set), step, price, now.player().gain(step), rule, total == null ? 0 : total + need));
		}
		return out;
	}

	private static double total(Map<String, Double> stats) {
		double sum = 0;
		for (double x : stats.values()) sum += x;
		return sum;
	}

	// one option a group at most, points >= need, least coins. null = cant get there
	// points in hundredths so 0.4 + 0.5 adds up
	private static List<Pick> cheapest(List<List<Pick>> groups, Rules.Rule rule, double need) {
		int goal = (int) Math.ceil(need * 100 - 1e-6);
		if (goal <= 0) return null;
		double[] cost = new double[goal + 1];
		java.util.Arrays.fill(cost, Double.MAX_VALUE);
		cost[0] = 0;
		// which option of group g got to j and from where, -1 = none
		int[][] took = new int[groups.size()][goal + 1];
		for (int g = 0; g < groups.size(); g++) {
			java.util.Arrays.fill(took[g], -1);
			double[] next = cost.clone();
			List<Pick> options = groups.get(g);
			for (int o = 0; o < options.size(); o++) {
				Pick p = options.get(o);
				int points = (int) Math.round(Rules.delta(p.step(), rule.of(), rule.side()) * 100);
				for (int j = 0; j <= goal; j++) {
					if (cost[j] == Double.MAX_VALUE) continue;
					int to = Math.min(goal, j + points);
					if (cost[j] + p.price() < next[to]) {
						next[to] = cost[j] + p.price();
						took[g][to] = o * (goal + 1) + j;
					}
				}
			}
			cost = next;
		}
		if (cost[goal] == Double.MAX_VALUE) return null;
		List<Pick> out = new ArrayList<>();
		int j = goal;
		for (int g = groups.size() - 1; g >= 0; g--) {
			int t = took[g][j];
			if (t < 0) continue;
			out.add(groups.get(g).get(t / (goal + 1)));
			j = t % (goal + 1);
		}
		return out.reversed();
	}

	// consumables, the most net / h first. no price = left out, a cost / h w/o one would be wrong
	// an hour = an hour of the loop: assumes u mine while it runs, the timers count on all of skyblock
	static List<UseRow> uses(Input in) {
		List<UseRow> out = new ArrayList<>();
		for (Upgrades.Use u : in.all().uses()) {
			Double price = usePrice(u, in.prices().prices());
			if (price == null || !(u.minutes() > 0)) continue;
			boolean running = u.effect() != null && in.running().contains(u.effect());
			// ur numbers have it for the part of the measured shafts it was on. no shaft knows = on now is all we have
			Double share = u.effect() == null ? null : in.shares().get(u.effect());
			Valued.Player off = in.player().off(u.stats(), share != null ? share : running ? 1 : 0);
			Valued v = Valued.of(off, u.stats(), price);
			List<Change> changes = changes(off.numbers(), off.with(u.stats()));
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
	private static boolean required(Upgrade u, Input in, Buys now) {
		for (String id : u.requires()) {
			if (in.all().get(id) == null) continue;
			if (!now.has(in, id)) return false;
		}
		return true;
	}

	// the tier w/ the most per 1M above urs. items + forged ladders go one step at a time (upgrades.json notes)
	// null = nothing to get there
	private static Pick pick(Eligible e, Input in, Buys now) {
		Upgrade u = e.u();
		Have have = now.shaft(in, u.id());
		Function<String, Have> shaftMine = id -> now.shaft(in, id);
		Function<String, Have> tunnelMine = id -> now.tunnels(in, id);
		int first = Math.max(0, have.tier() + 1);
		int last = u.tiers().size() - 1;
		if (!u.boosts().isEmpty()) last = Math.min(last, first);
		if (oneStep(u)) last = Math.min(last, first);
		if (e.pin() >= first && e.pin() < u.tiers().size()) {
			first = e.pin();
			last = e.pin();
		}
		// the lowest step w/ stats unless a priced one w/ a gain beats it
		int best = -1;
		double bestPer = 0;
		boolean won = false;
		Map<String, Double> bestStep = null;
		Double bestPrice = null;
		double bestGain = 0;
		for (int t = first; t <= last; t++) {
			Map<String, Double> step = step(in.all(), u, t, shaftMine, tunnelMine);
			if (step.isEmpty()) continue;
			Double price = Valued.price(u, t, have, in.prices().prices());
			double gain = now.player().gain(step);
			double per = price == null || price <= 0 ? 0 : gain / price;
			boolean wins = per > 0 && (!won || per > bestPer);
			if (best >= 0 && !wins) continue;
			best = t;
			won = wins;
			bestPer = per;
			bestStep = step;
			bestPrice = price;
			bestGain = gain;
		}
		if (best < 0) return null;
		return new Pick(e, have, best, bestStep, bestPrice, bestGain);
	}

	private static Row row(Cand c, Input in, Buys now) {
		if (c.rule() == null) return row(c.picks().getFirst(), in, now);
		List<Row> parts = new ArrayList<>();
		List<PricePart> prices = new ArrayList<>();
		List<String> names = new ArrayList<>();
		String why = null;
		for (Pick p : c.picks()) {
			Row r = row(p, in, now);
			parts.add(r);
			names.add(r.name());
			prices.add(new PricePart(r.icon(), r.name(), 1, r.valued().price()));
			if (r.why() != null) why = r.why();
		}
		Row top = parts.getFirst();
		String name = names.size() <= 2 ? String.join(" + ", names) : names.get(0) + " + " + (names.size() - 1) + " more";
		Valued v = Valued.of(now.player(), c.step(), c.price());
		if (why == null) why = why(top.upgrade(), c.step(), now.player().rules());
		return new Row(top.upgrade(), top.tier(), name, ProgressionText.target(c.rule(), c.target()), top.icon(), top.iconName(), top.rarity(), v,
				List.copyOf(prices), parts.stream().anyMatch(Row::from), changes(now.player(), c.step()), why, null, false, List.copyOf(parts),
				"bundle:" + c.rule().id());
	}

	private static Row row(Pick p, Input in, Buys now) {
		Upgrade u = p.e().u();
		Valued v = Valued.of(now.player(), p.step(), p.price());
		Tier tier = u.tiers().get(p.tier());
		String icon = icon(u, p.tier());
		List<PricePart> parts = parts(u, p.tier(), p.have(), in);
		boolean from = parts.stream().anyMatch(part -> part.id() != null && in.prices().from().contains(part.id())) || from(u, p.tier(), in.prices());
		// the file has no stats for the pet thats out, so its not taken off
		String pet = p.have().tier() < 0 ? in.pets().get(u.id()) : null;
		String why = pet != null ? "Counted from no pet, yours is a " + pet : why(u, p.step(), now.player().rules());
		return new Row(u, p.tier(), name(tier), where(u, name(tier)), icon, iconName(in.names(), icon, name(tier)), icon == null ? null : in.rarities().apply(icon), v,
				parts, from, changes(now.player(), p.step()), why, null, p.e().marked());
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
		Double back = Valued.soldBack(u, tier, have, prices);
		// coins < 0 = sold
		if (back != null) {
			String held = u.tiers().get(have.tier()).held();
			out.add(new PricePart(held, "Sell " + partName(in.names(), held), 1, -back));
		}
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
		if (u.assumed() != null) return u.assumed();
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
				top.why(), next.name(), top.marked(), top.bundle(), top.key());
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
		String name = tier >= 0 ? name(u.tiers().get(tier)) : u.name().equals(u.group()) ? name(u.tiers().get(shown)) : u.name();
		return new Plain(u, tier, name, where(u, name), icon, iconName(in.names(), icon, name), marked);
	}

	// "Lustrous reforge" stays whole: "Lustrous Drill" read as a 2nd drill (nick 12-15)
	public static String name(Tier tier) {
		return tier.name();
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
		// "2nd Divan's Drill with Lustrous Reforge" names its drill
		if (u.on().second()) return "";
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
