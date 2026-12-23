package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuyOrderTest {
	private static PlanStep step(String name, double gain) {
		Valued v = new Valued(gain, 1.0, null, null, Map.of(), List.of(), Map.of());
		return new PlanStep(new Row(null, 0, name, "", null, null, null, v, List.of(), false, List.of(), null, null, false, false), 0, 0, null);
	}

	// a recomb needs a gem before it to add something, a chip needs the recomb
	private static List<PlanStep> replay(List<String> order) {
		List<PlanStep> out = new ArrayList<>();
		boolean gem = false;
		boolean recomb = false;
		for (String name : List.copyOf(order)) {
			if (name.equals("chip") && !recomb) {
				order.remove(name);
				continue;
			}
			gem |= name.startsWith("gem");
			recomb |= name.equals("recomb");
			out.add(step(name, name.equals("recomb") && !gem ? 0 : 10));
		}
		return out;
	}

	private static int wasted(List<String> order, List<PlanStep> steps) {
		for (int i = 0; i < order.size() - 1; i++) {
			if (order.get(i).startsWith("gem") && order.subList(i + 1, order.size()).stream().anyMatch(n -> n.startsWith("gem"))) return i;
		}
		return -1;
	}

	private static BuyOrder<String> order() {
		return new BuyOrder<>(BuyOrderTest::replay, BuyOrderTest::wasted);
	}

	private static List<String> rows(String... raw) {
		return order().rows(new ArrayList<>(List.of(raw))).stream().map(s -> s.row().name()).toList();
	}

	@Test
	void aBuyThatAddsNothingYetWaits() {
		assertEquals(List.of("helmet", "boots", "gem 2", "recomb"), rows("gem 1", "recomb", "helmet", "boots", "gem 2"));
		assertEquals(List.of("helmet"), rows("recomb", "helmet"));
		assertEquals(List.of("recomb", "chip"), rows("recomb", "chip"));
		assertEquals(List.of("gem 1", "recomb"), rows("gem 1", "recomb"));
	}

	@Test
	void moreRoomWhenGemsFilledIt() {
		BuyOrder<String> order = order();
		List<String> raw = new ArrayList<>();
		for (int i = 0; i < 24; i++) raw.add("gem " + i);
		assertFalse(order.full(raw));
		raw.add("gem 24");
		assertFalse(order.full(raw));
		assertEquals(25, raw.size());
		for (int i = 0; i < 13; i++) raw.add("piece " + i);
		assertFalse(order.full(raw));
		raw.add("piece 13");
		for (int i = 0; i < 6; i++) raw.add("piece " + (14 + i));
		assertTrue(order.full(raw));
	}

	@Test
	void roomEndsSomewhere() {
		BuyOrder<String> order = order();
		List<String> raw = new ArrayList<>();
		while (!order.full(raw)) raw.add("gem " + raw.size());
		assertTrue(raw.size() <= 60, "raw buys " + raw.size());
	}
}
