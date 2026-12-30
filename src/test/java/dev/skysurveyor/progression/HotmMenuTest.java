package dev.skysurveyor.progression;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
	private static final HotmMenu.Bought NOTHING_NEW = (slot, perk) -> -1;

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
		return shown(plan, slots(screen), NOTHING_NEW);
	}

	private static HotmMenu.Shown shown(HotmPlan plan, Map<Integer, String> slots, HotmMenu.Bought bought) {
		return HotmMenu.of(TextPatterns.defaults(), plan, plan.changes(s -> 0), null, slots, bought);
	}

	private static HotmPlan plan(Map<String, Integer> lower) {
		Map<String, Integer> levels = new LinkedHashMap<>(REAL.levels());
		lower.forEach((perk, level) -> {
			if (level == 0) levels.remove(perk);
			else levels.put(perk, level);
		});
		HotmNow now = new HotmNow(levels, Map.of("token", (long) lower.size(), "mithril", 1L << 40, "gemstone", 1L << 40, "glacite", 1L << 40),
				TREE.spent(levels), true, REAL.off(), 10);
		return HotmPlan.of(TREE, now, REAL.levels());
	}

	private static HotmMenu.Mark top(String name) {
		return new HotmMenu.Mark(TOP.get(name), name);
	}

	private static HotmMenu.Mark bottom(String name) {
		return new HotmMenu.Mark(BOTTOM.get(name), name);
	}

	private static JsonObject bottom() {
		return OwnedTest.screen("Heart of the Mountain", "2026-12-14");
	}

	@Test
	void perkOnScreen() {
		HotmMenu.Shown shown = shown(plan("Crystalline", 40), MenuScanTest.top());
		assertEquals(top("Crystalline"), shown.next());
		assertNull(shown.then());
		assertEquals(List.of("§aCrystalline", "§f40 §7to §f50", HotmText.powder(TREE.perk("Crystalline"), TREE.perk("Crystalline").cost(40, 50))), shown.lines());
		assertEquals(bottom("Mining Speed"), shown(plan("Mining Speed", 49), bottom()).next());
	}

	@Test
	void arrowWhenItIsOnTheOtherPart() {
		HotmMenu.Shown up = shown(plan("Crystalline", 40), bottom());
		assertEquals(bottom("Scroll Up"), up.next());
		assertEquals("§7Tier " + TREE.perk("Crystalline").tier(), up.lines().getLast());
		HotmMenu.Shown down = shown(plan("Mining Speed", 49), MenuScanTest.top());
		assertEquals(top("Scroll Down"), down.next());
	}

	@Test
	void whatIsOnScreenGoesBeforeAScroll() {
		HotmNow now = plan("Crystalline", 40).now();
		Map<String, Integer> levels = new LinkedHashMap<>(now.levels());
		levels.put("Mining Speed", 49);
		for (long mithril : new long[] {1L << 40, 0}) {
			HotmNow both = new HotmNow(levels, Map.of("token", 0L, "mithril", mithril, "glacite", 1L << 40, "gemstone", 1L << 40), TREE.spent(levels), true, REAL.off(), 10);
			HotmPlan plan = HotmPlan.of(TREE, both, REAL.levels());
			assertEquals("Crystalline", shown(plan, MenuScanTest.top()).next().name());
			assertEquals(mithril > 0 ? "Mining Speed" : "Scroll Up", shown(plan, bottom()).next().name());
		}
	}

	@Test
	void theClickAfterTheNextOne() {
		HotmMenu.Shown shown = shown(plan(Map.of("Crystalline", 40, "Vanguard Seeker", 40)), MenuScanTest.top());
		assertEquals(Set.of(top("Crystalline"), top("Vanguard Seeker")), Set.of(shown.next(), shown.then()));
		assertEquals("§e" + shown.then().name(), shown.lines().getLast());
	}

	@Test
	void anUnlockedPerkIsNotTwoStepsOnOneSlot() {
		HotmPlan plan = plan(Map.of("Crystalline", 0, "Vanguard Seeker", 40));
		HotmMenu.Shown shown = shown(plan, MenuScanTest.top());
		assertEquals(top("Crystalline"), shown.next());
		assertEquals(top("Vanguard Seeker"), shown.then());
	}

	@Test
	void theArrowComesAfterTheLastPerkOnScreen() {
		HotmMenu.Shown shown = shown(plan(Map.of("Crystalline", 40, "Mining Speed", 49)), MenuScanTest.top());
		assertEquals(top("Crystalline"), shown.next());
		assertEquals(top("Scroll Down"), shown.then());
		assertEquals("§eMining Speed §7Tier 1", shown.lines().getLast());
	}

	@Test
	void aClickMovesTheMarksOnBeforeTheMenuIsRead() {
		HotmPlan plan = plan(Map.of("Crystalline", 0, "Vanguard Seeker", 49));
		assertEquals(top("Vanguard Seeker"), shown(plan, MenuScanTest.top()).then());
		Map<Integer, String> held = slots(MenuScanTest.top());
		held.remove(TOP.get("Crystalline"));
		// one unlock clicked, its levels are still to buy
		assertEquals(top("Crystalline"), shown(plan("Crystalline", 48), held, NOTHING_NEW).next());
		HotmPlan last = plan(Map.of("Crystalline", 49, "Vanguard Seeker", 49));
		String first = shown(last, MenuScanTest.top()).next().name();
		String second = first.equals("Crystalline") ? "Vanguard Seeker" : "Crystalline";
		Map<Integer, String> clicked = slots(MenuScanTest.top());
		clicked.remove(TOP.get(first));
		assertEquals(top(second), shown(last, clicked, NOTHING_NEW).next());
		assertEquals(top(second), shown(last, slots(MenuScanTest.top()), (slot, perk) -> perk.equals(first) ? 50 : 49).next());
		assertNull(shown(last, slots(MenuScanTest.top()), (slot, perk) -> 50));
	}

	@Test
	void unlockShowsItsToken() {
		assertEquals(List.of("§aCrystalline", "§f1 §7token"), shown(plan("Crystalline", 0), MenuScanTest.top()).lines());
	}

	@Test
	void quietWhenItDoesNotFit() {
		HotmPlan plan = plan("Crystalline", 40);
		Map<Integer, String> moved = slots(MenuScanTest.top());
		moved.put(TOP.get("Crystalline"), "Mining Speed");
		assertNull(shown(plan, moved, NOTHING_NEW));
		assertNull(shown(plan, Map.of(), NOTHING_NEW));
		moved.remove(TOP.get("Crystalline"));
		assertNull(shown(plan("Crystalline", 49), moved, NOTHING_NEW));
		assertEquals(top("Crystalline"), shown(plan, moved, NOTHING_NEW).next());
		HotmPlan same = HotmPlan.of(TREE, REAL, REAL.levels());
		assertNull(shown(same, bottom()));
	}

	@Test
	void resetHasNoOutline() {
		HotmPlan plan = HotmPlan.of(TREE, REAL, REAL.levels()).down(TREE.perk("Crystalline"), 1);
		assertEquals(new HotmMenu.Shown(null, null, List.of("§cNeeds a reset")), shown(plan, bottom()));
	}
}
