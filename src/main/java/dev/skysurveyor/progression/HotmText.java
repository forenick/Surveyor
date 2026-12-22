package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;
import dev.skysurveyor.util.Format;

public final class HotmText {
	public static final List<String> POWDERS = List.of("mithril", "gemstone", "glacite");
	private static final String CORE = "Core of the Mountain";

	private HotmText() {
	}

	public static String gain(HotmWorth.Gain gain) {
		return (Math.abs(gain.coins()) < 1 ? ProgressionText.NONE : ProgressionText.gain(gain.coins())) + (gain.unsure() ? "§7?" : "");
	}

	private static String powder(Perk perk, long cost) {
		return ProgressionText.powderColour(perk.powder()) + Format.number(cost) + " " + ProgressionText.powderName(perk.powder());
	}

	private static String level(Perk perk, int level) {
		return "§7Level " + level + (level < perk.max() && perk.kind() != Kind.CORE ? "§8/" + perk.max() : "");
	}

	private static List<String> gives(HotmPlan plan, Perk perk, int level) {
		return HotmLore.text(perk.name(), perk.kind() == Kind.ABILITY ? plan.levels().getOrDefault(CORE, 0) : level);
	}

	public static List<String> perk(HotmPlan plan, HotmWorth worth, Perk perk) {
		int from = plan.now().level(perk);
		int to = plan.level(perk);
		boolean off = plan.off(perk);
		List<String> out = new ArrayList<>();
		out.add((off || to == 0 ? "§c" : to < perk.max() && perk.kind() != Kind.CORE ? "§e" : "§a") + perk.name());
		if (perk.max() > 1) {
			out.add(level(perk, Math.max(1, to)));
			out.add("");
		}
		out.addAll(gives(plan, perk, Math.max(1, to)));
		if (!out.getLast().isEmpty()) out.add("");
		if (to > from) planned(out, perk, from, to, worth.changed().get(perk.name()));
		else if (to < from) out.add(to == 0 ? "§c§lTAKEN OUT" : "§cLevel " + from + " §8to §c" + to);
		else if (to == 0) locked(out, plan, perk);
		else {
			if (to < perk.max() && perk.kind() != Kind.CORE) upgrade(out, plan, perk, to + 1, worth.next().get(perk.name()));
			out.add(off ? "§c§lDISABLED" : switch (perk.kind()) {
				case CORE -> "§a§lUNLOCKED";
				case ABILITY -> "§a§lSELECTED";
				default -> "§a§lENABLED";
			});
		}
		return out;
	}

	private static void planned(List<String> out, Perk perk, int from, int to, HotmWorth.Gain gain) {
		out.add("§e=====[ §e§lPLAN §e]=====");
		if (perk.max() > 1) out.add("§7Level " + from + " §8to §7" + to);
		if (from == 0) out.add("§51 Token of the Mountain");
		if (perk.cost(from, to) > 0) out.add(powder(perk, perk.cost(from, to)));
		if (gain != null) out.add("§7Adds / h " + gain(gain));
	}

	private static void locked(List<String> out, HotmPlan plan, Perk perk) {
		out.add("§7Cost");
		out.add("§51 Token of the Mountain");
		out.add("");
		if (perk.tier() > plan.now().tier()) out.add("§cRequires Tier " + perk.tier());
		else if (!plan.table().canOpen(plan.levels(), perk)) out.add("§cRequires " + HotmLore.needs(perk.name()));
		else if (plan.canUnlock(perk)) out.add("§eClick to unlock!");
		else {
			out.add("§cYou don't have enough §5Token of the");
			out.add("§5Mountain§c!");
		}
	}

	private static void upgrade(List<String> out, HotmPlan plan, Perk perk, int level, HotmWorth.Gain gain) {
		out.add("§a=====[ §a§lUPGRADE §a]=====");
		out.add(level(perk, level));
		out.add("");
		List<String> gives = gives(plan, perk, level);
		if (!gives.isEmpty()) {
			out.addAll(gives);
			out.add("");
		}
		out.add("§7Cost");
		out.add(powder(perk, perk.cost(level)));
		if (gain != null) out.add("§7Adds / h " + gain(gain));
		out.add("");
	}

	public static List<String> left(HotmPlan plan, HotmPlan.Changes changes) {
		List<String> out = new ArrayList<>(List.of("§5Heart of the Mountain", "§8After this plan", ""));
		out.add("§7Token of the Mountain: §5" + (plan.now().tokens() - plan.tokens()));
		out.add("");
		for (String powder : POWDERS) {
			long left = changes.have().getOrDefault(powder, 0L) - changes.needs().getOrDefault(powder, 0L);
			out.add("§7" + ProgressionText.powderName(powder) + ": " + (left < 0 ? "§c" : ProgressionText.powderColour(powder)) + Format.number(left));
		}
		return out;
	}

	public static List<String> trees(String tree, String other) {
		List<String> out = new ArrayList<>(List.of("§aHeart of the Mountain Slot", "§7Current: §a" + ProgressionText.tree(tree)));
		if (other != null) out.addAll(List.of("", "§eClick for " + ProgressionText.tree(other) + "!"));
		return out;
	}
}
