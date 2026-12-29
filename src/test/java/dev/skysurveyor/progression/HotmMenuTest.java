package dev.skysurveyor.progression;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HotmMenuTest {
	private static final HotmTree TREE = HotmTree.defaults();
	private static final HotmNow REAL = HotmTreeTest.read();
	private static final Map<String, Integer> TOP = names(MenuScanTest.top());
	private static final Map<String, Integer> BOTTOM = names(bottom());

	static Map<Integer, String> slots(JsonObject screen) {
		Map<Integer, String> out = new LinkedHashMap<>();
		for (JsonElement e : screen.getAsJsonArray("slots")) {
			JsonObject s = e.getAsJsonObject();
			out.put(s.get("slot").getAsInt(), TextPatterns.clean(s.get("name").getAsString()).strip());
		}
		return out;
	}

	private static Map<String, Integer> names(JsonObject screen) {
		Map<String, Integer> out = new LinkedHashMap<>();
		slots(screen).forEach((slot, name) -> out.put(name, slot));
		return out;
	}

	private static HotmPlan plan(String perk, int level) {
		Map<String, Integer> levels = new LinkedHashMap<>(REAL.levels());
		if (level == 0) levels.remove(perk);
		else levels.put(perk, level);
		HotmNow now = new HotmNow(levels, Map.of("token", 1L, "mithril", 1L << 40, "gemstone", 1L << 40, "glacite", 1L << 40), TREE.spent(levels), true, REAL.off(),
				10);
		return HotmPlan.of(TREE, now, REAL.levels());
	}

	private static HotmMenu.Shown shown(HotmPlan plan, JsonObject screen) {
		return HotmMenu.of(TextPatterns.defaults(), plan, plan.changes(s -> 0), null, slots(screen));
	}

	private static JsonObject bottom() {
		return OwnedTest.screen("Heart of the Mountain", "2026-12-14");
	}

	@Test
	void perkOnScreen() {
		HotmMenu.Shown shown = shown(plan("Crystalline", 40), MenuScanTest.top());
		assertEquals(TOP.get("Crystalline"), shown.slot());
		assertEquals(List.of("§eCrystalline", "§f40 §7to §f50", HotmText.powder(TREE.perk("Crystalline"), TREE.perk("Crystalline").cost(40, 50))), shown.lines());
		assertEquals(BOTTOM.get("Mining Speed"), shown(plan("Mining Speed", 49), bottom()).slot());
	}

	@Test
	void arrowWhenItIsOnTheOtherPart() {
		HotmMenu.Shown up = shown(plan("Crystalline", 40), bottom());
		assertEquals(BOTTOM.get("Scroll Up"), up.slot());
		assertEquals("§7Tier " + TREE.perk("Crystalline").tier(), up.lines().getLast());
		HotmMenu.Shown down = shown(plan("Mining Speed", 49), MenuScanTest.top());
		assertEquals(TOP.get("Scroll Down"), down.slot());
	}

	@Test
	void whatIsOnScreenGoesBeforeAScroll() {
		HotmNow now = plan("Crystalline", 40).now();
		Map<String, Integer> levels = new LinkedHashMap<>(now.levels());
		levels.put("Mining Speed", 49);
		for (long mithril : new long[] {1L << 40, 0}) {
			HotmNow both = new HotmNow(levels, Map.of("token", 0L, "mithril", mithril, "glacite", 1L << 40, "gemstone", 1L << 40), TREE.spent(levels), true, REAL.off(), 10);
			HotmPlan plan = HotmPlan.of(TREE, both, REAL.levels());
			assertEquals("Crystalline", shown(plan, MenuScanTest.top()).name());
			assertEquals(mithril > 0 ? "Mining Speed" : "Scroll Up", shown(plan, bottom()).name());
		}
	}

	@Test
	void unlockShowsItsToken() {
		assertEquals(List.of("§eCrystalline", "§f1 §7token"), shown(plan("Crystalline", 0), MenuScanTest.top()).lines());
	}

	@Test
	void quietWhenItDoesNotFit() {
		HotmPlan plan = plan("Crystalline", 40);
		Map<Integer, String> moved = slots(MenuScanTest.top());
		moved.put(TOP.get("Crystalline"), "Mining Speed");
		assertNull(HotmMenu.of(TextPatterns.defaults(), plan, plan.changes(s -> 0), null, moved));
		assertNull(HotmMenu.of(TextPatterns.defaults(), plan, plan.changes(s -> 0), null, Map.of()));
		moved.remove(TOP.get("Crystalline"));
		HotmPlan last = plan("Crystalline", 49);
		assertEquals(HotmMenu.NO_SLOT, HotmMenu.of(TextPatterns.defaults(), last, last.changes(s -> 0), null, moved).slot());
		assertEquals(TOP.get("Crystalline"), HotmMenu.of(TextPatterns.defaults(), plan, plan.changes(s -> 0), null, moved).slot());
		HotmPlan same = HotmPlan.of(TREE, REAL, REAL.levels());
		assertNull(shown(same, bottom()));
	}

	@Test
	void resetHasNoOutline() {
		HotmPlan plan = HotmPlan.of(TREE, REAL, REAL.levels()).down(TREE.perk("Crystalline"), 1);
		assertEquals(new HotmMenu.Shown(HotmMenu.NO_SLOT, null, List.of("§cNeeds a reset")), shown(plan, bottom()));
	}
}
