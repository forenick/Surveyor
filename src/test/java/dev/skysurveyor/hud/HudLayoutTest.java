package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.hud.HudLayout.Anchor;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudValue.Range;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudLayoutTest {
	@Test
	void layoutSurvivesTheFile() {
		HudLayout layout = HudLayout.defaults();
		layout.boxes.get(0).labelColor = "b";
		layout.boxes.get(0).lines.get(1).shown = false;
		HudLayout read = HudLayout.fromJson(layout.toJson());
		assertEquals(layout.toJson(), read.toJson());
	}

	@Test
	void anchorsPlaceBoxesFromTheirEdge() {
		assertEquals(4, Anchor.START.start(0, 60, 480));
		assertEquals(416, Anchor.END.start(0, 60, 480), "right edge on the margin");
		assertEquals(210, Anchor.MIDDLE.start(0, 60, 480));
		assertEquals(4, Anchor.START.start(-50, 60, 480), "kept inside the margin");
		for (Anchor anchor : Anchor.values()) {
			assertEquals(100, anchor.start(anchor.offset(100, 60, 480), 60, 480), anchor + " round trip");
		}
		assertEquals(416 + 60, Anchor.END.start(0, 60, 480) + 60);
		assertEquals(386 + 90, Anchor.END.start(0, 90, 480) + 90);
		assertEquals(Anchor.START, Anchor.forPosition(10, 60, 480));
		assertEquals(Anchor.MIDDLE, Anchor.forPosition(200, 60, 480));
		assertEquals(Anchor.END, Anchor.forPosition(400, 60, 480));
	}

	@Test
	void visibility() {
		Box box = new Box();
		assertTrue(box.visible(true, false));
		assertTrue(box.visible(false, true));
		assertFalse(box.visible(false, false));
		box.showInMines = false;
		assertFalse(box.visible(true, false));
		assertTrue(box.visible(true, true), "a shaft counts as a shaft, not as the mines");
		box.showElsewhere = true;
		assertTrue(box.visible(false, false));
	}

	@Test
	void movesLinesToAGap() {
		Box box = HudLayout.defaults().boxes.get(2);
		box.lines.subList(4, box.lines.size()).clear();
		List<String> start = box.lines.stream().map(l -> l.value).toList();
		box.moveLine(0, 2);
		assertEquals(List.of(start.get(1), start.get(0), start.get(2), start.get(3)), box.lines.stream().map(l -> l.value).toList());
		box.moveLine(3, 0);
		assertEquals(List.of(start.get(3), start.get(1), start.get(0), start.get(2)), box.lines.stream().map(l -> l.value).toList());
		box.moveLine(1, 4);
		assertEquals(start.get(1), box.lines.getLast().value, "the gap below the last line");
		List<String> before = box.lines.stream().map(l -> l.value).toList();
		box.moveLine(1, 1);
		box.moveLine(1, 2);
		box.moveLine(0, 9);
		assertEquals(before, box.lines.stream().map(l -> l.value).toList(), "dropping on itself or out of range does nothing");
	}

	@Test
	void turningAdvancedOnStartsFromThePreset() {
		Box box = HudLayout.presets().get(2).box().get();
		box.lines.add(new Line(HudValue.SHAFT_COLD));
		Line cold = box.lines.getLast();
		assertFalse(cold.readyRule, "presets and new lines have no rules on");
		cold.settle(box);
		cold.advanced = true;
		assertEquals(List.of("{cold} <= -80 &c", "{cold} <= -50 &e"), cold.colorRules);
		assertEquals("Cold: &b{cold}", cold.text);
		Line coins = new Line(HudValue.COINS);
		coins.settle(new Box());
		assertEquals(List.of(), coins.colorRules, "coins have no preset");
		cold.text = "x {cold}";
		cold.colorRules = new ArrayList<>(List.of("{cold} < 0 &a"));
		cold.advanced = false;
		cold.settle(box);
		assertEquals("x {cold}", cold.text, "kept text stays");
		assertEquals(List.of("{cold} < 0 &a"), cold.colorRules, "kept rules stay");
		cold.resetAdvanced(box);
		assertEquals("Cold: &b{cold}", cold.text);
		assertEquals(List.of("{cold} <= -80 &c", "{cold} <= -50 &e"), cold.colorRules);
	}

	@Test
	void showAsIsKeptAndOnlyWrittenWhenSet() {
		HudLayout plain = HudLayout.defaults();
		plain.boxes.forEach(b -> b.lines.forEach(l -> l.showAs = null));
		String old = plain.toJson();
		assertFalse(old.contains("showAs"), "null isn't written");
		HudLayout layout = HudLayout.fromJson(old);
		Line pity = new Line(HudValue.PITY);
		pity.showAs(HudLayout.ShowAs.BOTH);
		layout.boxes.getFirst().lines.add(pity);
		Line odd = new Line(HudValue.FPS);
		odd.showAs = "sparkline";
		layout.boxes.getFirst().lines.add(odd);
		String json = layout.toJson();
		assertEquals(json, HudLayout.fromJson(json).toJson(), "round trip, unknown kept");
		Line read = HudLayout.fromJson(json).boxes.getFirst().lines.get(layout.boxes.getFirst().lines.size() - 2);
		assertEquals(HudLayout.ShowAs.BOTH, read.showAs());
		assertEquals(HudLayout.ShowAs.TEXT, odd.showAs(), "unknown draws as text");
		odd.showAs = "graph";
		assertEquals(HudLayout.ShowAs.TEXT, odd.showAs(), "fps has no graph");
		pity.showAs(HudLayout.ShowAs.TEXT);
		assertNull(pity.showAs, "text = not written");
	}

	@Test
	void newLinesGetTheirOwnColourAndLabel() {
		assertEquals("6", new Line(HudValue.COINS).valueColor);
		assertEquals("b", new Line(HudValue.SHAFT_COLD).valueColor);
		assertNull(new Line(HudValue.FPS).valueColor, "follows the box");
		assertNull(new Line().valueColor, "read lines keep what the file says");
		assertEquals("f", new Box().valueColor, "boxes stay white");

		Line coins = new Line(HudValue.COINS);
		coins.setRange(Range.ALL_TIME);
		assertEquals("Coins all-time: ", coins.prefix, "an untyped label follows the range");
		coins.setRange(Range.PER_HOUR);
		assertEquals("Coins/h: ", coins.prefix, "/h in the label");
		assertEquals("Coins/shaft all-time: ", HudValue.COINS_PER_SHAFT.defaultPrefix(Range.ALL_TIME));
		assertFalse(HudValue.FPS.hasFormatChoice(), "144 is 144 in every format");
		assertTrue(HudValue.COINS.hasFormatChoice());
		coins.prefix = "Money: ";
		coins.setRange(Range.ALL_TIME);
		assertEquals("Money: ", coins.prefix, "a typed label stays");
		Line powder = new Line(HudValue.SESSION_POWDER, "Powder: ", true, 0);
		powder.setRange(Range.ALL_TIME);
		assertEquals("Shaft powder all-time: ", powder.prefix, "an old default label follows too");
		Line perShaft = new Line(HudValue.COINS_PER_SHAFT, "All-time avg/shaft: ", true, 0);
		perShaft.setRange(Range.SESSION);
		assertEquals("Coins/shaft: ", perShaft.prefix);
	}
}
