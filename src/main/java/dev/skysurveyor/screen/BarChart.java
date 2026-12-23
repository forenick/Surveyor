package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;

import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.StackLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.settings.JournalSettings.ChartType;

import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.ScreenParts.label;

final class BarChart {
	record Bar(SessionSummary session, double value, int argb, List<Component> tooltip) {
	}

	record Look(ChartType type, int lineArgb, double[] steps, DoubleFunction<String> axisText, Double average, int averageArgb,
			String legend, List<String> averageTip, String empty) {
	}

	// fills spreads the bars over the whole width, and the highest one ends just under the top
	record Size(int plot, boolean fills) {
		static Size older(int screenHeight) {
			return new Size(Math.clamp(screenHeight / 3, 50, 110) - BELOW_BASE - PLOT_TOP, false);
		}
	}

	static final int AXIS_GAP = 3;
	private static final int MIN_PLOT = 60;
	private static final int PLOT_TOP = 4;
	private static final int BELOW_BASE = 5;
	private static final int DATES = 10;
	private static final int DATES_UP = -3;
	private static final int DATES_APART = 6;
	private static final int MOST_LINES = 4;

	private final Font font;
	private final Look look;
	private final Size size;
	private final Consumer<SessionSummary> open;
	private final ChartAxis.Scale scale;
	private final ChartAxis.Bars bars;
	private final List<Bar> shown;
	private final int axisWidth;
	private final int plotWidth;
	private final int base;

	private BarChart(Font font, List<Bar> all, Look look, int room, Size size, Consumer<SessionSummary> open) {
		this.font = font;
		this.look = look;
		this.size = size;
		this.open = open;
		double highest = all.stream().mapToDouble(Bar::value).max().orElse(0);
		double lowest = all.stream().mapToDouble(Bar::value).min().orElse(0);
		scale = size.fills() ? ChartAxis.close(highest, lowest, look.steps(), MOST_LINES) : ChartAxis.scale(highest, lowest, look.steps());
		int widest = 0;
		for (double value : scale.ticks()) widest = Math.max(widest, font.width(look.axisText().apply(value)));
		axisWidth = widest + 2;
		plotWidth = Math.max(MIN_PLOT, room - axisWidth - AXIS_GAP);
		bars = size.fills() ? ChartAxis.spread(plotWidth, all.size()) : ChartAxis.bars(plotWidth, all.size());
		shown = all.size() > bars.max() ? all.subList(all.size() - bars.max(), all.size()) : all;
		base = PLOT_TOP + size.plot();
	}

	static FlowLayout of(Font font, List<Bar> all, Look look, int room, Size size, Consumer<SessionSummary> open) {
		FlowLayout wrapper = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		if (all.isEmpty()) {
			wrapper.child(label(look.empty()));
			return wrapper;
		}
		BarChart chart = new BarChart(font, all, look, room, size, open);
		return wrapper.child(chart.chart()).child(chart.dates());
	}

	private int y(double value) {
		return scale.y(value, base, size.plot());
	}

	private String grey() {
		return size.fills() ? "§7" : "§8";
	}

	private FlowLayout chart() {
		int height = base + BELOW_BASE;
		FlowLayout chart = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(height));
		chart.gap(AXIS_GAP);
		StackLayout axis = UIContainers.stack(Sizing.fixed(axisWidth), Sizing.fixed(height));
		StackLayout plot = UIContainers.stack(Sizing.expand(), Sizing.fixed(height));
		for (double value : scale.ticks()) {
			LabelComponent tick = label(grey() + look.axisText().apply(value));
			tick.horizontalSizing(Sizing.fixed(axisWidth));
			tick.horizontalTextAlignment(HorizontalAlignment.RIGHT);
			tick.positioning(Positioning.absolute(0, y(value) - 4));
			axis.child(tick);
			plot.child(line(y(value), scale.isZero(value) ? 0x40FFFFFF : 0x18FFFFFF));
		}
		if (look.type() == ChartType.LINE) plot.child(line());
		for (int i = 0; i < shown.size(); i++) plot.child(bar(i));
		if (look.average() != null) average(plot, look.average());
		return chart.child(axis).child(plot);
	}

	private LinePlot line() {
		int[] xs = new int[shown.size()];
		int[] ys = new int[shown.size()];
		int[] dots = new int[shown.size()];
		for (int i = 0; i < shown.size(); i++) {
			xs[i] = bars.x(i) + bars.width() / 2;
			ys[i] = y(shown.get(i).value());
			dots[i] = 0xFF000000 | shown.get(i).argb();
		}
		LinePlot line = new LinePlot(xs, ys, dots, look.lineArgb());
		line.positioning(Positioning.absolute(0, 0));
		return line;
	}

	private BoxComponent bar(int i) {
		Bar bar = shown.get(i);
		int zero = y(0);
		int height = Math.max(1, Math.abs(zero - y(bar.value())));
		BoxComponent box;
		if (look.type() == ChartType.LINE) {
			box = new HoverFlow.Box(Sizing.fixed(bars.width() + bars.gap()), Sizing.fixed(base - PLOT_TOP + 1), HoverFlow.ROW);
			box.color(Color.ofArgb(0));
			box.positioning(Positioning.absolute(bars.x(i) - bars.gap() / 2, PLOT_TOP));
		} else {
			box = new HoverFlow.Box(Sizing.fixed(bars.width()), Sizing.fixed(height), HoverFlow.SMALL);
			box.color(Color.ofArgb(bar.argb()));
			box.positioning(Positioning.absolute(bars.x(i), bar.value() < 0 ? zero + 1 : zero - height));
		}
		box.fill(true);
		box.tooltip(bar.tooltip());
		box.mouseDown().subscribe((event, doubleClick) -> {
			open.accept(bar.session());
			return true;
		});
		return box;
	}

	private void average(StackLayout plot, double average) {
		int y = y(Math.clamp(average, scale.bottom(), scale.top()));
		plot.child(line(y, look.averageArgb()));
		List<String> lines = new ArrayList<>();
		lines.add(look.legend());
		lines.addAll(look.averageTip());
		BoxComponent band = UIComponents.box(Sizing.fill(100), Sizing.fixed(5));
		band.color(Color.ofArgb(0));
		band.positioning(Positioning.absolute(0, y - 2));
		band.tooltip(TooltipLines.of(lines));
		plot.child(band);
	}

	private StackLayout dates() {
		StackLayout dates = UIContainers.stack(Sizing.fill(100), Sizing.fixed(DATES));
		if (size.fills()) dates.margins(Insets.top(DATES_UP));
		String first = grey() + day(shown.getFirst().session().start());
		String last = grey() + day(shown.getLast().session().start());
		int plot = axisWidth + AXIS_GAP;
		int firstX = plot + (size.fills() ? under(first, 0) : ChartAxis.LEFT);
		dates.child(date(first, firstX));
		if (shown.size() == 1) return dates;
		int lastX = plot + (size.fills() ? under(last, shown.size() - 1) : bars.x(shown.size() - 1) + bars.width() - font.width(last));
		if (lastX > firstX + font.width(first) + DATES_APART) dates.child(date(last, lastX));
		return dates;
	}

	private int under(String date, int bar) {
		int width = font.width(date);
		return Math.max(0, Math.min(bars.x(bar) + (bars.width() - width) / 2, plotWidth - width));
	}

	private static LabelComponent date(String text, int x) {
		LabelComponent date = label(text);
		date.positioning(Positioning.absolute(x, 1));
		return date;
	}

	static BoxComponent line(int y, int argb) {
		BoxComponent line = UIComponents.box(Sizing.fill(100), Sizing.fixed(1));
		line.fill(true);
		line.color(Color.ofArgb(argb));
		line.positioning(Positioning.absolute(0, y));
		return line;
	}
}
