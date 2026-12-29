package dev.skysurveyor.screen;

import java.util.List;

import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Picked;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.StatRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.screen.UpgradePick.View;

// which row of the upgrade lists the details are about
final class UpgradePick {
	enum View {
		UPGRADES("Upgrades"), USES("Consumables"), POWDER("Powder"), NOT_SEEN("Not seen yet"), OWNED("Owned");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	private UpgradePick() {
	}

	static boolean shows(ProgressionList.Result result, View v) {
		return switch (v) {
			case UPGRADES -> true;
			case USES -> !result.uses().isEmpty();
			case POWDER -> !result.perks().isEmpty();
			case NOT_SEEN -> !result.notSeen().isEmpty() || !result.perksSeen();
			case OWNED -> !result.owned().isEmpty();
		};
	}

	// an upgrade can be in What to buy at two tiers, -1 = any
	static Picked find(ProgressionList.Result result, View view, boolean plan, String id, int tier) {
		if (plan) {
			Row step = step(result, id, tier);
			if (step != null) return step;
		}
		if (view == View.OWNED || view == View.NOT_SEEN) {
			Plain own = result.plain(id);
			if (own != null) return own;
		}
		Row row = result.row(id);
		if (row != null) return row;
		Plain plain = result.plain(id);
		if (plain != null) return plain;
		UseRow use = result.use(id);
		return use != null ? use : result.perk(id);
	}

	private static Row step(ProgressionList.Result result, String id, int tier) {
		Row first = null;
		for (PlanStep step : result.plan()) {
			if (!step.row().id().equals(id)) continue;
			if (step.row().tier() == tier) return step.row();
			if (first == null) first = step.row();
		}
		return first;
	}

	static Picked first(ProgressionList.Result result, View view, Chip on, List<Row> main, boolean plan, UpgradeSorts sorts) {
		return switch (view) {
			case USES -> sorts.uses(result).getFirst();
			case POWDER -> sorts.perkGroups(result).values().iterator().next().getFirst();
			case NOT_SEEN -> result.notSeen().isEmpty() ? null : UpgradeSorts.notSeen(result).getFirst();
			case OWNED -> result.owned().getFirst();
			default -> {
				if (on != null) {
					List<StatRow> stat = sorts.stats(main, on);
					yield stat.isEmpty() ? null : stat.getFirst().row();
				}
				if (plan) yield result.plan().getFirst().row();
				yield main.isEmpty() ? null : main.getFirst();
			}
		};
	}
}
