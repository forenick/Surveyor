package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntBiFunction;

import dev.skysurveyor.progression.ProgressionList.PlanStep;

// replay prices raw buys in a new order and drops what can't be bought there anymore
// wasted is the first buy a later one makes pointless, -1 = none
final class BuyOrder<S> {
	private static final int SPARE = 10;
	private static final int MOST = 60;

	private final Function<List<S>, List<PlanStep>> replay;
	private final ToIntBiFunction<List<S>, List<PlanStep>> wasted;
	private int room = ProgressionList.PLAN_STEPS + SPARE;

	BuyOrder(Function<List<S>, List<PlanStep>> replay, ToIntBiFunction<List<S>, List<PlanStep>> wasted) {
		this.replay = replay;
		this.wasted = wasted;
	}

	// every gem quality is its own raw buy, so a few empty slots can fill the room and leave less than a full list
	boolean full(List<S> raw) {
		if (raw.size() < room) return false;
		if (room >= MOST || kept(new ArrayList<>(raw)).size() >= ProgressionList.PLAN_STEPS) return true;
		room = Math.min(MOST, room + SPARE);
		return false;
	}

	List<PlanStep> rows(List<S> raw) {
		List<S> order = new ArrayList<>(raw);
		return List.copyOf(idleLater(order, kept(order)));
	}

	private List<PlanStep> kept(List<S> order) {
		List<PlanStep> out = replay.apply(order);
		for (int i = wasted.applyAsInt(order, out); i >= 0; i = wasted.applyAsInt(order, out)) {
			order.remove(i);
			out = replay.apply(order);
		}
		return out;
	}

	// a Recombobulator adds nothing once the gems it raised are left out, so it waits for the next gem
	private List<PlanStep> idleLater(List<S> order, List<PlanStep> steps) {
		List<S> now = order;
		List<PlanStep> out = steps;
		Set<S> moved = Collections.newSetFromMap(new IdentityHashMap<>());
		int i = 0;
		while (i < now.size()) {
			if (adds(out.get(i))) {
				i++;
				continue;
			}
			List<S> next = moved.add(now.get(i)) ? later(now, i) : null;
			if (next == null) {
				next = new ArrayList<>(now);
				next.remove(i);
			}
			int size = next.size();
			List<PlanStep> then = replay.apply(next);
			// a later buy needs this one, so it stays
			if (then.size() < size) {
				i++;
				continue;
			}
			now = next;
			out = then;
		}
		return out;
	}

	private List<S> later(List<S> order, int from) {
		for (int to = from + 1; to < order.size(); to++) {
			List<S> next = new ArrayList<>(order);
			next.add(to, next.remove(from));
			List<PlanStep> then = replay.apply(new ArrayList<>(next));
			if (then.size() == order.size() && adds(then.get(to))) return next;
		}
		return null;
	}

	private static boolean adds(PlanStep step) {
		return step.row().valued().gain() >= 1;
	}
}
