package dev.skysurveyor.progression;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.HotmCode.State;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotmCodeTest {
	private static final HotmTree TREE = HotmTree.defaults();
	private static final String SMALL = "SVHOTM1-MS50MF3OS-D7";

	private static State state(String text) {
		return HotmCode.read(TREE, text).state();
	}

	@Test
	void wholeTreeThereAndBackInOneChatLine() {
		Map<String, Integer> levels = new LinkedHashMap<>(HotmWorthTest.HALF);
		String code = HotmCode.write(TREE, levels);
		levels.remove("Core of the Mountain");
		assertEquals(levels, HotmCode.read(TREE, "try this: " + code + " (gems)").levels());
		assertTrue(code.length() < 150, code);
		Map<String, Integer> all = new LinkedHashMap<>();
		for (HotmTree.Perk p : TREE.perks()) {
			if (p.kind() != HotmTree.Kind.CORE) all.put(p.name(), p.max());
		}
		assertEquals(all, HotmCode.read(TREE, HotmCode.write(TREE, all)).levels());
	}

	@Test
	void everyPerkHasItsOwnTwoLetters() {
		Set<String> codes = new HashSet<>();
		for (HotmTree.Perk p : TREE.perks()) assertTrue(p.code().matches("[A-Z]{2}") && codes.add(p.code()), p.name());
	}

	// codes players shared have to stay readable
	@Test
	void sharedCodeStaysTheSame() {
		Map<String, Integer> levels = Map.of("Mining Speed", 50, "Mining Fortune", 3, "Old-School", 1);
		assertEquals(SMALL, HotmCode.write(TREE, levels));
		assertEquals(levels, HotmCode.read(TREE, SMALL).levels());
	}

	@Test
	void brokenCodes() {
		assertEquals(State.NONE, state(""));
		assertEquals(State.NONE, state("H1CgYuZAAAZAMCAAMAAgOYAgMoAAACFAAAAgAAAAAAZABkAAMAAGQoAgMAAwBkyAEUZGQA"));
		for (int cut = 8; cut < SMALL.length(); cut++) assertEquals(State.CUT_OFF, state(SMALL.substring(0, cut)), SMALL.substring(0, cut));
		assertEquals(State.CUT_OFF, state(SMALL.replace("50", "40")));
		assertEquals(State.NEWER, state("SVHOTM2-whatever"));
		assertEquals(State.NEWER, state("SVHOTM1-MS50ZZ4-C4"));
	}
}
