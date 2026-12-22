package dev.skysurveyor.hud;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.hud.HudData.SessionTotals;
import dev.skysurveyor.hud.HudData.Totals;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudValue.Range;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HudGraphTest {
	private static HudData pityData(long now, long max) {
		return HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.pity(new TabListParser.Pity(now, max));
	}

	private static Box pityBox(Line line) {
		Box box = new Box();
		box.showTitle = false;
		box.lines.add(line);
		return box;
	}

	@Test
	void pityRows() {
		HudData data = pityData(1_498, 2_000);
		Line line = new Line(HudValue.PITY);
		Box box = pityBox(line);
		assertEquals(List.of(HudRow.text("§7Pity: §e1,498/2,000")), HudBoxText.rows(box, data, false), "text = as before");
		int yellow = 0xFFFFFF55;
		line.showAs(HudLayout.ShowAs.BOTH);
		assertEquals(List.of(new HudRow("§7Pity: §e1,498/2,000", new HudGraph.Bar(0.749, yellow))), HudBoxText.rows(box, data, false));
		assertEquals(List.of("§7Pity: §e1,498/2,000"), HudFixtures.lines(box, data, false), "lines = the rows' text");
		line.showAs(HudLayout.ShowAs.GRAPH);
		assertEquals(List.of(new HudRow("§7Pity", new HudGraph.Bar(0.749, yellow))), HudBoxText.rows(box, data, false));
		line.prefix = "";
		assertEquals(List.of(new HudRow(null, new HudGraph.Bar(0.749, yellow))), HudBoxText.rows(box, data, false), "no label = bar only");
		assertEquals(List.of(), HudFixtures.lines(box, data, false));
		line.prefix = "Pity: ";
		line.valueColor = null;
		box.valueColor = "a";
		assertEquals(0xFF55FF55, ((HudGraph.Bar) HudBoxText.rows(box, data, false).getFirst().graph()).argb(), "box colour");

		line.advanced = true;
		line.text = "Shaft {pity}";
		assertEquals(List.of(new HudRow(null, new HudGraph.Bar(0.749, 0xFF55FF55))), HudBoxText.rows(box, data, false), "advanced bar hides the text");
		line.showAs(HudLayout.ShowAs.BOTH);
		assertEquals("§7Shaft 1,498/2,000", HudBoxText.rows(box, data, false).getFirst().text());

		HudData none = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		line.advanced = false;
		line.showAs(HudLayout.ShowAs.GRAPH);
		assertEquals(List.of(HudRow.text("§7Pity: §a-")), HudBoxText.rows(box, none, false), "no data: no bar, the text stays");
		assertEquals(0.749, ((HudGraph.Bar) HudBoxText.rows(box, none, true).getFirst().graph()).fill(), "editor example bar");
	}

	@Test
	void pityBarFill() {
		Line line = new Line(HudValue.PITY);
		line.showAs(HudLayout.ShowAs.BOTH);
		Box box = pityBox(line);
		HudGraph.Bar empty = (HudGraph.Bar) HudBoxText.rows(box, pityData(0, 2_000), false).getFirst().graph();
		assertEquals(0, empty.fill());
		assertEquals(0, empty.filled(60));
		HudGraph.Bar part = (HudGraph.Bar) HudBoxText.rows(box, pityData(1_498, 2_000), false).getFirst().graph();
		assertEquals(45, part.filled(60), "74.9% of 60 px");
		HudGraph.Bar over = (HudGraph.Bar) HudBoxText.rows(box, pityData(2_400, 2_000), false).getFirst().graph();
		assertEquals(1, over.fill(), "clamped");
		assertNull(HudBoxText.rows(box, pityData(5, 0), false).getFirst().graph(), "no max, no bar");
	}

	@Test
	void rowGeometry() {
		HudRow text = HudRow.text("a");
		HudRow both = new HudRow("a", new HudGraph.Bar(0.5, -1));
		HudRow bar = new HudRow(null, new HudGraph.Bar(0.5, -1));
		assertEquals(9 + 1 + 9, HudRow.height(List.of(text, text), 9, 1), "text rows as before");
		assertEquals(9 + 1 + 9 + 1 + 3, HudRow.height(List.of(text, both), 9, 1), "1 px above, no gap under the last");
		assertEquals(9 + 1 + 3 + 2 + 9, HudRow.height(List.of(both, text), 9, 1), "2 px under a bar");
		assertEquals(9 + 1 + 1 + 3, HudRow.height(List.of(text, bar), 9, 1));
		assertEquals(9 + 1 + 16, HudRow.height(List.of(new HudRow("a", new HudGraph.Chart(List.of(), null))), 9, 1), "chart 16 px");
		assertEquals(0, HudRow.minWidth(List.of(text)));
		assertEquals(60, HudRow.minWidth(List.of(text, bar)));
	}

	@Test
	void spawnChartScale() {
		ShaftNames names = ShaftNames.defaults();
		List<HudData.Spawn> spawns = List.of(new HudData.Spawn(40_000, "JADE"), new HudData.Spawn(80_000, "JASP"),
				new HudData.Spawn(0, "ONYX"));
		HudGraph.Chart chart = HudBoxText.spawnChart(spawns, 60_000.0, names);
		assertEquals(List.of(new HudGraph.Column(0.5, 0xFF000000 | names.rgb("JADE")), new HudGraph.Column(1, 0xFF000000 | names.rgb("JASP")),
				new HudGraph.Column(0, 0xFF000000 | names.rgb("ONYX"))), chart.columns(), "longest = full height");
		assertEquals(0.75, chart.line());
		assertEquals(8, chart.columnHeight(0));
		assertEquals(16, chart.columnHeight(1));
		assertEquals(1, chart.columnHeight(2), "never under 1 px");
		assertEquals(4, chart.lineY(), "12 px up from the bottom");
		assertEquals(14, chart.width(), "3 columns of 4 + 2 gaps");
		HudGraph.Chart over = HudBoxText.spawnChart(spawns, 160_000.0, names);
		assertEquals(0.25, over.columns().get(0).height(), "avg over the longest sets the scale");
		assertEquals(0, over.lineY());
		assertNull(HudBoxText.spawnChart(spawns, null, names).line(), "no average, no line");
		assertNull(HudBoxText.spawnChart(List.of(), 60_000.0, names), "no shafts, no chart");
		assertEquals(1, HudBoxText.spawnChart(List.of(new HudData.Spawn(30_000, "JADE")), null, names).columns().size());
		assertEquals(59, HudBoxText.spawnChart(HudData.EXAMPLE.recentSpawns(false), null, names).width(), "12 columns");
	}

	@Test
	void averageSpawnChartRows() {
		HudData data = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.recentSpawns(List.of(new HudData.Spawn(40_000, "JADE"), new HudData.Spawn(80_000, "JASP")));
		data.put(HudValue.AVERAGE_SPAWN, Range.SESSION, 60_000L);
		Line line = new Line(HudValue.AVERAGE_SPAWN);
		line.prefix = "Avg: ";
		line.valueColor = null;
		Box box = pityBox(line);
		line.showAs(HudLayout.ShowAs.BOTH);
		HudRow row = HudBoxText.rows(box, data, false).getFirst();
		assertEquals("§7Avg: §f1:00", row.text());
		assertEquals(0.75, ((HudGraph.Chart) row.graph()).line());
		line.showAs(HudLayout.ShowAs.GRAPH);
		assertEquals("§7Avg", HudBoxText.rows(box, data, false).getFirst().text());
		line.setRange(Range.SHAFT);
		assertEquals(HudLayout.ShowAs.TEXT, line.showAs(), "this shaft has no chart");
		assertEquals("graph", line.showAs, "kept for the other periods");
		assertNull(HudBoxText.rows(box, data, false).getFirst().graph());
		line.setRange(Range.ALL_TIME);
		assertNull(((HudGraph.Chart) HudBoxText.rows(box, data, false).getFirst().graph()).line(), "no all-time avg here");
		HudData none = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		assertNull(HudBoxText.rows(box, none, false).getFirst().graph(), "no shafts, no chart");
		assertEquals(12, ((HudGraph.Chart) HudBoxText.rows(box, none, true).getFirst().graph()).columns().size(), "editor example");
	}

	@Test
	void efficiencyLineRows() {
		HudData data = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.efficiency(66L).efficiencyTrack(List.of(0.5, 0.8, 0.66), 0.7);
		Line line = new Line(HudValue.EFFICIENCY);
		line.valueColor = null;
		Box box = pityBox(line);
		line.showAs(HudLayout.ShowAs.BOTH);
		HudRow row = HudBoxText.rows(box, data, false).getFirst();
		assertEquals("§7Efficiency: §f66%", row.text());
		HudGraph.Line chart = (HudGraph.Line) row.graph();
		assertEquals(List.of(0.5, 0.8, 0.66), chart.points());
		assertEquals(0.7, chart.usual());
		line.showAs(HudLayout.ShowAs.GRAPH);
		assertEquals("§7Efficiency", HudBoxText.rows(box, data, false).getFirst().text());
		HudData one = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.efficiency(66L).efficiencyTrack(List.of(0.66), null);
		assertNull(HudBoxText.rows(box, one, false).getFirst().graph(), "one point is no line yet");
		assertEquals(11, ((HudGraph.Line) HudBoxText.rows(box, one, true).getFirst().graph()).points().size(), "editor example");
	}

	@Test
	void efficiencyLineMaths() {
		HudGraph.Line line = HudGraph.Line.of(List.of(0.0, 1.0), 0.5, 0xFFFFFFFF);
		assertEquals(15, line.yAt(0), "lowest point at the bottom row");
		assertEquals(0, line.yAt(HudGraph.Line.WIDTH - 1), "highest at the top row");
		assertEquals(7, line.usualY(), "middle = row 15 - 7.5 rounded up");
		assertEquals(HudGraph.Line.WIDTH, line.minWidth());
		HudGraph.Line steady = HudGraph.Line.of(List.of(0.68, 0.70), null, 0);
		assertEquals(0.59, steady.low(), 1e-9, "at least 20 points tall, around the points");
		assertEquals(0.79, steady.high(), 1e-9);
		HudGraph.Line real = HudGraph.Line.of(List.of(0.74, 0.81, 0.52), 0.68, 0);
		assertEquals(0.52, real.low(), 1e-9, "wide enough on its own");
		assertEquals(0, real.y(0.81));
		HudGraph.Line one = HudGraph.Line.of(List.of(0.7), null, 0);
		assertEquals(one.yAt(0), one.yAt(30), "one point is flat");
	}
}
