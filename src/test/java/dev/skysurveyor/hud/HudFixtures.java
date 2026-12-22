package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.hud.HudData.SessionTotals;
import dev.skysurveyor.hud.HudData.Totals;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.journal.MetalYield;

final class HudFixtures {
	private HudFixtures() {
	}

	static HudData live(SessionTotals session, Totals allTime, Totals thisShaft, Long spawnTimer, Shaft shaft, long now,
			ShaftNames names) {
		return HudData.live(session, allTime, thisShaft, spawnTimer, shaft, now, names, MetalYield.ENCHANTED);
	}

	static List<String> lines(Box box, HudData data, boolean example) {
		List<String> lines = new ArrayList<>();
		for (HudRow row : HudBoxText.rows(box, data, example)) {
			if (row.text() != null) lines.add(row.text());
		}
		return lines;
	}

	static HudExpr.Node parse(String src) {
		HudExpr.Parsed parsed = HudExpr.parse(src);
		if (parsed.error() != null) throw new HudExpr.Error(parsed.error());
		return parsed.node();
	}
}
