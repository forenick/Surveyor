package dev.skysurveyor.progression;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public record HotmNow(Map<String, Integer> levels, Map<String, Long> free, Map<String, Long> refund, boolean whole, Set<String> off, int tier) {
	public static HotmNow of(HotmTree table, Gear gear, String name, long now) {
		GearTrees.Tree tree = gear.allTrees().get(name);
		if (tree == null || tree.bar() == null) return null;
		Map<String, Integer> levels = new LinkedHashMap<>();
		Set<String> off = new LinkedHashSet<>();
		boolean whole = true;
		Map<String, Long> refund = tree.bar().refund();
		boolean cleared = refund.getOrDefault(HotmTree.TOKEN, 0L) == 0;
		for (HotmTree.Perk p : table.perks()) {
			Gear.Perk seen = p.max() == 1 ? tree.singles().get(p.name()) : tree.perks().get(p.name());
			// a reset clears the half of the menu that isn't on screen too
			if (cleared && p.kind() != HotmTree.Kind.CORE && (seen == null || seen.at() < tree.bar().at())) continue;
			if (seen == null || !Gear.fresh(seen.at(), now)) {
				whole = false;
				continue;
			}
			int level = Math.min(seen.bought(), p.max());
			if (level > 0) levels.put(p.name(), level);
			if (level > 0 && !seen.enabled()) off.add(p.name());
		}
		if (!table.spent(levels).getOrDefault(HotmTree.TOKEN, 0L).equals(refund.getOrDefault(HotmTree.TOKEN, 0L))) whole = false;
		return new HotmNow(Collections.unmodifiableMap(levels), free(gear, tree.bar()), refund, whole, Collections.unmodifiableSet(off), tier(gear));
	}

	private static int tier(Gear gear) {
		int tier = 0;
		while (tier < HotmTree.TIERS && Boolean.TRUE.equals(gear.hotm(tier + 1))) tier++;
		return tier;
	}

	// trees share one powder pool
	private static Map<String, Long> free(Gear gear, GearTrees.Bar own) {
		GearTrees.Bar newest = own;
		for (GearTrees.Tree t : gear.allTrees().values()) {
			if (t.bar() != null && t.bar().at() > newest.at()) newest = t.bar();
		}
		Map<String, Long> out = new LinkedHashMap<>(newest.free());
		newest.refund().forEach((kind, n) -> out.merge(kind, n, Long::sum));
		own.refund().forEach((kind, n) -> out.merge(kind, -n, Long::sum));
		return Collections.unmodifiableMap(out);
	}

	public int level(HotmTree.Perk perk) {
		return levels.getOrDefault(perk.name(), 0);
	}

	public long tokens() {
		return free.getOrDefault(HotmTree.TOKEN, 0L) + refund.getOrDefault(HotmTree.TOKEN, 0L);
	}
}
