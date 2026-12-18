package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.Valued.Have;

public final class SetupCost {
	public record Worth(double coins, int unpriced) {
		public static final Worth NONE = new Worth(0, 0);
	}

	public record Point(ProgressionList.Row row, double cost, double coinsPerHour) {
		public boolean now() {
			return row == null;
		}
	}

	private SetupCost() {
	}

	public static Worth worth(List<Plain> owned, Map<String, Double> prices) {
		Map<String, Integer> comes = new HashMap<>();
		for (Plain p : owned) {
			if (p.tier() >= 0 && p.tier() < p.upgrade().tiers().size()) p.upgrade().tiers().get(p.tier()).comesWith().forEach((id, t) -> comes.merge(id, t, Math::max));
		}
		double coins = 0;
		int unpriced = 0;
		for (Plain p : owned) {
			if (p.tier() < 0 || p.tier() >= p.upgrade().tiers().size()) {
				unpriced++;
				continue;
			}
			Integer with = comes.get(p.id());
			if (with != null && with >= p.tier()) continue;
			Double price = Valued.price(p.upgrade(), p.tier(), with == null ? Have.NONE : new Have(with), prices);
			if (price == null) unpriced++;
			else coins += price;
		}
		return new Worth(coins, unpriced);
	}

	public static List<Point> points(Worth worth, double now, List<PlanStep> plan) {
		if (plan.isEmpty()) return List.of();
		List<Point> out = new ArrayList<>();
		out.add(new Point(null, worth.coins(), now));
		for (PlanStep step : plan) out.add(new Point(step.row(), worth.coins() + step.spent(), step.then()));
		return List.copyOf(out);
	}
}
