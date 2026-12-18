package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.StackLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.money.Coins;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.SetupCost;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;

final class SetupChart {
	static final String TITLE = "Coins / h by setup cost";
	static final String POINT_ID = "setup-point";
	static final int MIN_SCREEN = 300;
	private static final int PAD = 6;
	private static final int TOP = 4;
	private static final int BELOW = 3;
	private static final int SIDE = 3;
	private static final int LABELS = 10;
	private static final int LINE_ARGB = 0xFFFFAA00;
	private static final int NOW_ARGB = 0xFFFFFFFF;

	private SetupChart() {
	}

	static FlowLayout of(Font font, List<SetupCost.Point> points, SetupCost.Worth worth, int width, int screenHeight) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(2);
		panel.child(label("§7" + TITLE));
		int chartHeight = Math.clamp(screenHeight / 8, 30, 64);
		int base = chartHeight - BELOW;
		int plotHeight = base - TOP;
		double high = points.stream().mapToDouble(SetupCost.Point::coinsPerHour).max().orElse(0);
		double low = points.stream().mapToDouble(SetupCost.Point::coinsPerHour).min().orElse(0);
		ChartAxis.Scale scale = ChartAxis.range(high, low, ChartAxis.COIN_STEPS, Math.clamp(plotHeight / 12, 2, 4));
		List<Double> ticks = scale.ticks();
		int axisWidth = 0;
		for (double value : ticks) axisWidth = Math.max(axisWidth, font.width(ChartAxis.coins(value, scale.step())));
		axisWidth += 2;
		int plotWidth = width - 2 * PAD - axisWidth - BarChart.AXIS_GAP;

		FlowLayout chart = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(chartHeight));
		chart.gap(BarChart.AXIS_GAP);
		StackLayout axis = UIContainers.stack(Sizing.fixed(axisWidth), Sizing.fixed(chartHeight));
		StackLayout plot = UIContainers.stack(Sizing.fixed(plotWidth), Sizing.fixed(chartHeight));
		for (double value : ticks) {
			int y = scale.y(value, base, plotHeight);
			LabelComponent tick = label("§8" + ChartAxis.coins(value, scale.step()));
			tick.horizontalSizing(Sizing.fixed(axisWidth));
			tick.horizontalTextAlignment(HorizontalAlignment.RIGHT);
			tick.positioning(Positioning.absolute(0, y - 4));
			axis.child(tick);
			plot.child(BarChart.line(y, 0x18FFFFFF));
		}

		double first = points.getFirst().cost();
		double span = points.getLast().cost() - first;
		int n = points.size();
		int[] xs = new int[n];
		int[] ys = new int[n];
		int[] dots = new int[n];
		for (int i = 0; i < n; i++) {
			SetupCost.Point p = points.get(i);
			xs[i] = SIDE + (span <= 0 ? 0 : (int) Math.round((plotWidth - 2 * SIDE) * (p.cost() - first) / span));
			ys[i] = scale.y(p.coinsPerHour(), base, plotHeight);
			dots[i] = p.now() ? NOW_ARGB : LINE_ARGB;
		}
		LinePlot line = new LinePlot(xs, ys, dots, LINE_ARGB);
		line.positioning(Positioning.absolute(0, 0));
		plot.child(line);
		for (int i = 0; i < n; i++) {
			int left = i == 0 ? 0 : (xs[i - 1] + xs[i] + 1) / 2;
			int right = i == n - 1 ? plotWidth : (xs[i] + xs[i + 1] + 1) / 2;
			if (right <= left) continue;
			BoxComponent hit = new HoverFlow.Box(Sizing.fixed(right - left), Sizing.fixed(plotHeight + 1), HoverFlow.ROW);
			hit.cursorStyle(CursorStyle.POINTER);
			hit.color(Color.ofArgb(0));
			hit.fill(true);
			hit.positioning(Positioning.absolute(left, TOP));
			hit.id(POINT_ID + "-" + i);
			hit.tooltip(TooltipLines.of(tip(points.get(i), worth)));
			plot.child(hit);
		}
		chart.child(axis);
		chart.child(plot);
		panel.child(chart);

		StackLayout costs = UIContainers.stack(Sizing.fill(100), Sizing.fixed(LABELS));
		int left = axisWidth + BarChart.AXIS_GAP;
		String from = "§8" + Coins.whole(first);
		LabelComponent start = label(from);
		start.positioning(Positioning.absolute(left, 1));
		costs.child(start);
		String to = "§8" + Coins.whole(points.getLast().cost());
		int toX = left + plotWidth - font.width(to);
		if (span > 0 && toX > left + font.width(from) + 6) {
			LabelComponent end = label(to);
			end.positioning(Positioning.absolute(toX, 1));
			costs.child(end);
		}
		panel.child(costs);
		return panel;
	}

	private static List<String> tip(SetupCost.Point p, SetupCost.Worth worth) {
		List<String> out = new ArrayList<>();
		if (p.now()) {
			out.add("§fYou now");
			out.add("§7Setup cost " + ProgressionText.GOLD + ProgressionText.price(p.cost()));
			out.add("§7Coins / h " + ProgressionText.GOLD + ProgressionText.price(p.coinsPerHour()));
			if (worth.unpriced() > 0) out.add("§8" + worth.unpriced() + (worth.unpriced() == 1 ? " item has" : " items have") + " no price");
			return out;
		}
		out.add(ProgressionPanel.title(p.row()));
		out.add("§7Price " + ProgressionText.priceText(p.row().valued().price()));
		out.add("§7You then " + ProgressionText.GOLD + ProgressionText.price(p.coinsPerHour()) + "§7 / h");
		return out;
	}
}
