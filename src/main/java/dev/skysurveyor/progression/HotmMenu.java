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
	private static final int COLUMNS = 9;

	public record Mark(int slot, String name) {
	}

	// next = click now, then = the click after it on another slot
	public record Shown(Mark next, Mark then, List<String> lines) {
	}

	// the level an item in the menu shows, -1 when it can't be read
	public interface Bought {
		int level(int slot, String perk);
	}

	private final TextPatterns patterns;
	private final Map<Integer, String> names;
	private final Bought bought;
	private final TreeMap<Integer, Integer> rows = new TreeMap<>();

	private HotmMenu(TextPatterns patterns, TreeKind kind, Map<Integer, String> names, Bought bought) {
		this.patterns = patterns;
		this.names = names;
		this.bought = bought;
		names.forEach((slot, name) -> {
			Matcher tier = slot % COLUMNS == 0 ? patterns.match(kind.pattern("tier"), name) : null;
			if (tier != null) rows.put((int) TextPatterns.number(tier.group("tier")), slot);
		});
	}

	public static Shown of(TextPatterns patterns, HotmPlan plan, Changes changes, String started, Map<Integer, String> names, Bought bought) {
		if (changes.reset()) return new Shown(null, null, List.of("§cNeeds a reset"));
		HotmMenu menu = new HotmMenu(patterns, plan.table().kind(), names, bought);
		return menu.rows.isEmpty() ? null : menu.walk(plan, changes, started);
	}

	private Shown walk(HotmPlan plan, Changes changes, String started) {
		HotmPlan at = plan;
		Changes left = changes;
		Mark next = null;
		List<String> lines = null;
		for (Step step = step(at, left, started); step != null; step = step(at, left, started)) {
			Perk perk = step.perk();
			Integer row = rows.get(perk.tier());
			int slot = row == null ? 0 : row + perk.column() - 1;
			// while the menu scrolls, items of the old position are still in it
			if (row != null && names.containsKey(slot) && !perk.name().equals(names.get(slot))) return lines == null ? null : new Shown(next, null, lines);
			if (row == null || !clicked(step, slot, at)) {
				Mark mark = row == null ? arrow(perk) : new Mark(slot, perk.name());
				if (lines == null) {
					next = mark;
					lines = lines(step, row == null);
				} else if (!next.equals(mark)) {
					lines.add("§e" + perk.name() + (row == null ? " §7Tier " + perk.tier() : ""));
					return new Shown(next, mark, lines);
				}
				// a scroll moves every slot
				if (row == null) break;
			}
			at = at.after(step);
			left = left.without(step);
		}
		return lines == null ? null : new Shown(next, null, lines);
	}

	private Step step(HotmPlan plan, Changes changes, String started) {
		// with powder for all of it the order costs nothing, so what is on screen goes before a scroll
		Step onScreen = changes.paid() ? plan.next(changes, started, p -> rows.containsKey(p.tier())) : null;
		return onScreen != null ? onScreen : plan.next(changes, started);
	}

	// the menu is read twice a second, the item itself shows a level bought since
	private boolean clicked(Step step, int slot, HotmPlan plan) {
		if (names.containsKey(slot)) return bought.level(slot, step.perk().name()) >= step.to();
		// a click holds the item on the cursor until the server answers, after the last level don't ask for more
		return step.unlock() || plan.now().level(step.perk()) + 1 >= step.to();
	}

	private Mark arrow(Perk perk) {
		String arrow = perk.tier() > rows.lastKey() ? "gear.scroll_up" : "gear.scroll_down";
		for (Map.Entry<Integer, String> e : names.entrySet()) {
			if (patterns.matches(arrow, e.getValue())) return new Mark(e.getKey(), e.getValue());
		}
		return null;
	}

	private static List<String> lines(Step step, boolean scroll) {
		Perk perk = step.perk();
		List<String> lines = new ArrayList<>(List.of("§a" + perk.name()));
		if (step.unlock()) {
			lines.add("§f1 §7token");
		} else {
			lines.add("§f" + step.from() + " §7to §f" + step.to());
			lines.add(HotmText.powder(perk, step.cost()));
		}
		if (scroll) lines.add("§7Tier " + perk.tier());
		return lines;
	}
}
