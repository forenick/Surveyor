package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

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
	private static final int LISTED = 6;
	private static int zoom;

	private final Font font;
	private final List<SetupCost.Point> all;
	private final SetupCost.Worth worth;
	private final int width;
	private final int height;
	private final Runnable onYou;
	private final boolean old; // the older screen has dark grey numbers and no text shadow

	private SetupChart(Font font, List<SetupCost.Point> all, SetupCost.Worth worth, int width, int height, Runnable onYou, boolean old) {
		this.font = font;
		this.all = all;
		this.worth = worth;
		this.width = width;
		this.height = height;
		this.onYou = onYou;
		this.old = old;
	}

	static FlowLayout of(Font font, List<SetupCost.Point> points, SetupCost.Worth worth, int width, int screenHeight, Runnable onYou) {
		FlowLayout panel = new SetupChart(font, points, worth, width - 2 * PAD, Math.clamp(screenHeight / 8, 24, 64), onYou, true).build("§7" + TITLE);
		panel.sizing(Sizing.fixed(width), Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(PAD));
		return panel;
	}

	// without a panel or a title of its own
	static FlowLayout plain(Font font, List<SetupCost.Point> points, SetupCost.Worth worth, int width, int height, Runnable onYou) {
		return new SetupChart(font, points, worth, width, height, onYou, false).build(null);
	}

	private FlowLayout build(String title) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		panel.gap(2);
		Runnable fill = () -> {
			panel.clearChildren();
			if (title != null) panel.child(label(title));
			fill(panel);
			if (!old) Parts.shadows(panel);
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

	private void fill(FlowLayout panel) {
		int base = height - BELOW;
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
		int plotWidth = width - axisWidth - BarChart.AXIS_GAP;

		FlowLayout chart = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(height));
		chart.gap(BarChart.AXIS_GAP);
		StackLayout axis = UIContainers.stack(Sizing.fixed(axisWidth), Sizing.fixed(height));
		StackLayout plot = UIContainers.stack(Sizing.fixed(plotWidth), Sizing.fixed(height));
		for (double value : ticks) {
			int y = scale.y(value, base, plotHeight);
			LabelComponent tick = label((old ? "§8" : "§7") + ChartAxis.coins(value, scale.step()));
			tick.horizontalSizing(Sizing.fixed(axisWidth));
			tick.horizontalTextAlignment(HorizontalAlignment.RIGHT);
			tick.positioning(Positioning.absolute(0, y - 4));
			axis.child(tick);
			plot.child(BarChart.line(y, 0x18FFFFFF));
		}
		double span = last - first;
		int inner = plotWidth - 2 * SIDE;
		line(plot, points, p -> SIDE + (span <= 0 ? 0 : (int) Math.round(inner * (p.cost() - first) / span)), p -> scale.y(p.coinsPerHour(), base, plotHeight),
				plotWidth, plotHeight);
		chart.child(axis);
		chart.child(plot);
		panel.child(chart);
		panel.child(costs(first, last, axisWidth + BarChart.AXIS_GAP, plotWidth));
	}

	private void line(StackLayout plot, List<SetupCost.Point> points, ToIntFunction<SetupCost.Point> x, ToIntFunction<SetupCost.Point> y, int plotWidth, int plotHeight) {
		int n = points.size();
		int[] xs = points.stream().mapToInt(x).toArray();
		int[] dots = points.stream().mapToInt(p -> p.now() ? NOW_ARGB : 0).toArray();
		LinePlot line = new LinePlot(xs, points.stream().mapToInt(y).toArray(), dots, LINE_ARGB);
		line.positioning(Positioning.absolute(0, 0));
		plot.child(line);
		int k = 1;
		while (k < n) {
			int from = k;
			while (k + 1 < n && xs[k + 1] == xs[from]) k++;
			int left = xs[from - 1];
			int right = Math.max(xs[k], left + 1);
			plot.child(hit(left, right, plotHeight, POINT_ID + "-" + all.indexOf(points.get(k)), step(points.subList(from, k + 1), points.get(from - 1))));
			k++;
		}
		if (n > 0 && points.getFirst().kind() == SetupCost.Kind.START) {
			plot.child(hit(Math.max(0, xs[0] - 2), xs[0] + 2, plotHeight, POINT_ID + "-start", start(points.getFirst())));
		}
		for (int i = 0; i < n; i++) {
			if (!points.get(i).now()) continue;
			BoxComponent dot = hit(Math.max(0, xs[i] - 3), Math.min(plotWidth, xs[i] + 4), plotHeight, POINT_ID + "-now", now(points.get(i), worth, onYou != null));
			if (onYou != null) dot.mouseDown().subscribe((event, doubleClick) -> {
				if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
				onYou.run();
				return true;
			});
			plot.child(dot);
		}
	}

	private StackLayout costs(double first, double last, int left, int plotWidth) {
		StackLayout costs = UIContainers.stack(Sizing.fill(100), Sizing.fixed(LABELS));
		double span = last - first;
		int inner = plotWidth - 2 * SIDE;
		int room = font.width("0.00B") + 12;
		ChartAxis.Scale along = ChartAxis.range(last, first, ChartAxis.COIN_STEPS, Math.clamp(inner / room, 2, 6));
		int end = -1;
		for (double value : along.ticks()) {
			if (span <= 0 || value < first - along.step() / 1e6 || value > last + along.step() / 1e6) continue;
			String text = (old ? "§8" : "§7") + ChartAxis.coins(value, along.step());
			int w = font.width(text);
			int at = left + SIDE + (int) Math.round(inner * (value - first) / span) - w / 2;
			at = Math.clamp(at, left, left + plotWidth - w);
			if (at < end + 6) continue;
			LabelComponent tick = label(text);
			tick.positioning(Positioning.absolute(at, 1));
			costs.child(tick);
			end = at + w;
		}
		return costs;
	}

	private static BoxComponent hit(int left, int right, int height, String id, List<String> tip) {
		BoxComponent hit = new HoverFlow.Box(Sizing.fixed(right - left), Sizing.fixed(height + 1), HoverFlow.ROW);
		hit.cursorStyle(CursorStyle.POINTER);
		hit.color(Color.ofArgb(0));
		hit.fill(true);
		hit.positioning(Positioning.absolute(left, TOP));
		hit.id(id);
		hit.tooltip(TooltipLines.of(tip));
		return hit;
	}

	private static List<String> start(SetupCost.Point p) {
		return List.of(p.coinsPerHour() == 0 ? "§fNo gear" : "§fOnly gear without a price", "§7Coins / h " + ProgressionText.GOLD + ProgressionText.price(p.coinsPerHour()));
	}

	private static List<String> now(SetupCost.Point p, SetupCost.Worth worth, boolean click) {
		List<String> out = new ArrayList<>();
		out.add("§fYou now");
		out.add("§7Setup cost " + ProgressionText.GOLD + ProgressionText.price(p.cost()));
		out.add("§7Coins / h " + ProgressionText.GOLD + ProgressionText.price(p.coinsPerHour()));
		if (worth.uncounted() > 0) out.add("§8" + worth.uncounted() + (worth.uncounted() == 1 ? " item" : " items") + " not counted");
		if (click) out.add("§fClick §7for what it's worth");
		return out;
	}

	private static List<String> step(List<SetupCost.Point> bought, SetupCost.Point before) {
		List<String> out = new ArrayList<>();
		boolean buy = bought.getFirst().kind() == SetupCost.Kind.BUY;
		if (bought.size() == 1) {
			out.add(name(bought.getFirst()));
			out.add("§7Price " + ProgressionText.GOLD + ProgressionText.price(bought.getFirst().price()));
		} else {
			out.add("§f" + bought.size() + " items " + ProgressionText.GOLD + ProgressionText.price(bought.stream().mapToDouble(SetupCost.Point::price).sum()));
			for (int i = 0; i < Math.min(bought.size(), LISTED); i++) {
				out.add(name(bought.get(i)) + " " + ProgressionText.GOLD + ProgressionText.price(bought.get(i).price()));
			}
			if (bought.size() > LISTED) out.add("§8" + (bought.size() - LISTED) + " more");
		}
		out.add("§7" + (buy ? "You then " : "Coins / h ") + ProgressionText.GOLD + ProgressionText.price(before.coinsPerHour()) + "§7 to " + ProgressionText.GOLD
				+ ProgressionText.price(bought.getLast().coinsPerHour()) + (buy ? "§7 / h" : ""));
		return out;
	}

	private static String name(SetupCost.Point p) {
		if (p.row() != null) return ProgressionCells.title(p.row());
		return ("§f" + p.plain().name() + " §7" + p.plain().where()).strip();
	}
}
