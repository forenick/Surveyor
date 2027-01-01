package dev.skysurveyor.mining;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.mining.BreakShape.Box;
import dev.skysurveyor.settings.MiningSettings.BreakStyle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BreakShapeTest {
	private static final double T0 = 7 / 16.0;
	private static final double T1 = 9 / 16.0;
	private static final BreakShape BLOCK = new BreakShape(List.of(new Box(0, 0, 0, 1, 1, 1)));
	private static final BreakShape PANE = new BreakShape(List.of(new Box(T0, 0, 0, T1, 1, 1)));
	private static final BreakShape CROSS = new BreakShape(List.of(new Box(T0, 0, 0, T1, 1, 1), new Box(0, 0, T0, T0, 1, T1), new Box(T1, 0, T0, 1, 1, T1)));

	@Test
	void fullBlockFillsEverySide() {
		for (BreakStyle style : List.of(BreakStyle.MIDDLE, BreakStyle.RISING)) {
			assertEquals(Map.of("-x", 1.0, "+x", 1.0, "-y", 1.0, "+y", 1.0, "-z", 1.0, "+z", 1.0), areas(BLOCK, style, 1), style.toString());
		}
	}

	@Test
	void halfway() {
		assertEquals(0.25, areas(BLOCK, BreakStyle.MIDDLE, 0.5).get("+x"));
		assertEquals(0.5, areas(BLOCK, BreakStyle.RISING, 0.5).get("+x"));
		assertEquals(0.25, areas(BLOCK, BreakStyle.RISING, 0.5).get("+y"), "the top has no bottom to rise from");
		assertEquals(areas(BLOCK, BreakStyle.RING, 1).get("-z") / 2, areas(BLOCK, BreakStyle.RING, 0.5).get("-z"), 1e-3);
	}

	@Test
	void thinSideOfAPaneFillsFromItsMiddle() {
		Map<String, Double> ring = areas(PANE, BreakStyle.RING, 0.5);
		assertEquals(0.125 * 0.25, ring.get("+z"), 1e-3);
		assertTrue(ring.get("+x") > 0.1, "a ring on the wide side");
	}

	@Test
	void crossedPanesHaveNothingWhereTheyMeet() {
		Map<String, Double> full = areas(CROSS, BreakStyle.RISING, 1);
		assertEquals(0.125 + 0.875, full.get("+x"), 1e-3);
		assertEquals(0.125 * (1 + 0.875), full.get("+y"), 1e-3);
	}

	@Test
	void ringClosesClockwise() {
		double[] middle = new double[2];
		BLOCK.fill(BreakStyle.RING, 0.25, 0, side -> true, (side, c) -> {
			if (side.axis() == 2 && side.positive()) middle[0] += c[0] - 0.5;
			if (side.axis() == 2 && !side.positive()) middle[1] += c[0] - 0.5;
		});
		assertTrue(middle[0] > 0 && middle[1] < 0, "starts to the right for who looks at it, from both sides");
	}

	private static Map<String, Double> areas(BreakShape shape, BreakStyle style, double share) {
		Map<String, Double> out = new TreeMap<>();
		shape.fill(style, share, 0, side -> true, (side, c) -> out.merge((side.positive() ? "+" : "-") + "xyz".charAt(side.axis()), area(c), Double::sum));
		out.replaceAll((side, area) -> Math.round(area * 1e4) / 1e4);
		return out;
	}

	private static double area(double[] c) {
		double sum = 0;
		for (int axis = 0; axis < 3; axis++) {
			int a = (axis + 1) % 3;
			int b = (axis + 2) % 3;
			double twice = 0;
			for (int i = 0; i < 4; i++) {
				int j = (i + 1) % 4;
				twice += c[i * 3 + a] * c[j * 3 + b] - c[j * 3 + a] * c[i * 3 + b];
			}
			sum += Math.abs(twice) / 2;
		}
		return sum;
	}
}
