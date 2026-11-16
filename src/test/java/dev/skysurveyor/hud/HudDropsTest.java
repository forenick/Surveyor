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
import dev.skysurveyor.money.DropList;
import dev.skysurveyor.money.DropList.Kind;
import dev.skysurveyor.money.DropList.Row;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// made up coins
class HudDropsTest {
	private static HudData empty() {
		return HudData.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
	}

	private static DropList list(int items, int unpriced) {
		List<Row> rows = new ArrayList<>();
		for (int i = 0; i < items; i++) rows.add(new Row(Kind.ITEM, "Item " + i, 2, 800_000 - i * 100_000, 'f'));
		return new DropList(rows, List.of(new Row(Kind.SPENT, "Keys", 1, -300_000, 'c')), unpriced, false, false);
	}

	private static Box box(Line... lines) {
		Box box = new Box();
		box.id = "profit";
		box.title = "Profit";
		box.showTitle = true;
		box.lines.addAll(List.of(lines));
		return box;
	}

	private static Line drops(Range range) {
		Line line = new Line(HudValue.DROPS);
		line.setRange(range);
		return line;
	}

	@Test
	void rowsUnderTheLines() {
		Line drops = drops(Range.SESSION);
		HudData data = empty().drops(Range.SESSION, list(7, 2));
		List<HudRow> rows = HudBoxText.rows(box(drops), data, false);
		assertEquals("§e§lProfit", rows.getFirst().text());
		assertFalse(rows.getFirst().columns());
		List<HudRow> list = rows.subList(1, rows.size());
		assertEquals(7, list.size(), "5 + more + keys");
		assertTrue(list.getFirst().rule(), "rule above, the title is above it");
		assertTrue(list.stream().skip(1).noneMatch(HudRow::rule));
		assertEquals(new HudRow("§72 §fItem 0", null, "§6+800.0k", 1.0, true), list.get(0));
		assertEquals(0.5, list.get(4).bar(), 1e-9, "against the biggest");
		assertEquals(new HudRow("§72 more", null, "§6+500.0k", 0.625, false), list.get(5));
		assertEquals(new HudRow("§71 §cKeys", null, "§c-300.0k", null, false), list.get(6), "spent last, no bar");

		drops.rows = 0;
		drops.hideAmounts = true;
		drops.hideBars = true;
		drops.hideSpent = true;
		list = HudBoxText.rows(box(drops), data, false).subList(1, 9);
		assertEquals(new HudRow("§fItem 0", null, "§6+800.0k", null, true), list.getFirst());
		assertEquals(new HudRow("§72 items without a price", null, "", null, false), list.getLast(), "all rows: no price row");
		assertEquals(9, HudBoxText.rows(box(drops), data, false).size(), "no keys row");
	}

	@Test
	void firstRowNoRule() {
		Box box = box(drops(Range.SESSION));
		box.showTitle = false;
		List<HudRow> rows = HudBoxText.rows(box, empty().drops(Range.SESSION, list(1, 0)), false);
		assertFalse(rows.getFirst().rule());
		assertEquals(2, rows.size());
	}

	@Test
	void emptyAndWaiting() {
		Box box = box(drops(Range.SESSION));
		assertEquals(new HudRow("§7No drops yet", null, "", null, true), HudBoxText.rows(box, empty(), false).get(1));
		assertEquals(new HudRow("§7No drops yet", null, "", null, true),
				HudBoxText.rows(box, empty().drops(Range.SESSION, DropList.NONE), false).get(1));
		assertEquals(new HudRow("§7No prices yet", null, "", null, true),
				HudBoxText.rows(box, empty().drops(Range.SESSION, DropList.NO_PRICES), false).get(1));
		DropList unpriced = new DropList(List.of(), List.of(), 3, true, false);
		assertEquals(new HudRow("§73 items with no NPC price", null, "", null, true),
				HudBoxText.rows(box, empty().drops(Range.SESSION, unpriced), false).get(1), "nothing else to show");
		assertEquals(8, HudBoxText.rows(box, empty(), true).size(), "editor shows the mockup rows");
	}

	@Test
	void thisShaftOutside() {
		Line shaft = drops(Range.SHAFT);
		HudData data = empty().drops(Range.SHAFT, list(2, 0));
		assertEquals(4, HudBoxText.rows(box(shaft), data, false).size(), "the last shaft");
		shaft.dashOutside = true;
		assertEquals(List.of(HudRow.columns("§7-", "", null, true)), HudBoxText.rows(box(shaft), data, false).subList(1, 2));
	}

	@Test
	void editorText() {
		Box box = box();
		Line drops = drops(Range.SHAFT);
		assertEquals("", drops.prefix);
		assertEquals("§7Drops, 5 rows", HudBoxText.line(box, drops, HudData.EXAMPLE, true));
		drops.rows = 0;
		assertEquals("§7Drops, all rows", HudBoxText.line(box, drops, HudData.EXAMPLE, true));
		drops.setPeriod(HudValue.DROPS.period(Range.SESSION));
		assertEquals("", drops.prefix, "every default label is empty");
		assertEquals(Range.SESSION, drops.range());
		assertEquals("12 items", HudBoxText.text(HudValue.DROPS, Range.SESSION, 0, HudData.EXAMPLE, true));
		assertEquals("-", HudBoxText.text(HudValue.DROPS, Range.SESSION, 0, empty(), false));
	}

	@Test
	void notATag() {
		Box box = box();
		Line coins = new Line(HudValue.COINS);
		coins.advanced = true;
		coins.text = "&7Drops {drops} and {coins}";
		assertEquals("§7§7Drops {drops} and 14.8M", HudBoxText.line(box, coins, HudData.EXAMPLE, true), "stays as typed");
		assertFalse(HudBoxText.problems("{drops}").isEmpty());
		assertNull(HudValue.byTag("drops"));
	}

	@Test
	void fieldsRoundTrip() {
		HudLayout layout = new HudLayout();
		Line drops = drops(Range.SHAFT);
		layout.boxes.add(box(drops));
		String plain = layout.toJson();
		assertFalse(plain.contains("rows") || plain.contains("hide"), "defaults not written");
		drops.rows = 8;
		drops.hideAmounts = true;
		drops.hideBars = true;
		drops.hideSpent = true;
		String json = layout.toJson();
		Line read = HudLayout.fromJson(json).boxes.getFirst().lines.getFirst();
		assertEquals(8, read.rowsOrDefault());
		assertTrue(read.hideAmounts && read.hideBars && read.hideSpent);
		assertEquals(json, HudLayout.fromJson(json).toJson());
		assertTrue(json.indexOf("\"showAs\"") < 0 || json.indexOf("\"showAs\"") < json.indexOf("\"rows\""), "new fields last");
	}

	@Test
	void sessionProfitEndsWithDrops() {
		Box money = HudLayout.defaults().boxes.get(3);
		Line last = money.lines.getLast();
		assertEquals(HudValue.DROPS, last.hudValue());
		assertEquals(Range.SESSION, last.range());
		assertNull(last.rows);
		assertNull(last.valueColor);
	}
}
