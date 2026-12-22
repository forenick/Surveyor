package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.hud.HudData.SessionTotals;
import dev.skysurveyor.hud.HudData.Totals;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudValue.Range;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudRulesTest {
	@Test
	void oldRulesShowAsAdvancedAndLookTheSame() {
		Box box = HudLayout.defaults().boxes.get(1);
		box.valueBold = true;
		Line spawn = box.lines.getFirst();
		assertFalse(spawn.advancedMode());
		assertEquals("§7Spawn: §f§l1:42", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		spawn.readyRule = true;
		assertTrue(spawn.advancedMode(), "an old ticked ready rule");
		assertEquals(List.of("{spawn} > {avg_spawn} &c"), spawn.advancedRules());
		assertEquals(HudFixtures.visible("§7Spawn: §c§l1:42"), HudFixtures.visible(HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst()),
				"1:42 is above the 1:25 average");
		HudLayout.ColorRule fast = new HudLayout.ColorRule();
		fast.when = HudLayout.ColorRule.When.UNDER;
		fast.value = 120;
		fast.color = "a";
		spawn.rules = new ArrayList<>(List.of(fast));
		assertEquals(List.of("{spawn} < 2:00 &a", "{spawn} > {avg_spawn} &c"), spawn.advancedRules(), "own rules first");
		assertEquals(HudFixtures.visible("§7Spawn: §a§l1:42"), HudFixtures.visible(HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst()));
		assertEquals("Spawn: &v{spawn}", spawn.advancedText(box), "starts as the line looked");

		spawn.settle(box);
		assertTrue(spawn.advanced);
		assertFalse(spawn.readyRule);
		assertNull(spawn.rules);
		assertEquals(List.of("{spawn} < 2:00 &a", "{spawn} > {avg_spawn} &c"), spawn.colorRules, "1st edit writes them out");
		assertEquals("Spawn: &v{spawn}", spawn.text);

		spawn.text = "&8» &e&l{spawn} &7avg {avg_spawn} {spawn:seconds}";
		assertEquals("§7§8» §e§l§a§l1:42§e§l §7avg 1:25 §a102s§7", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(),
				"the rule colours its value in any format, the rest keeps its colour");
		spawn.advanced = false;
		assertEquals("§7Spawn: §f§l1:42", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(), "Easy again, rules kept but off");
		assertTrue(spawn.colorRules.size() == 2 && spawn.text != null);
	}

	@Test
	void ruleAgainstAnotherValue() {
		Box box = new Box();
		Line spawn = new Line(HudValue.SPAWN_TIMER);
		box.lines.add(spawn);
		spawn.advanced = true;
		spawn.text = "{spawn}";
		spawn.colorRules = List.of("{spawn} > {avg_spawn} &6");
		assertEquals("§7§61:42§7", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(), "example 1:42 is over the 1:25 average");
		spawn.colorRules = List.of("{spawn} < {avg_spawn} &6");
		assertEquals("§71:42", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		spawn.colorRules = List.of("{spawn} > {avg_spawn} &6");
		HudData noAverage = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, 102_000L, null, 0, ShaftNames.defaults());
		assertEquals("§71:42", HudFixtures.lines(box, noAverage, false).getFirst(), "no average yet, rule skipped");
		assertTrue(HudBoxText.isLimitTag(" {session_powder:all_time} ", HudValue.SESSION_POWDER));
		assertTrue(HudBoxText.isLimitTag("{shafts_per_hour}", HudValue.SESSION_SHAFTS), "counts vs decimals is fine");
		assertFalse(HudBoxText.isLimitTag("{shaft_type}", HudValue.SESSION_POWDER), "text values cant be compared");
		assertFalse(HudBoxText.isLimitTag("{session_powder}", HudValue.SHAFT_COLD), "cold vs powder makes no sense");
		assertFalse(HudBoxText.isLimitTag("{average_spawn}", HudValue.FPS), "secs vs a count neither");
		assertFalse(HudBoxText.isLimitTag("{nope}", HudValue.FPS));
		assertFalse(HudBoxText.isLimitTag("90", HudValue.FPS));
	}

	@Test
	void coldThresholds() {
		List<HudRules.Rule> rules = HudRules.parse(HudRules.preset(HudValue.SHAFT_COLD));
		for (int[] c : new int[][] {{-49, 0}, {-50, 'e'}, {-79, 'e'}, {-80, 'c'}, {-99, 'c'}}) {
			HudData data = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
					.cold(c[0]);
			assertEquals(c[1] == 0 ? null : String.valueOf((char) c[1]), HudRules.colors(rules, HudBoxText.values(data, false)).get("cold"),
					"cold " + c[0]);
		}
	}

	@Test
	void oldFreeTextRuleFollowsTheRangeInItsText() {
		Line powder = new Line(HudValue.SESSION_POWDER);
		powder.valueColor = null;
		HudLayout.ColorRule big = new HudLayout.ColorRule();
		big.value = 1_000_000;
		powder.rules = new ArrayList<>(List.of(big));
		Box box = new Box();
		box.lines.add(powder);
		assertEquals("§7Shaft powder: §f43,436", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(), "the session is under 1M");
		powder.advanced = true;
		powder.text = "Powder {session_powder:all_time} ({session_powder})";
		assertEquals(Range.ALL_TIME, HudBoxText.ruleRange(powder));
		assertEquals(List.of("{shaft_powder:all_time} > 1000000 &c"), powder.advancedRules());
		assertEquals("§7Powder §c1,204,310§7 (43,436)", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(),
				"the first tag of the line's value sets the range the rule looks at and colours");
		powder.text = "Powder {shaft_type}";
		assertEquals(Range.SESSION, HudBoxText.ruleRange(powder), "no tag of its own: the line's range");
	}

	@Test
	void timeRulesCompareTheShownSeconds() {
		List<HudRules.Rule> rules = HudRules.parse(List.of("{spawn} > 1:30 &c"));
		HudData at90 = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, 90_900L, null, 0, ShaftNames.defaults());
		assertNull(HudRules.colors(rules, HudBoxText.values(at90, false)).get("spawn"), "1:30.9 shows as 1:30, which isn't over 1:30");
		HudData at91 = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, 91_000L, null, 0, ShaftNames.defaults());
		assertEquals("c", HudRules.colors(rules, HudBoxText.values(at91, false)).get("spawn"));
	}
}
