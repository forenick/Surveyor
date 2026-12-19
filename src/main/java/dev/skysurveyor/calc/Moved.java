package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.data.ShaftNames;

public record Moved(String name, String from, String to, int cells) {
	public String text() {
		return name + " " + from + " to " + to;
	}

	static List<Moved> between(Redraw redraw, Redraw.Table from, Redraw.Table to) {
		int all = TableChecks.cells(from.guide(), to.guide());
		List<Moved> out = new ArrayList<>();
		YourNumbers was = from.numbers();
		YourNumbers now = to.numbers();
		for (NumberId id : NumberId.values()) {
			if (id == NumberId.EFFICIENCY || id == NumberId.CAMPFIRE || was.num(id) == null || now.num(id) == null) continue;
			boolean gem = id == NumberId.SPAWN_GEM && !Objects.equals(was.spawnGem(), now.spawnGem());
			if (!gem && was.get(id) == now.get(id)) continue;
			YourNumbers back = now.withNum(id, was.num(id));
			if (id == NumberId.FREEZE) back = back.withNum(NumberId.CAMPFIRE, was.num(NumberId.CAMPFIRE));
			if (gem) back = back.withSpawnGem(was.spawnGem());
			if (gem) add(out, redraw, from, all, back, "Spawn gem", gem(was.spawnGem()), gem(now.spawnGem()));
			else add(out, redraw, from, all, back, id.displayName(), id.format(was.get(id)), id.format(now.get(id)));
		}
		efficiency(out, redraw, from, all, was, now);
		out.sort(Comparator.comparingInt(Moved::cells).reversed());
		return out;
	}

	private static void efficiency(List<Moved> out, Redraw redraw, Redraw.Table from, int all, YourNumbers was, YourNumbers now) {
		NumberId id = NumberId.EFFICIENCY;
		Map<String, LayoutNum> back = new LinkedHashMap<>(now.layouts());
		List<String> changed = new ArrayList<>();
		for (Map.Entry<String, LayoutNum> layout : now.layouts().entrySet()) {
			LayoutNum then = was.layouts().get(layout.getKey());
			if (then == null || then.efficiency().value() == layout.getValue().efficiency().value()) continue;
			back.put(layout.getKey(), layout.getValue().withEfficiency(then.efficiency()));
			changed.add(layout.getKey());
		}
		if (changed.isEmpty() && was.get(id) == now.get(id)) return;
		if (!id.format(was.get(id)).equals(id.format(now.get(id)))) {
			add(out, redraw, from, all, now.withNum(id, was.num(id)).withLayouts(back), id.displayName(), id.format(was.get(id)), id.format(now.get(id)));
			return;
		}
		for (String layout : changed) {
			Map<String, LayoutNum> one = new LinkedHashMap<>(now.layouts());
			one.put(layout, back.get(layout));
			add(out, redraw, from, all, now.withLayouts(one), Layouts.name(ShaftNames.defaults(), GameData.defaults().layout(layout)) + " efficiency",
					Layouts.format(was.layouts().get(layout).efficiency().value()), Layouts.format(now.layouts().get(layout).efficiency().value()));
		}
	}

	private static void add(List<Moved> out, Redraw redraw, Redraw.Table from, int all, YourNumbers back, String name, String was, String now) {
		if (was.equals(now)) return;
		int undone = all - TableChecks.cells(from.guide(), redraw.guide(back));
		if (undone > 0) out.add(new Moved(name, was, now, undone));
	}

	private static String gem(String code) {
		GameData.Gem gem = code == null ? null : GameData.defaults().gem(code);
		return gem == null ? "none" : gem.name();
	}
}
