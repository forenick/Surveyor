package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.google.gson.JsonParseException;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.hud.HudLayout.Anchor;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudValue.Range;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudRepairTest {
	@Test
	void repairsAHandEditedFile() {
		HudLayout read = HudLayout.fromJson("""
				{"boxes": [{"id": "mine", "labelColor": "z", "scale": 9, "anchorX": "SIDEWAYS",
				  "lines": [{"value": "nope"}, {"value": "spawn_timer", "format": -5}]}, null]}""");
		Box box = read.boxes.getFirst();
		assertEquals(1, read.boxes.size());
		assertEquals("7", box.labelColor);
		assertEquals(2, box.scale);
		assertEquals(Anchor.START, box.anchorX, "an unknown anchor becomes the default");
		assertTrue(box.showInShaft && box.showInMines && !box.showElsewhere, "shown in the mines and shafts by default");
		assertEquals(1, box.lines.size());
		assertEquals("Spawn: ", box.lines.getFirst().prefix);
		assertEquals(0, box.lines.getFirst().format);
		assertTrue(HudLayout.fromJson("{}").boxes.isEmpty(), "deleting every box is allowed");
		assertThrows(JsonParseException.class, () -> HudLayout.fromJson("[]"));
		assertThrows(JsonParseException.class, () -> HudLayout.fromJson("{\"boxes\": null}"));
	}

	@Test
	void convertsVersion1Positions() {
		HudLayout read = HudLayout.fromJson("""
				{"version": 1, "boxes": [{"id": "a", "x": 1.0, "y": 0.0}, {"id": "b", "x": 0.5, "y": 0.58},
				  {"id": "c", "x": 0.0, "y": 1.0}, {"id": "d", "x": 0.25, "y": 0.9}]}""");
		List<Box> boxes = read.boxes;
		assertEquals(List.of(Anchor.END, Anchor.START), List.of(boxes.get(0).anchorX, boxes.get(0).anchorY));
		assertEquals(List.of(0, 0), List.of(boxes.get(0).offsetX, boxes.get(0).offsetY), "edges convert exactly");
		assertEquals(List.of(Anchor.MIDDLE, Anchor.MIDDLE), List.of(boxes.get(1).anchorX, boxes.get(1).anchorY));
		assertEquals(0, boxes.get(1).offsetX);
		assertEquals(21, boxes.get(1).offsetY, "8% of the 262 usable pixels below the middle");
		assertEquals(List.of(Anchor.START, Anchor.END), List.of(boxes.get(2).anchorX, boxes.get(2).anchorY));
		assertEquals(List.of(118, 26), List.of(boxes.get(3).offsetX, boxes.get(3).offsetY));
		assertEquals(HudLayout.VERSION, read.version);
		assertFalse(read.toJson().contains("\"x\""), "the old fields aren't written back");
	}

	@Test
	void renamedBoxLeavesLaterBoxesTheirId() {
		HudLayout read = HudLayout.fromJson("{\"boxes\": [{\"id\": \"alerts\"}, {\"id\": \"box1\"}, "
				+ "{\"id\": \"child\", \"stickTo\": \"box1\", \"stickSide\": \"BELOW\"}]}");
		assertEquals(List.of("box2", "box1", "child"), read.boxes.stream().map(b -> b.id).toList());
		assertEquals("box1", read.boxes.getLast().stickTo);
	}

	@Test
	void repairsMissingAndDuplicateIds() {
		HudLayout read = HudLayout.fromJson("{\"boxes\": [{\"id\": \"box1\"}, {}, {\"id\": \"box1\"}, {\"id\": \" \"}]}");
		assertEquals(List.of("box1", "box2", "box3", "box4"), read.boxes.stream().map(b -> b.id).toList());
	}

	@Test
	void convertsVersion2Visibility() {
		HudLayout read = HudLayout.fromJson("""
				{"version": 2, "boxes": [{"id": "a", "visibility": "ALWAYS"}, {"id": "b", "visibility": "MINES"},
				  {"id": "c", "visibility": "IN_SHAFT"}, {"id": "d", "visibility": "OUTSIDE_SHAFT"}]}""");
		List<List<Boolean>> places = read.boxes.stream()
				.map(b -> List.of(b.showInShaft, b.showInMines, b.showElsewhere)).toList();
		assertEquals(List.of(List.of(true, true, true), List.of(true, true, false), List.of(true, false, false),
				List.of(false, true, false)), places);
		assertFalse(read.toJson().contains("visibility"), "the old field isn't written back");
	}

	@Test
	void linesGetARangeWhenRead() {
		HudLayout read = HudLayout.fromJson("""
				{"version": 3, "boxes": [{"id": "a", "lines": [{"value": "session_powder"},
				  {"value": "session_shafts", "range": "SHAFT"}, {"value": "session_corpse_fine", "range": "ALL_TIME"},
				  {"value": "spawn_timer", "range": "SESSION"}, {"value": "session_powder", "range": "SOMETIME"}]}]}""");
		assertNull(read.boxes.getFirst().lines.getFirst().range, "no range stays none, so the file stays the same");
		List<Range> ranges = read.boxes.getFirst().lines.stream().map(Line::range).toList();
		assertEquals(Arrays.asList(Range.SESSION, Range.SESSION, Range.ALL_TIME, null, Range.SESSION), ranges,
				"old lines were session values; a range the value doesn't have, or none at all, falls back");
		assertEquals(read.toJson(), HudLayout.fromJson(read.toJson()).toJson());
	}

	@Test
	void colourSettingsAreRepaired() {
		HudLayout read = HudLayout.fromJson("""
				{"boxes": [{"id": "a", "lines": [
				  {"value": "spawn_timer", "readyRule": true, "rules": [null, {"when": "SIDEWAYS", "value": 90, "color": "z", "than": "{shaft_type}"}]},
				  {"value": "shaft_corpses", "readyRule": true, "rules": [{"value": 1}]},
				  {"value": "shaft_cold", "advanced": true}]}]}""");
		List<Line> lines = read.boxes.getFirst().lines;
		assertTrue(lines.get(0).readyRule);
		assertEquals(1, lines.get(0).rules.size());
		assertEquals(HudLayout.ColorRule.When.OVER, lines.get(0).rules.getFirst().when);
		assertEquals("c", lines.get(0).rules.getFirst().color);
		assertNull(lines.get(0).rules.getFirst().than, "a text value cant be a limit, back to the number");
		assertFalse(lines.get(1).readyRule, "corpses have no ready-made rule");
		assertNull(lines.get(1).rules, "corpses aren't a number");
		assertFalse(lines.get(2).advanced, "free text without text falls back to the basic line");
		assertEquals(read.toJson(), HudLayout.fromJson(read.toJson()).toJson());
	}

	@Test
	void hostileRulesLoad() {
		String chain = "{coins" + "+1".repeat(2000) + "}";
		String deep = "{" + "(".repeat(2000) + "coins" + ")".repeat(2000) + "}";
		HudLayout read = HudLayout.fromJson("""
				{"boxes": [{"id": "a", "lines": [
				  {"value": "spawn_timer", "rules": [{"value": 90, "than": "%s"}, {"value": 90, "than": "%s"}]},
				  {"value": "coins", "advanced": true, "text": "%s", "colorRules": ["%s > 1 &c"]}]}]}""".formatted(chain, deep, chain, deep));
		List<Line> lines = read.boxes.getFirst().lines;
		assertNull(lines.get(0).rules.get(0).than, "not a limit, back to the number like any bad one");
		assertNull(lines.get(0).rules.get(1).than);
		assertEquals(2, HudFixtures.lines(read.boxes.getFirst(), HudData.EXAMPLE, false).size());
	}

	@Test
	void capsCutOnlyWhatsFarTooLong() {
		HudLayout layout = new HudLayout();
		for (int i = 0; i < HudLayout.MAX_BOXES + 5; i++) layout.boxes.add(new Box());
		Box first = layout.boxes.getFirst();
		first.title = "t".repeat(HudLayout.MAX_TEXT + 1);
		layout.boxes.get(1).title = "t".repeat(HudLayout.MAX_TEXT);
		for (int i = 0; i < HudLayout.MAX_LINES + 3; i++) first.lines.add(new Line(HudValue.COINS));
		Line line = first.lines.getFirst();
		line.prefix = "p".repeat(5000);
		line.advanced = true;
		line.text = "{coins}" + "x".repeat(5000);
		line.colorRules = new ArrayList<>();
		line.colorRules.add("{coins} > 1 &c" + " ".repeat(5000));
		for (int i = 0; i < HudLayout.MAX_RULES + 1; i++) line.colorRules.add("{coins} > 1 &c");

		HudLayout read = HudLayout.fromJson(layout.toJson());
		assertEquals(5 + 1 + 3 + 1 + 1 + 2 + 1, read.cutParts());
		assertEquals(HudLayout.MAX_BOXES, read.boxes.size());
		Box box = read.boxes.getFirst();
		assertEquals(HudLayout.MAX_TEXT, box.title.length());
		assertEquals(HudLayout.MAX_TEXT, read.boxes.get(1).title.length(), "at the cap = kept");
		assertEquals(HudLayout.MAX_LINES, box.lines.size());
		Line cut = box.lines.getFirst();
		assertEquals(HudLayout.MAX_TEXT, cut.prefix.length());
		assertTrue(cut.text.startsWith("{coins}xxx"));
		assertEquals(HudLayout.MAX_TEXT, cut.text.length());
		assertEquals(HudLayout.MAX_RULES, cut.colorRules.size());
		assertEquals(HudLayout.MAX_TEXT, cut.colorRules.getFirst().length());
		assertEquals(0, HudLayout.fromJson(read.toJson()).cutParts(), "cut once");
	}

	@Test
	void toastSpotIsOptionalAndRepaired() {
		HudLayout plain = HudLayout.defaults();
		assertNull(plain.toast);
		assertFalse(plain.toJson().contains("toast"), "never moved = not written");
		HudLayout moved = HudLayout.fromJson("{\"boxes\": [{\"id\": \"toast\"}], \"toast\": {\"id\": \"x\", \"anchorX\": \"END\", \"offsetY\": 30, \"scale\": 9}}");
		assertEquals(HudLayout.TOAST_ID, moved.toast.id);
		assertEquals(HudLayout.Anchor.END, moved.toast.anchorX);
		assertEquals(HudLayout.Anchor.START, moved.toast.anchorY);
		assertEquals(30, moved.toast.offsetY);
		assertEquals(HudLayout.MAX_SCALE, moved.toast.scale);
		assertNotEquals(HudLayout.TOAST_ID, moved.boxes.get(0).id, "a box cant take the toasts id");
		assertEquals(moved.toJson(), HudLayout.fromJson(moved.toJson()).toJson());
	}

	@Test
	void titleSpotsAreOptionalAndRepaired() {
		HudLayout plain = HudLayout.defaults();
		assertNull(plain.alerts);
		assertNull(plain.entryTitle);
		String json = plain.toJson();
		assertFalse(json.contains("\"alerts\"") || json.contains("\"entryTitle\""), "never moved = not written");

		HudLayout moved = HudLayout.fromJson("{\"boxes\": [{\"id\": \"alerts\"}, {\"id\": \"entryTitle\"}], "
				+ "\"alerts\": {\"id\": \"x\", \"anchorY\": \"END\", \"offsetY\": 40, \"scale\": 0.7, \"stickTo\": \"alerts\", \"stickSide\": \"BELOW\"}, "
				+ "\"entryTitle\": {\"anchorX\": \"MIDDLE\", \"offsetX\": -120, \"scale\": 0.1}}");
		assertEquals(HudLayout.ALERTS_ID, moved.alerts.id);
		assertEquals(HudLayout.Anchor.END, moved.alerts.anchorY);
		assertEquals(40, moved.alerts.offsetY);
		assertEquals(0.7f, moved.alerts.scale);
		assertNull(moved.alerts.stickTo, "titles never stick");
		assertEquals(HudLayout.ENTRY_TITLE_ID, moved.entryTitle.id);
		assertEquals(HudLayout.Anchor.MIDDLE, moved.entryTitle.anchorX);
		assertEquals(-120, moved.entryTitle.offsetX);
		assertEquals(HudLayout.MIN_SCALE, moved.entryTitle.scale);
		assertEquals(2, moved.boxes.size());
		for (Box box : moved.boxes) assertFalse(HudLayout.isSpot(box), "a box cant take a titles id: " + box.id);

		String saved = moved.toJson();
		assertFalse(saved.contains("\"toast\""));
		assertTrue(saved.indexOf("\"alerts\"") < saved.indexOf("\"entryTitle\""));
		assertEquals(saved, HudLayout.fromJson(saved).toJson());
		HudLayout again = HudLayout.fromJson(saved);
		assertEquals(-120, again.entryTitle.offsetX);
		assertEquals(40, again.alerts.offsetY);
	}
}
