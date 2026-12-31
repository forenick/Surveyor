package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Predicate;

import dev.skysurveyor.settings.MiningSettings.BreakStyle;

// the outside of a block cut into flat pieces, and the part of each piece a break style fills
public final class BreakShape {
	// narrower than this share of its length is the edge of a pane, too thin for a ring
	private static final double THIN = 0.3;
	private static final int RING_STEPS = 48;
	private static final double RING_OUTER = 0.42;
	private static final double RING_INNER = 0.26;
	private static final double INSIDE = 1e-4;

	public record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		double min(int axis) {
			return axis == 0 ? minX : axis == 1 ? minY : minZ;
		}

		double max(int axis) {
			return axis == 0 ? maxX : axis == 1 ? maxY : maxZ;
		}

		boolean holds(int axis, double at, double u, double v) {
			return at > min(axis) && at < max(axis) && u > min(across(axis)) && u < max(across(axis)) && v > min(up(axis)) && v < max(up(axis));
		}
	}

	private record Flat(double u0, double v0, double u1, double v1) {
		double width() {
			return u1 - u0;
		}

		double height() {
			return v1 - v0;
		}
	}

	// axis 0 to 2 is x, y, z, positive is the side that looks along it
	public record Side(int axis, boolean positive, double at, List<Flat> pieces, Flat whole) {
	}

	// corners of a four sided piece, x y z each
	public interface Quads {
		void quad(Side side, double[] corners);
	}

	private final List<Side> sides = new ArrayList<>();

	public BreakShape(List<Box> boxes) {
		for (int axis = 0; axis < 3; axis++) {
			for (boolean positive : new boolean[] {false, true}) {
				TreeSet<Double> planes = new TreeSet<>();
				for (Box box : boxes) planes.add(positive ? box.max(axis) : box.min(axis));
				for (double at : planes) addSide(boxes, axis, positive, at);
			}
		}
	}

	private static int across(int axis) {
		return axis == 0 ? 2 : 0;
	}

	private static int up(int axis) {
		return axis == 1 ? 2 : 1;
	}

	private void addSide(List<Box> boxes, int axis, boolean positive, double at) {
		TreeSet<Double> us = new TreeSet<>();
		TreeSet<Double> vs = new TreeSet<>();
		for (Box box : boxes) {
			us.addAll(List.of(box.min(across(axis)), box.max(across(axis))));
			vs.addAll(List.of(box.min(up(axis)), box.max(up(axis))));
		}
		List<Flat> pieces = new ArrayList<>();
		for (Double u = us.first(); us.higher(u) != null; u = us.higher(u)) {
			for (Double v = vs.first(); vs.higher(v) != null; v = vs.higher(v)) {
				Flat piece = new Flat(u, v, us.higher(u), vs.higher(v));
				double midU = (piece.u0 + piece.u1) / 2;
				double midV = (piece.v0 + piece.v1) / 2;
				double in = positive ? at - INSIDE : at + INSIDE;
				double out = positive ? at + INSIDE : at - INSIDE;
				if (boxes.stream().anyMatch(b -> b.holds(axis, in, midU, midV)) && boxes.stream().noneMatch(b -> b.holds(axis, out, midU, midV))) pieces.add(piece);
			}
		}
		if (pieces.isEmpty()) return;
		Flat whole = pieces.getFirst();
		for (Flat p : pieces) whole = new Flat(Math.min(whole.u0, p.u0), Math.min(whole.v0, p.v0), Math.max(whole.u1, p.u1), Math.max(whole.v1, p.v1));
		sides.add(new Side(axis, positive, at, pieces, whole));
	}

	// above = how far off the block it's drawn, so it doesn't flicker with the block's own side
	public void fill(BreakStyle style, double share, double above, Predicate<Side> seen, Quads quads) {
		for (Side side : sides) {
			if (!seen.test(side)) continue;
			for (double[] part : parts(style, share, side)) {
				for (Flat piece : side.pieces) {
					double[] cut = clip(part, piece);
					// a fan from the first corner, two triangles a piece. The last one can have a corner twice
					for (int i = 2; i + 2 < cut.length; i += 4) {
						int last = Math.min(i + 4, cut.length - 2);
						quads.quad(side, corners(side, above, new double[] {cut[0], cut[1], cut[i], cut[i + 1], cut[i + 2], cut[i + 3], cut[last], cut[last + 1]}));
					}
				}
			}
		}
	}

	private static List<double[]> parts(BreakStyle style, double share, Side side) {
		Flat whole = side.whole;
		boolean thin = Math.min(whole.width(), whole.height()) < THIN * Math.max(whole.width(), whole.height());
		if (style == BreakStyle.RISING && side.axis != 1) return List.of(rect(whole.u0, whole.v0, whole.u1, whole.v0 + share * whole.height()));
		if (style == BreakStyle.RING && !thin) return ring(whole, share, side.positive == (side.axis == 0));
		double u = (whole.u0 + whole.u1) / 2;
		double v = (whole.v0 + whole.v1) / 2;
		double halfU = share * whole.width() / 2;
		double halfV = share * whole.height() / 2;
		return List.of(rect(u - halfU, v - halfV, u + halfU, v + halfV));
	}

	private static double[] rect(double u0, double v0, double u1, double v1) {
		return new double[] {u0, v0, u1, v0, u1, v1, u0, v1};
	}

	// from the top, clockwise for who looks at it
	private static List<double[]> ring(Flat whole, double share, boolean mirrored) {
		double u = (whole.u0 + whole.u1) / 2;
		double v = (whole.v0 + whole.v1) / 2;
		double size = Math.min(whole.width(), whole.height());
		List<double[]> parts = new ArrayList<>();
		for (int i = 0; i < share * RING_STEPS; i++) {
			double from = i * 2 * Math.PI / RING_STEPS;
			double to = Math.min(i + 1, share * RING_STEPS) * 2 * Math.PI / RING_STEPS;
			double[] part = new double[8];
			point(part, 0, u, v, size * RING_INNER, from, mirrored);
			point(part, 2, u, v, size * RING_OUTER, from, mirrored);
			point(part, 4, u, v, size * RING_OUTER, to, mirrored);
			point(part, 6, u, v, size * RING_INNER, to, mirrored);
			parts.add(part);
		}
		return parts;
	}

	private static void point(double[] part, int at, double u, double v, double radius, double angle, boolean mirrored) {
		part[at] = u + (mirrored ? -radius : radius) * Math.sin(angle);
		part[at + 1] = v + radius * Math.cos(angle);
	}

	private static double[] clip(double[] part, Flat piece) {
		double[] cut = clip(part, 0, piece.u0, 1);
		cut = clip(cut, 0, piece.u1, -1);
		cut = clip(cut, 1, piece.v0, 1);
		return clip(cut, 1, piece.v1, -1);
	}

	// one edge at a time (Sutherland-Hodgman), keep = 1 keeps what's above the edge, -1 what's below
	private static double[] clip(double[] part, int coord, double edge, int keep) {
		double[] out = new double[part.length + 4];
		int n = 0;
		for (int i = 0; i < part.length; i += 2) {
			int next = (i + 2) % part.length;
			double here = (part[i + coord] - edge) * keep;
			double there = (part[next + coord] - edge) * keep;
			if (here >= 0) {
				out[n++] = part[i];
				out[n++] = part[i + 1];
			}
			if (here > 0 && there < 0 || here < 0 && there > 0) {
				double t = here / (here - there);
				out[n++] = part[i] + t * (part[next] - part[i]);
				out[n++] = part[i + 1] + t * (part[next + 1] - part[i + 1]);
			}
		}
		return Arrays.copyOf(out, n);
	}

	private static double[] corners(Side side, double above, double[] flat) {
		double[] out = new double[12];
		for (int i = 0; i < 4; i++) {
			out[i * 3 + side.axis] = side.positive ? side.at + above : side.at - above;
			out[i * 3 + across(side.axis)] = wider(flat[i * 2], side.whole.u0, side.whole.u1, above);
			out[i * 3 + up(side.axis)] = wider(flat[i * 2 + 1], side.whole.v0, side.whole.v1, above);
		}
		return out;
	}

	// sides that float a bit off the block only touch at its corners when they grow by as much
	private static double wider(double at, double from, double to, double above) {
		return at == from ? at - above : at == to ? at + above : at;
	}
}
