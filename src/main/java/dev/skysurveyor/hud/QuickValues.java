package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.screen.ScreenParts;

// the editors values list for the quick calculator, live numbers
public final class QuickValues {
	public record Row(HudValue value, String tag, boolean text) {
	}

	public record Group(String name, List<Row> rows) {
	}

	private QuickValues() {
	}

	public static List<Group> list(String search) {
		List<Group> out = new ArrayList<>();
		for (HudValue.Group group : HudValue.Group.values()) {
			List<HudValue> shown = ValueListing.tags(group, search);
			if (shown.isEmpty()) continue;
			out.add(new Group(group.displayName(), shown.stream().map(v -> new Row(v, v.tag(), v.kind() == HudValue.Kind.TEXT)).toList()));
		}
		return out;
	}

	public static String now(HudValue value, HudData data) {
		return ScreenParts.strip(HudBoxText.paint(HudBoxText.text(value, value.defaultRange(), null, 0, data, false), "7", ""));
	}

	public static HudExpr.Values values(HudData data) {
		return HudBoxText.values(data, false);
	}
}
