package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.progression.HotmPlan.Changes;
import dev.skysurveyor.progression.HotmPlan.Step;
import dev.skysurveyor.progression.HotmTree.Perk;

public final class HotmMenu {
	public static final int NO_SLOT = -1;
	private static final int COLUMNS = 9;

	public record Shown(int slot, String name, List<String> lines) {
	}

	private HotmMenu() {
	}

	public static Shown of(TextPatterns patterns, HotmPlan plan, Changes changes, String started, Map<Integer, String> names) {
		if (changes.reset()) return new Shown(NO_SLOT, null, List.of("§cNeeds a reset"));
		TreeMap<Integer, Integer> rows = new TreeMap<>();
		names.forEach((slot, name) -> {
			Matcher tier = slot % COLUMNS == 0 ? patterns.match(plan.table().kind().pattern("tier"), name) : null;
			if (tier != null) rows.put((int) TextPatterns.number(tier.group("tier")), slot);
		});
		// with powder for all of it the order costs nothing, so what is on screen goes before a scroll
		Step next = changes.paid() ? plan.next(changes, started, p -> rows.containsKey(p.tier())) : null;
		if (next == null) next = plan.next(changes, started);
		if (next == null || rows.isEmpty()) return null;
		Perk perk = next.perk();
		List<String> lines = new ArrayList<>(List.of("§e" + perk.name()));
		if (next.unlock()) {
			lines.add("§f1 §7token");
		} else {
			lines.add("§f" + next.from() + " §7to §f" + next.to());
			lines.add(HotmText.powder(perk, next.cost()));
		}
		Integer row = rows.get(perk.tier());
		if (row != null) {
			int slot = row + perk.column() - 1;
			// while the menu scrolls, items of the old position are still in it
			if (names.containsKey(slot)) return perk.name().equals(names.get(slot)) ? new Shown(slot, perk.name(), lines) : null;
			// a click holds the item on the cursor until the server answers, after the last level don't ask for more
			boolean last = next.unlock() || plan.now().level(perk) + 1 >= next.to();
			return new Shown(last ? NO_SLOT : slot, perk.name(), lines);
		}
		lines.add("§7Tier " + perk.tier());
		String arrow = perk.tier() > rows.lastKey() ? "gear.scroll_up" : "gear.scroll_down";
		for (Map.Entry<Integer, String> e : names.entrySet()) {
			if (patterns.matches(arrow, e.getValue())) return new Shown(e.getKey(), e.getValue(), lines);
		}
		return new Shown(NO_SLOT, null, lines);
	}
}
