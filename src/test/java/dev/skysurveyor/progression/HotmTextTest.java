package dev.skysurveyor.progression;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;
import dev.skysurveyor.progression.HotmWorth.Gain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotmTextTest {
	private static final HotmTree TREE = HotmTree.defaults();

	private static List<String> tip(HotmPlan plan, String perk) {
		return HotmText.perk(plan, HotmWorth.NONE, TREE.perk(perk));
	}

	private static String plain(String line) {
		return TextPatterns.clean(line.replaceAll("[\ue000-\uf8ff]", "")).replaceAll("\\s+", " ").strip();
	}

	@Test
	void everyPerkHasText() {
		for (Perk p : TREE.perks()) {
			int level = p.kind() == Kind.CORE || p.kind() == Kind.ABILITY ? 10 : 1;
			assertFalse(HotmLore.text(TreeKind.HOTM, p.name(), level).isEmpty(), p.name());
			for (String line : HotmLore.text(TreeKind.HOTM, p.name(), level)) assertFalse(line.contains("{") || line.contains("Resets in"), p.name() + ": " + line);
			String needs = HotmLore.needs(TreeKind.HOTM, p.name());
			if (needs != null) assertTrue(TREE.around(p).contains(TREE.perk(needs)), p.name() + " needs " + needs);
		}
		assertEquals(List.of(), HotmLore.text(TreeKind.HOTM, "Quick Forge", 2));
		assertEquals(List.of(), HotmLore.text(TreeKind.HOTM, "Core of the Mountain", 4));
	}

	@Test
	void sameTextAsTheMenu() {
		int checked = 0;
		for (JsonObject screen : List.of(OwnedTest.screen("Heart of the Mountain", "2026-12-14"), MenuScanTest.top())) {
			for (JsonElement e : screen.getAsJsonArray("slots")) {
				JsonObject slot = e.getAsJsonObject();
				Perk perk = TREE.perk(plain(slot.get("name").getAsString()));
				if (perk == null || slot.get("slot").getAsInt() >= 45 || perk.kind() != Kind.LEVELS) continue;
				List<String> lore = slot.getAsJsonArray("lore").asList().stream().map(l -> plain(l.getAsString())).toList();
				int level = Integer.parseInt(lore.getFirst().replaceAll("Level (\\d+).*", "$1"));
				String mine = plain(String.join(" ", HotmLore.text(TreeKind.HOTM, perk.name(), level)));
				String menu = plain(String.join(" ", lore.subList(2, lore.size())));
				assertTrue(menu.startsWith(mine), perk.name() + ": " + menu + " / " + mine);
				checked++;
			}
		}
		assertTrue(checked > 25, "checked " + checked);
	}

	@Test
	void plannedLevels() {
		HotmPlan plan = HotmWorthTest.plan(Set.of(), "Speedy Mineman");
		HotmWorth worth = new HotmWorth(null, Map.of("Speedy Mineman", new Gain(310_000, false)), Map.of(), Map.of());
		assertEquals(List.of("§aSpeedy Mineman", "§7Level 50", "", "§7Grants §6+2,000 Mining Speed§7.", "", "§e=====[ §e§lPLAN §e]=====",
				"§7Level 41 §8to §750", "§d2,039,597 Gemstone Powder", "§7Adds / h §a+310k"), HotmText.perk(plan, worth, TREE.perk("Speedy Mineman")));
	}

	@Test
	void nextLevelAndLocked() {
		HotmPlan plan = HotmWorthTest.plan(Set.of());
		assertEquals(List.of("§eSpeedy Mineman", "§7Level 41§8/50", "", "§7Grants §6+1,640 Mining Speed§7.", "", "§a=====[ §a§lUPGRADE §a]=====",
				"§7Level 42§8/50", "", "§7Grants §6+1,680 Mining Speed§7.", "", "§7Cost", "§d168,693 Gemstone Powder", "", "§a§lENABLED"),
				tip(plan, "Speedy Mineman"));
		assertEquals("§cRequires Pickobulus", tip(plan, "Quick Forge").getLast());
		assertEquals("§5Mountain§c!", tip(plan, "Strong Arm").getLast());
		assertEquals("§eClick to unlock!", tip(plan.down(TREE.perk("Mineshaft Mayhem"), 1), "Rags to Riches").getLast());
	}

	@Test
	void takenOutAndOff() {
		HotmPlan plan = HotmWorthTest.plan(Set.of("Warm Heart"));
		assertEquals("§c§lDISABLED", tip(plan, "Warm Heart").getLast());
		assertEquals("§cWarm Heart", tip(plan, "Warm Heart").getFirst());
		assertEquals("§c§lTAKEN OUT", tip(plan.down(TREE.perk("Metal Head"), 20), "Metal Head").getLast());
		assertEquals("§cLevel 20 §8to §c5", tip(plan.down(TREE.perk("Metal Head"), 15), "Metal Head").getLast());
	}

	@Test
	void leftAfterThePlan() {
		HotmPlan plan = HotmWorthTest.plan(Set.of(), "Mining Speed");
		List<String> left = HotmText.left(plan, plan.changes(s -> 0));
		assertEquals("§7Token of the Mountain: §50", left.get(3));
		assertEquals("§7Mithril Powder: §2" + String.format(Locale.ROOT, "%,d", 12_342_571 - TREE.perk("Mining Speed").cost(1, 50)), left.get(5));
		assertEquals("§7Glacite Powder: §b50,301,802", left.getLast());
	}
}
