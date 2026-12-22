package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

import dev.skysurveyor.effects.Consumable;

// used before a session runs: charged to the next one, if the effect is still on when it starts
public final class ConsumableLog {
	private final List<ConsumableUse> waiting = new ArrayList<>();

	public ConsumableUse used(Consumable consumable, long at, boolean splash, Double price, Long session) {
		Boolean saved = splash ? true : null;
		if (session != null) return new ConsumableUse(at, consumable.id(), price, session, saved);
		waiting.add(new ConsumableUse(at, consumable.id(), price, 0, saved));
		return null;
	}

	public List<ConsumableUse> tick(Long session, Predicate<Consumable> running) {
		if (waiting.isEmpty()) return List.of();
		List<ConsumableUse> out = new ArrayList<>();
		for (Iterator<ConsumableUse> it = waiting.iterator(); it.hasNext();) {
			ConsumableUse use = it.next();
			Consumable consumable = Consumable.byId(use.id());
			if (consumable == null || !running.test(consumable)) {
				it.remove();
			} else if (session != null) {
				out.add(new ConsumableUse(use.at(), use.id(), use.price(), session, use.splash()));
				it.remove();
			}
		}
		return out;
	}

	public int waiting() {
		return waiting.size();
	}
}
