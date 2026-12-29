package dev.skysurveyor.hud;

import java.util.List;
import java.util.Locale;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;

final class ValueListing {
	private ValueListing() {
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

	static boolean has(Box box, HudValue.Period period) {
		return box.lines.stream().anyMatch(line -> period.shows(line.hudValue(), line.range()));
	}

	// a value over a period can be a value of its own, like shafts per hour
	static List<Line> lines(Box box, HudValue value) {
		return box.lines.stream().filter(line -> line.hudValue() == value
				|| value.periods().stream().anyMatch(period -> period.shows(line.hudValue(), line.range()))).toList();
	}
}
