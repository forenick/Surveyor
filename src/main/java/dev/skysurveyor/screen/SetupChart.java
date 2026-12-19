package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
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

import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.SetupCost;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;

final class SetupChart {
	static final String TITLE = "Coins / h by setup cost";
	static final String POINT_ID = "setup-point";
	private static final int PAD = 6;
	private static final int TOP = 4;
	private static final int BELOW = 3;
	private static final int SIDE = 3;
	private static final int LABELS = 10;
	private static final int LINE_ARGB = 0xFFFFAA00;
	private static final int NOW_ARGB = LinePlot.BIG;
	private static final int MAX_ZOOM = 6;
	private static final int REACH = 8;
	private static int zoom;

	private SetupChart() {
	}

	static FlowLayout of(Font font, List<SetupCost.Point> points, SetupCost.Worth worth, int width, int screenHeight) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(2);
		Runnable fill = () -> {
			panel.clearChildren();
			fill(panel, font, points, worth, width, screenHeight);
		};
		fill.run();
		panel.mouseScroll().subscribe((mouseX, mouseY, amount) -> {
			int next = Math.clamp(zoom + (int) Math.signum(amount), 0, MAX_ZOOM);
			if (next != zoom) {
				zoom = next;
				fill.run();
			}
			return true;
		});
		panel.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || zoom == 0) return false;
			zoom = 0;
			fill.run();
			return true;
		});
		return panel;
	}

	private static void fill(FlowLayout panel, Font font, List<SetupCost.Point> all, SetupCost.Worth worth, int width, int screenHeight) {
		panel.child(label("§7" + TITLE));
		int chartHeight = Math.clamp(screenHeight / 8, 24, 64);
		int base = chartHeight - BELOW;
		int plotHeight = base - TOP;
		double min = all.getFirst().cost();
		double max = all.getLast().cost();
		double you = all.stream().filter(SetupCost.Point::now).mapToDouble(SetupCost.Point::cost).findFirst().orElse(min);
		double part = Math.pow(0.5, zoom);
		double first = you - (you - min) * part;
		double last = you + (max - you) * part;
		List<SetupCost.Point> points = all.stream().filter(p -> p.cost() >= first - 1e-6 && p.cost() <= last + 1e-6).toList();
		double high = points.stream().mapToDouble(SetupCost.Point::coinsPerHour).max().orElse(0);
		double low = points.stream().mapToDouble(SetupCost.Point::coinsPerHour).min().orElse(0);
		ChartAxis.Scale scale = ChartAxis.range(high, zoom == 0 ? 0 : ChartAxis.zoomed(high, low, 1), ChartAxis.COIN_STEPS, Math.clamp(plotHeight / 12, 2, 4));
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

		double span = last - first;
		int inner = plotWidth - 2 * SIDE;
		int n = points.size();
		int[] xs = new int[n];
		int[] ys = new int[n];
		int[] dots = new int[n];
		for (int i = 0; i < n; i++) {
			SetupCost.Point p = points.get(i);
			xs[i] = SIDE + (span <= 0 ? 0 : (int) Math.round(inner * (p.cost() - first) / span));
			ys[i] = scale.y(p.coinsPerHour(), base, plotHeight);
			dots[i] = p.now() ? NOW_ARGB : 0;
		}
		LinePlot line = new LinePlot(xs, ys, dots, LINE_ARGB);
		line.positioning(Positioning.absolute(0, 0));
		plot.child(line);
		List<Integer> shown = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			if (!shown.isEmpty() && xs[shown.getLast()] == xs[i]) {
				if (!points.get(shown.getLast()).now()) shown.set(shown.size() - 1, i);
			} else {
				shown.add(i);
			}
		}
		for (int k = 0; k < shown.size(); k++) {
			int i = shown.get(k);
			int left = k == 0 ? Math.max(0, xs[i] - REACH) : (xs[shown.get(k - 1)] + xs[i] + 1) / 2;
			int right = k == shown.size() - 1 ? Math.min(plotWidth, xs[i] + REACH) : (xs[i] + xs[shown.get(k + 1)] + 1) / 2;
			if (right <= left) continue;
			BoxComponent hit = new HoverFlow.Box(Sizing.fixed(right - left), Sizing.fixed(plotHeight + 1), HoverFlow.ROW);
			hit.cursorStyle(CursorStyle.POINTER);
			hit.color(Color.ofArgb(0));
			hit.fill(true);
			hit.positioning(Positioning.absolute(left, TOP));
			hit.id(POINT_ID + "-" + (points.get(i).now() ? "now" : String.valueOf(all.indexOf(points.get(i)))));
			hit.tooltip(TooltipLines.of(tip(points.get(i), worth)));
			plot.child(hit);
		}
		chart.child(axis);
		chart.child(plot);
		panel.child(chart);

		StackLayout costs = UIContainers.stack(Sizing.fill(100), Sizing.fixed(LABELS));
		int left = axisWidth + BarChart.AXIS_GAP;
		int room = font.width("0.00B") + 12;
		ChartAxis.Scale along = ChartAxis.range(last, first, ChartAxis.COIN_STEPS, Math.clamp(inner / room, 2, 6));
		int end = -1;
		for (double value : along.ticks()) {
			if (span <= 0 || value < first - along.step() / 1e6 || value > last + along.step() / 1e6) continue;
			String text = "§8" + ChartAxis.coins(value, along.step());
			int w = font.width(text);
			int at = left + SIDE + (int) Math.round(inner * (value - first) / span) - w / 2;
			at = Math.clamp(at, left, left + plotWidth - w);
			if (at < end + 6) continue;
			LabelComponent tick = label(text);
			tick.positioning(Positioning.absolute(at, 1));
			costs.child(tick);
			end = at + w;
		}
		panel.child(costs);
	}

	private static List<String> tip(SetupCost.Point p, SetupCost.Worth worth) {
		List<String> out = new ArrayList<>();
		String perHour = ProgressionText.GOLD + ProgressionText.price(p.coinsPerHour());
		switch (p.kind()) {
			case START -> {
				out.add(p.coinsPerHour() == 0 ? "§fNo gear" : "§fOnly gear without a price");
				out.add("§7Coins / h " + perHour);
			}
			case NOW -> {
				out.add("§fYou now");
				out.add("§7Setup cost " + ProgressionText.GOLD + ProgressionText.price(p.cost()));
				out.add("§7Coins / h " + perHour);
				if (worth.uncounted() > 0) out.add("§8" + worth.uncounted() + (worth.uncounted() == 1 ? " item" : " items") + " not counted");
			}
			case OWNED -> {
				out.add(("§f" + p.plain().name() + " §7" + p.plain().where()).strip());
				out.add("§7Price " + ProgressionText.GOLD + ProgressionText.price(p.price()));
				out.add("§7Coins / h " + perHour);
			}
			case BUY -> {
				out.add(ProgressionPanel.title(p.row()));
				out.add("§7Price " + ProgressionText.priceText(p.row().valued().price()));
				out.add("§7You then " + perHour + "§7 / h");
			}
		}
		return out;
	}
}
