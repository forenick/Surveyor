package dev.skysurveyor.hud;

import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

import dev.skysurveyor.hud.HudLayout.Box;

final class ValueListing {
	private ValueListing() {
	}

	static List<HudValue> addLine(HudValue.Group group) {
		return addLine(group, "");
	}

	static List<HudValue> addLine(HudValue.Group group, String search) {
		String query = search.strip().toLowerCase(Locale.ROOT);
		boolean wholeGroup = !query.isEmpty() && group.displayName().toLowerCase(Locale.ROOT).contains(query);
		return HudValue.listed().stream()
				.filter(value -> value.listGroup() == group && value.inAddLine() && (wholeGroup || matches(value, query))).toList();
	}

	static List<HudValue> tags(HudValue.Group group, String search) {
		String query = search.strip().toLowerCase(Locale.ROOT);
		return HudValue.listed().stream().filter(value -> value.listGroup() == group && value.isTag() && matches(value, query)).toList();
	}

	static boolean matches(HudValue value, String query) {
		return query.isEmpty() || value.tag().contains(query) || value.id().contains(query)
				|| value.displayName().toLowerCase(Locale.ROOT).contains(query);
	}

	static boolean has(Box box, HudValue value) {
		return box.lines.stream().anyMatch(line -> line.hudValue() == value);
	}

	static boolean has(Box box, HudValue.Period period) {
		return box.lines.stream().anyMatch(line -> period.shows(line.hudValue(), line.range()));
	}

	static boolean periodsFit(Box box, int room, int gap, int tick, ToIntFunction<String> width) {
		for (HudValue value : HudValue.listed()) {
			List<HudValue.Period> periods = value.periods();
			if (!value.inAddLine() || periods.isEmpty()) continue;
			int total = (periods.size() - 1) * gap;
			for (HudValue.Period period : periods) {
				total += width.applyAsInt(period.name().toLowerCase(Locale.ROOT));
				if (has(box, period)) total += tick;
			}
			if (total > room) return false;
		}
		return true;
	}
}
