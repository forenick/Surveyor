package dev.skysurveyor.hud;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudValue.Group;
import dev.skysurveyor.hud.HudValue.Range;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValueListingTest {
	@Test
	void addLineHidesPeriodsOfShafts() {
		List<HudValue> session = ValueListing.addLine(Group.SESSION, "");
		assertTrue(session.contains(HudValue.SESSION_SHAFTS));
		assertFalse(session.contains(HudValue.SHAFTS_TODAY), "a period of shafts, not its own row");
		assertEquals(HudValue.listed().stream().filter(v -> v.group() == Group.SESSION && v.inAddLine()).toList(), session,
				"listed order");
	}

	@Test
	void efficiencyListedUnderSpawn() {
		assertEquals(List.of(HudValue.SPAWN_TIMER, HudValue.AVERAGE_SPAWN, HudValue.EFFICIENCY),
				ValueListing.addLine(Group.SPAWN, "").subList(0, 3), "next to the spawn timer");
		assertFalse(ValueListing.addLine(Group.OTHER, "").contains(HudValue.EFFICIENCY));
		assertTrue(ValueListing.tags(Group.SPAWN, "").contains(HudValue.EFFICIENCY), "value list too");
		assertEquals(Group.OTHER, HudValue.EFFICIENCY.group());
		assertFalse(HudValue.EFFICIENCY.followsShaft(Range.SESSION));
	}

	@Test
	void valueListHasTagsOnly() {
		assertFalse(ValueListing.tags(Group.MONEY, "").contains(HudValue.DROPS));
		assertTrue(ValueListing.tags(Group.MONEY, "").contains(HudValue.COINS));
		assertTrue(ValueListing.tags(Group.SESSION, "").contains(HudValue.SHAFTS_TODAY), "own tag in the list");
	}

	@Test
	void searchByTagIdOrName() {
		assertEquals(List.of(HudValue.SHAFT_COLD), ValueListing.tags(Group.SHAFT, "cold"));
		assertTrue(ValueListing.tags(Group.SHAFT, "  COLD ").contains(HudValue.SHAFT_COLD), "trimmed, any case");
		assertTrue(ValueListing.matches(HudValue.SHAFT_COLD, "shaft_cold"), "old id");
		assertTrue(ValueListing.matches(HudValue.SESSION_SHAFTS, "shafts"));
		assertFalse(ValueListing.matches(HudValue.TPS, "cold"));
		assertTrue(ValueListing.tags(Group.GAME, "nothing like this").isEmpty());
	}

	@Test
	void findsTheLinesOfAValue() {
		Box box = new Box();
		Line shafts = Line.of(HudValue.SESSION_SHAFTS.periods().getLast());
		box.lines.add(new Line(HudValue.TPS));
		box.lines.add(new Line(HudValue.SHAFTS_TODAY));
		box.lines.add(shafts);
		assertEquals(1, ValueListing.lines(box, HudValue.TPS).size());
		assertEquals(2, ValueListing.lines(box, HudValue.SESSION_SHAFTS).size(), "shafts today is a period of shafts");
		assertTrue(ValueListing.lines(box, HudValue.COINS).isEmpty());
		assertTrue(ValueListing.has(box, shafts.period()));
		assertFalse(ValueListing.has(box, HudValue.COINS.period(Range.SESSION)));
	}
}
