package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;

public final class HotmPlan {
	public record Step(Perk perk, int from, int to) {
		public long cost() {
			return perk.cost(from, to);
		}

		public boolean unlock() {
			return from == 0;
		}
	}

	public record Changes(List<Step> order, List<Step> takenOut, Map<String, Long> needs, Map<String, Long> have) {
		public boolean reset() {
			return !takenOut.isEmpty();
		}

		boolean paid() {
			return needs.entrySet().stream().allMatch(e -> have.getOrDefault(e.getKey(), 0L) >= e.getValue());
		}

		Changes without(Step step) {
			return new Changes(order.stream().filter(s -> !s.equals(step)).toList(), takenOut, needs, have);
		}

		public boolean done() {
			return order.isEmpty() && takenOut.isEmpty();
		}
	}

	private final HotmTree table;
	private final HotmNow now;
	private final Map<String, Integer> levels;

	private HotmPlan(HotmTree table, HotmNow now, Map<String, Integer> levels) {
		this.table = table;
		this.now = now;
		this.levels = Collections.unmodifiableMap(table.connected(levels));
	}

	public static HotmPlan of(HotmTree table, HotmNow now, Map<String, Integer> saved) {
		Map<String, Integer> levels = new LinkedHashMap<>();
		for (Perk p : table.perks()) {
			int level = p.kind() == Kind.CORE ? now.level(p) : Math.min(p.max(), saved.getOrDefault(p.name(), 0));
			if (level > 0) levels.put(p.name(), level);
		}
		return new HotmPlan(table, now, levels);
	}

	static Map<String, Integer> follow(Map<String, Integer> planned, HotmNow before, HotmNow now) {
		Map<String, Integer> out = new LinkedHashMap<>(planned);
		now.levels().forEach((name, level) -> {
			int plan = planned.getOrDefault(name, 0);
			if (plan < level && plan >= before.levels().getOrDefault(name, 0)) out.put(name, level);
		});
		return out;
	}

	public HotmTree table() {
		return table;
	}

	public HotmNow now() {
		return now;
	}

	public boolean reset() {
		return table.perks().stream().anyMatch(p -> level(p) < now.level(p));
	}

	public boolean off(Perk perk) {
		return level(perk) > 0 && now.off().contains(perk.name()) && !reset();
	}

	public Map<String, Integer> levels() {
		return levels;
	}

	// the core is never planned, everybody keeps their own
	public Map<String, Integer> picked() {
		Map<String, Integer> out = new LinkedHashMap<>(levels);
		out.keySet().removeIf(name -> table.perk(name).kind() == Kind.CORE);
		return out;
	}

	public int level(Perk perk) {
		return levels.getOrDefault(perk.name(), 0);
	}

	public long tokens() {
		return table.spent(levels).getOrDefault(HotmTree.TOKEN, 0L);
	}

	public boolean canUnlock(Perk perk) {
		return level(perk) == 0 && perk.tier() <= now.tier() && tokens() < now.tokens() && table.canOpen(levels, perk);
	}

	public HotmPlan up(Perk perk, int by) {
		int level = level(perk);
		if (perk.kind() == Kind.CORE || level == 0 && !canUnlock(perk)) return this;
		return with(perk, Math.min(perk.max(), level + by));
	}

	public HotmPlan down(Perk perk, int by) {
		return perk.kind() == Kind.CORE ? this : with(perk, Math.max(0, level(perk) - by));
	}

	private HotmPlan with(Perk perk, int level) {
		Map<String, Integer> next = new LinkedHashMap<>(levels);
		next.put(perk.name(), level);
		return new HotmPlan(table, now, next);
	}

	public Changes changes(ToDoubleFunction<Step> gain) {
		List<Step> unlocks = new ArrayList<>();
		List<Step> ups = new ArrayList<>();
		List<Step> takenOut = new ArrayList<>();
		for (Perk p : table.perks()) {
			int from = now.level(p);
			int to = level(p);
			if (to < from) takenOut.add(new Step(p, from, to));
			if (to > 0 && from == 0) unlocks.add(new Step(p, 0, 1));
			if (to > Math.max(1, from)) ups.add(new Step(p, Math.max(1, from), to));
		}
		Map<String, Long> needs = table.spent(levels);
		Map<String, Long> have = new LinkedHashMap<>(now.free());
		if (!takenOut.isEmpty()) {
			now.refund().forEach((kind, n) -> have.merge(kind, n, Long::sum));
			return new Changes(List.of(), List.copyOf(takenOut), needs, have);
		}
		table.spent(now.levels()).forEach((kind, n) -> needs.merge(kind, -n, Long::sum));
		needs.values().removeIf(n -> n == 0);
		List<Step> order = opened(unlocks);
		order.addAll(sorted(ups, gain));
		return new Changes(List.copyOf(order), List.of(), needs, have);
	}

	private List<Step> opened(List<Step> unlocks) {
		List<Step> out = new ArrayList<>();
		Map<String, Integer> open = new LinkedHashMap<>(now.levels());
		List<Step> left = new ArrayList<>(unlocks);
		while (!left.isEmpty()) {
			Step next = left.stream().filter(s -> s.perk().tier() <= now.tier() && table.canOpen(open, s.perk())).findFirst().orElse(null);
			if (next == null) {
				out.addAll(left);
				return out;
			}
			left.remove(next);
			out.add(next);
			open.put(next.perk().name(), 1);
		}
		return out;
	}

	private static List<Step> sorted(List<Step> ups, ToDoubleFunction<Step> gain) {
		Map<Step, Double> perPowder = new LinkedHashMap<>();
		for (Step s : ups) perPowder.put(s, Math.max(0, gain.applyAsDouble(s)) / s.cost());
		return ups.stream().sorted(Comparator.comparing((Step s) -> perPowder.get(s)).reversed().thenComparing(Step::cost)).toList();
	}

	// started = the perk levelled last, it goes on to its planned level even when another one gets better
	public Step next(Changes changes, String started) {
		return next(changes, started, perk -> true);
	}

	Step next(Changes changes, String started, Predicate<Perk> from) {
		Step best = null;
		for (Step s : changes.order()) {
			if (!canBuy(s) || !from.test(s.perk())) continue;
			if (s.unlock() || s.perk().name().equals(started)) return s;
			if (best == null) best = s;
		}
		return best;
	}

	// the same plan once this step is bought
	HotmPlan after(Step step) {
		Map<String, Integer> bought = new LinkedHashMap<>(now.levels());
		bought.put(step.perk().name(), step.to());
		Map<String, Long> free = new LinkedHashMap<>(now.free());
		String pays = step.unlock() ? HotmTree.TOKEN : step.perk().powder();
		free.computeIfPresent(pays, (kind, n) -> Math.max(0, n - (step.unlock() ? 1 : step.cost())));
		return new HotmPlan(table, new HotmNow(bought, free, now.refund(), now.whole(), now.off(), now.tier()), levels);
	}

	private boolean canBuy(Step s) {
		int level = now.level(s.perk());
		if (s.unlock()) {
			return s.perk().tier() <= now.tier() && table.canOpen(now.levels(), s.perk()) && now.free().getOrDefault(HotmTree.TOKEN, 0L) > 0;
		}
		return level > 0 && now.free().getOrDefault(s.perk().powder(), 0L) >= s.perk().cost(level + 1);
	}

	static String started(HotmNow before, HotmNow now, String was) {
		String out = was;
		for (Map.Entry<String, Integer> e : now.levels().entrySet()) {
			int from = before.levels().getOrDefault(e.getKey(), 0);
			if (from > 0 && e.getValue() > from) out = e.getKey();
		}
		return out;
	}
}
