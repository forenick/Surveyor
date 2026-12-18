package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ChartAxis {
	static final int MAX_STEPS = 4;
	static final double[] SPAWN_STEPS = {5, 10, 15, 30, 60, 120, 300, 600, 900, 1800, 3600};
	static final double[] COIN_STEPS = coinSteps();
	static final int BAR_MAX = 24;
	static final int LEFT = 2;

	private ChartAxis() {
	}

	record Scale(double step, double top, double bottom) {
		List<Double> ticks() {
			List<Double> ticks = new ArrayList<>();
			for (double value = bottom; value <= top + step / 2; value += step) ticks.add(value);
			return ticks;
		}

		boolean isZero(double tick) {
			return Math.abs(tick) < step / 2;
		}

		int y(double value, int base, int height) {
			return base - (int) (height * (value - bottom) / (top - bottom));
		}
	}

	static Scale scale(double highest, double lowest, double[] steps) {
		highest = Math.max(0, highest);
		lowest = Math.min(0, lowest);
		double step = steps[steps.length - 1];
		for (double candidate : steps) {
			if (Math.ceil(highest / candidate) + Math.ceil(-lowest / candidate) <= MAX_STEPS) {
				step = candidate;
				break;
			}
		}
		double top = Math.ceil(highest / step) * step;
		double bottom = -Math.ceil(-lowest / step) * step;
		if (top == bottom) top = step;
		return new Scale(step, top, bottom);
	}

	static Scale range(double highest, double lowest, double[] steps, int most) {
		double least = Math.max(1, Math.abs(highest) / 100);
		if (highest - lowest < least) {
			double middle = (highest + lowest) / 2;
			highest = middle + least / 2;
			lowest = middle - least / 2;
		}
		double step = steps[steps.length - 1];
		for (double candidate : steps) {
			if (Math.ceil(highest / candidate) - Math.floor(lowest / candidate) <= most) {
				step = candidate;
				break;
			}
		}
		double top = Math.ceil(highest / step) * step;
		double bottom = Math.floor(lowest / step) * step;
		if (top == bottom) top = bottom + step;
		return new Scale(step, top, bottom);
	}

	static double zoomed(double far, double near, double zoom) {
		if (far <= 0) return Math.min(0, near);
		double closest = Math.max(far - near, far / 100);
		return Math.max(0, Math.min(near, far - far * Math.pow(closest / far, zoom)));
	}

	static String coins(double value, double step) {
		double abs = Math.abs(value);
		if (abs < 999.5) return Long.toString(Math.round(value));
		double unit = abs >= 999_950_000 ? 1e9 : abs >= 999_950 ? 1e6 : 1e3;
		String suffix = unit == 1e9 ? "B" : unit == 1e6 ? "M" : "k";
		int decimals = Math.clamp((int) Math.ceil(Math.log10(unit / step) - 1e-9), 0, 3);
		return String.format(Locale.ROOT, "%." + decimals + "f", value / unit) + suffix;
	}

	record Bars(int width, int gap, int max) {
		int x(int index) {
			return LEFT + index * (width + gap);
		}
	}

	static Bars bars(int plotWidth, int count) {
		int width = Math.clamp((plotWidth - LEFT) * 4 / 5 / count, 3, BAR_MAX);
		int gap = Math.clamp(width / 4, 2, 6);
		return new Bars(width, gap, Math.max(1, (plotWidth - LEFT) / (width + gap)));
	}

	static String seconds(long seconds) {
		if (seconds == 0) return "0";
		if (seconds < 60) return seconds + "s";
		return seconds % 60 == 0 ? seconds / 60 + "m" : seconds / 60 + "m " + seconds % 60 + "s";
	}

	private static double[] coinSteps() {
		double[] steps = new double[3 * 13];
		for (int i = 0; i < steps.length; i++) steps[i] = new double[] {1, 2, 5}[i % 3] * Math.pow(10, i / 3);
		return steps;
	}
}
