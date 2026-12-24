package dev.skysurveyor.cosmetics.art;

import java.util.Arrays;

import static dev.skysurveyor.cosmetics.art.Lines.curve;
import static dev.skysurveyor.cosmetics.art.Lines.p;
import static dev.skysurveyor.cosmetics.art.Metals.GOLD;
import static dev.skysurveyor.cosmetics.art.Metals.PEARL;
import static dev.skysurveyor.cosmetics.art.Shades.add;
import static dev.skysurveyor.cosmetics.art.Shades.chance;
import static dev.skysurveyor.cosmetics.art.Shades.gradient;
import static dev.skysurveyor.cosmetics.art.Shades.length;
import static dev.skysurveyor.cosmetics.art.Shades.mix;
import static dev.skysurveyor.cosmetics.art.Shades.mod;
import static dev.skysurveyor.cosmetics.art.Shades.smooth;

// a dragon that swims over and behind the plate, after a pearl
final class OldOneArt implements Art {
	private static final Ramp JADE = Ramp.shiny(0.35, 12, 0x02140f, 0x07332a, 0x0f6148, 0x1f9a64, 0x52d488, 0xa8f7b0, 0xf2ffe4);
	private static final Ramp BELLY = Ramp.shiny(0.3, 22, 0x3a1c04, 0x83510f, 0xcf9328, 0xf6cf60, 0xfff6c0);
	private static final Ramp HORN = Ramp.shiny(0.3, 22, 0x2c1a08, 0x7a5420, 0xc79a48, 0xf3dc94, 0xfffbe4);
	private static final Ramp LACQUER = Ramp.of(0x050b0a, 0x0b1c18, 0x14352b, 0x235644, 0x3d8468);
	private static final Ramp MANE = Ramp.of(0x4a0a08, 0xa42410, 0xee5a1c, 0xffae3c, 0xfff2b0);
	private static final Ramp GLOWING_PEARL = Ramp.shiny(0.6, 10, 0xa04808, 0xe08a20, 0xffc850, 0xfff0b0, 0xffffff);
	private static final double HEAD_X = -14;

	// belly is the side the belly is on: 1 or -1
	private static void scales(Canvas c, int belly, double[]... points) {
		c.tube((along, across) -> across * belly > 0.42 ? BELLY : JADE, 0, (along, across) -> scale(along, across * belly), points);
	}

	private static double scale(double along, double across) {
		if (across > 0.42) return mod(along, 1.6) < 0.4 ? -0.22 : 0.02;
		double row = Math.floor(along / 1.5);
		double deep = mod(along, 1.5) / 1.5;
		double wave = Math.abs(mod(across * 2.4 + mod(row, 2) * 0.5, 1) - 0.5) * 2;
		return deep < 0.26 + wave * 0.3 ? -0.17 : 0.05 * (1 - deep) + 0.03;
	}

	@Override
	public void draw(Canvas c) {
		int w = c.width;
		body(c);
		tail(c);
		for (int i = 0; i < 5; i++) c.light(w * (i + 0.5) / 5, -9, 4, 0xffd58a, 14, 0.25);
		c.light(w + 14, -8, 4, 0xffb060, 18, 0.35);
		c.flush();
		c.field((x, y) -> field(c, x, y));
		frame(c);
		double headY = 1.4 + 0.5 * c.wave(1);
		neck(c, headY);
		double jaw = 1.2 + 0.9 * Math.max(0, c.wave(1, 0.1));
		mouth(c, headY, jaw);
		head(c, headY);
		c.light(-27, -4, 4, 0xffcf60, 17, 0.8);
		c.flush();
		eye(c, headY);
		for (int side = 1; side >= -1; side -= 2) {
			boolean low = side > 0;
			double later = low ? 0 : 0.3;
			c.tube(HORN, 0.12, curve(0.62, 0.22, 16, p(HEAD_X - 7.4, headY + 0.8 + side * 0.6), p(HEAD_X - 10.5, headY + 3 + side * 2.4),
					p(HEAD_X - 10.5 + c.wave(1, later) * 1.2, headY + 6 + side * 3),
					p(HEAD_X - (low ? 15 : 13) + c.wave(1, later + 0.1) * 1.6, headY + (low ? 9.6 : 4.4) + c.wave(1, later + 0.4) * 1.4)));
		}
		claw(c, 2, -0.4);
		c.flush();
		pearl(c);
	}

	private static double[] field(Canvas c, double x, double y) {
		double a = mod(x + Math.floor(y / 2.2) % 2 * 2, 4) - 2;
		double b = mod(y, 2.2);
		boolean gap = length(a / 2, (b - 0.2) / 2.1) > 0.82;
		double shine = smooth(0.25, 0, Math.abs(mod((x - y) / (c.width + 20) - c.time, 1) - 0.5) * 3);
		return add(mix(gap ? 0x041009 : 0x0b2a1e, 0x0f3a29, (1 - b / 2.2) * 0.6), shine * (gap ? 0.3 : 1), 4, 30, 14);
	}

	// the waves travel to the tail
	private static void body(Canvas c) {
		int w = c.width;
		long waves = Math.max(2, Math.round((w - 8) / 38.0));
		double[][] points = new double[(int) (w * 1.2) + 1][];
		int count = 0;
		for (double x = 4; x <= w - 3; x += 0.9) {
			double part = (x - 4) / (w - 7);
			double y = 1.6 - 6.3 * Math.max(0, Math.sin(Shades.TURN * (part * waves - c.time) + 0.6)) * (0.8 + 0.2 * Math.sin(part * 9));
			points[count++] = p(x, y, Shades.lerp(3, 2.3, part));
		}
		points = Arrays.copyOf(points, count);
		for (int i = 2; i < count - 1; i += 2) {
			if (points[i][1] <= -1) fin(c, points[i], points[i + 1], 2.1, 1.3, 1.1, 1.3);
		}
		scales(c, -1, points);
	}

	private static void fin(Canvas c, double[] from, double[] to, double high, double back, double lean, double ahead) {
		double dx = to[0] - from[0];
		double dy = to[1] - from[1];
		double size = length(dx, dy);
		if (size == 0) size = 1;
		double up = from[2] + high;
		c.facet(c.newShape(), MANE, -0.3, -0.6, 0.6, 0.02, p(from[0] - dx * back, from[1] - dy * back), p(from[0] + dy / size * up + dx * lean, from[1] - dx / size * up + dy * lean),
				p(from[0] + dx * ahead, from[1] + dy * ahead));
	}

	private static void tail(Canvas c) {
		int w = c.width;
		double swing = c.wave(1);
		double lift = c.wave(1, 0.2);
		double[] bend = p(w + 15.5 + swing * 1.4, 0.5 + swing);
		double[][] end = curve(1.15, 0.35, 10, bend, p(w + 13.6 + swing * 1.5, -4), p(w + 18 + swing * 2, -7.5 + lift), p(w + 22 + swing * 2.2, -6 + lift));
		double[][] tail = Lines.join(curve(2.7, 1.2, 20, p(w - 7, 5), p(w + 8, 13), p(w + 19 + swing, 9.5 + lift), bend), Arrays.copyOfRange(end, 1, end.length));
		for (int i = 3; i < tail.length - 3; i += 2) fin(c, tail[i], tail[i + 1], 1.9, 0.8, 1, 0.9);
		scales(c, -1, tail);
		double[] tip = tail[tail.length - 1];
		for (int i = 0; i < 5; i++) {
			double angle = -1.15 + i * 0.52 + 0.16 * c.wave(1, i * 0.13);
			double size = 6.6 - Math.abs(i - 2) * 0.7;
			c.tube(MANE, 0.03, curve(1.15, 0.15, 8, p(tip[0] - 1, tip[1]), Axis.turned(tip[0], tip[1], angle).at(2, 0), Axis.turned(tip[0], tip[1], angle + 0.2).at(4.4, 0),
					Axis.turned(tip[0], tip[1], angle - 0.15).at(size, 0)));
		}
	}

	private static void frame(Canvas c) {
		int w = c.width;
		c.slab(-0.6, -1.3, w + 0.6, 1, 0.45, LACQUER, 0.05);
		c.slab(-0.6, 9.1, w + 0.6, 11, 0.45, LACQUER);
		c.tube(GOLD, p(-0.4, -1.25, 0.5), p(w + 0.4, -1.25, 0.5));
		c.tube(GOLD, -0.05, p(1.4, 0.85, 0.42), p(w - 1.4, 0.85, 0.42));
		c.tube(GOLD, -0.05, p(-0.4, 10.85, 0.5), p(w + 0.4, 10.85, 0.5));
		c.tube(GOLD, -0.1, p(1.4, 9.2, 0.4), p(w - 1.4, 9.2, 0.4));
		for (int x = 6; x < w - 4; x += 8) {
			for (double y : new double[]{-0.2, 10.05}) {
				c.tube(GOLD, -0.06, p(x - 1.8, y + 0.35, 0.3), p(x - 1.8, y - 0.4, 0.3), p(x, y - 0.4, 0.3), p(x, y + 0.3, 0.3), p(x + 1.5, y + 0.3, 0.28));
			}
		}
		c.slab(-0.6, -1.6, 1.4, 11.3, 0.5, GOLD, -0.02);
		c.slab(w - 1.4, -1.6, w + 0.6, 11.3, 0.5, GOLD, -0.02);
		c.flush();
	}

	private static void claw(Canvas c, double x, double y) {
		scales(c, -1, p(x - 7, y - 1.5, 1.7), p(x - 3.4, y - 2.6, 1.6), p(x - 1.4, y - 0.9, 1.5));
		for (int i = 0; i < 3; i++) {
			double at = x - 1.4 + i * 1.6;
			c.tube(JADE, 0.05, p(x - 1.2, y - 0.8, 0.95), p(at + 0.4, y + 0.1, 0.8), p(at + 0.7, y + 1.1, 0.7));
			c.tube(HORN, 0.08, p(at + 0.7, y + 1.1, 0.62), p(at + 0.6, y + 2.7, 0.12));
		}
	}

	private static void neck(Canvas c, double y) {
		double[][] neck = curve(3.1, 3.9, 18, p(7.5, 0), p(3, -10.5), p(-4, -8.4 + y), p(HEAD_X + 4, y + 1));
		for (int i = 0; i < 9; i++) {
			double part = i / 8.0;
			double[] from = neck[(int) (3 + part * 14)];
			double angle = -1.15 - part * 0.35 + 0.18 * c.wave(1, i * 0.11);
			double size = 7.4 - part * 1.2;
			c.tube(MANE, -0.02 + part * 0.05, curve(1.3, 0.15, 8, p(from[0], from[1] - 1.4),
					p(from[0] + Math.cos(angle) * size * 0.5, from[1] - 2.5 + Math.sin(angle) * size * 0.45), p(from[0] + 4 + part * 1.5, from[1] - size * 0.75),
					p(from[0] + 5.6 + c.wave(1, part * 0.4), from[1] - size * 0.8 + c.wave(1, part * 0.3 + 0.2))));
		}
		scales(c, 1, neck);
		c.flush();
		for (int i = 0; i < 5; i++) {
			c.tube(MANE, -0.04, curve(1.35, 0.15, 9, p(HEAD_X + 4, y + 1.5), p(HEAD_X + 7 + i * 0.3, y + 1 + i * 1.2),
					p(HEAD_X + 8.6, y + 3 + i * 1.3 + c.wave(1, i * 0.12) * 0.6), p(HEAD_X + 11.6 - i * 1.5, y + 4.4 + i * 1.65 + c.wave(1, i * 0.15))));
		}
	}

	private static void mouth(Canvas c, double y, double jaw) {
		c.tube((along, across) -> across < -0.15 ? BELLY : JADE, -0.12, (along, across) -> across < -0.15 ? -0.05 : 0, p(HEAD_X + 3.4, y + 3, 2.2),
				p(HEAD_X - 2, y + 4.4 + jaw * 0.6, 1.5), p(HEAD_X - 7.6, y + 4.2 + jaw, 1.05));
		for (int i = 0; i < 4; i++) {
			double x = HEAD_X - 7.2 + i * 1.7;
			double foot = y + 3.8 + jaw - 0.1 * i;
			c.facet(c.newShape(), PEARL, -0.3, -0.3, 0.8, 0, p(x, foot), p(x + 0.6, y + 2 + jaw * 0.8), p(x + 1.2, foot));
		}
		c.flush();
		c.glowing(HEAD_X - 7, y + 1.6, HEAD_X + 2, y + 4.2 + jaw, (px, py) -> {
			double part = (px - HEAD_X + 7) / 9;
			return py < y + 3.7 + jaw * (1 - part) && c.isEmpty(px, py) ? mix(0x5a0c10, 0x1c0406, 1 - part) : null;
		});
	}

	private static void horn(Canvas c, double x, double y, double higher, double lighter) {
		c.tube(HORN, lighter, (along, across) -> mod(along, 1.7) < 0.45 ? -0.2 : 0, curve(1.85, 0.25, 14, p(HEAD_X + 3 + x * 0.5, y - 2.4 - higher * 0.2),
				p(HEAD_X + 3.4 + x, y - 9 - higher), p(HEAD_X + 8 + x, y - 10 - higher), p(HEAD_X + 8.4 + x * 1.6, y - 16.5 - higher)));
	}

	private static void head(Canvas c, double y) {
		double x = HEAD_X;
		horn(c, 1.6, y, 0, -0.12);
		horn(c, 0.2, y, 1, 0.04);
		for (int i = 0; i < 5; i++) {
			c.facet(c.newShape(), PEARL, -0.3, -0.2, 0.9, 0, p(x - 7.4 + i * 1.8, y + 1.6), p(x - 6.8 + i * 1.8, y + (i == 0 ? 4.5 : 3.6)), p(x - 6.1 + i * 1.8, y + 1.6));
		}
		c.ball(x + 2.4, y - 0.3, 5.1, 4.4, JADE, 0, (a, b) -> chance((int) Math.floor(a * 8 + 20), (int) Math.floor(b * 7 + 20)) < 0.14 ? -0.1 : 0);
		c.tube(JADE, 0.02, p(x + 1.5, y - 0.2, 3), p(x - 3, y + 0.1, 2.3), p(x - 6.4, y - 0.2, 2), p(x - 8.4, y + 0.2, 1.75));
		c.ball(x - 8, y - 1.5, 1.35, 1.1, JADE, 0.1);
		c.tube(JADE, -0.14, p(x - 8.6, y + 1.8, 0.6), p(x - 3, y + 2.2, 0.7), p(x + 2.4, y + 2.8, 0.8));
		c.tube(JADE, 0.12, p(x - 2.6, y - 2.1, 0.8), p(x + 0.4, y - 3.4, 1.3), p(x + 4.4, y - 3.6, 0.7));
		c.tube(JADE, 0.06, p(x + 4.2, y - 0.4, 1.2), p(x + 7.6, y - 2.6, 0.8), p(x + 9.8, y - 2.4, 0.15));
	}

	private static void eye(Canvas c, double y) {
		c.glowing(HEAD_X - 1.6, y - 2.2, HEAD_X + 2, y + 0.4, (px, py) -> {
			double a = px - HEAD_X - 0.1;
			double away = length(a / 1.75, (py - y + 1) / 1.15);
			if (away > 1) return null;
			return Math.abs(a + 0.2) < 0.32 && away < 0.95 ? Shades.rgb(0x1a0a00) : gradient(away, 0xfff8c0, 0xffd23a, 0xe07a10);
		});
		c.glow(HEAD_X, y - 1, 4, 0xffc83a, 0.42);
		c.dot(HEAD_X - 8.6, y - 0.4, 1, 0x021008, 1);
		c.dot(HEAD_X - 8.1, y - 0.4, 1, 0x021008, 1);
	}

	private static void pearl(Canvas c) {
		double x = -28.2 + 0.9 * c.wave(1, 0.25);
		double y = -3 + 1.1 * c.wave(1);
		for (int i = 0; i < 7; i++) {
			double angle = Shades.TURN * (c.time + i / 7.0);
			double size = 3.6 + 0.5 * c.wave(2, i * 0.2);
			c.dot(x + Math.cos(angle) * size, y + Math.sin(angle) * size, 2, gradient(mod(i * 0.37, 1), 0xff8a20, 0xffd050, 0xfff4b0), 0.8);
		}
		c.glow(x, y, 8, 0xffb030, 0.6 + 0.1 * c.wave(2));
		c.ball(x, y, 2.7, 2.7, GLOWING_PEARL, 0.04);
		c.flush(false, 0.35);
	}
}
