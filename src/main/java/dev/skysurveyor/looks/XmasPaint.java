package dev.skysurveyor.looks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.skysurveyor.settings.LooksSettings.Snow;
import dev.skysurveyor.settings.LooksSettings.Style;

import static dev.skysurveyor.looks.Pix.breath;
import static dev.skysurveyor.looks.Pix.h2;
import static dev.skysurveyor.looks.Pix.rgb;

public final class XmasPaint {
	public record Opts(Style style, int accent, double opacity, Snow snow, long t) {
	}

	private static final int LINK_GAP = 10;
	private static final int LINK_OVERLAP = 6;
	private static final int HEADROOM = 16;
	private static final int SNOW_DEPTH = 2;
	private static final int TREE_ROOM = 13;
	private static final int GARLAND_UP = 3;
	private static final int SNOW_NEED = 8;
	private static final int GARLAND_NEED = 6;
	private static final int OPEN_MIN = 24;
	private static final int BOW_COVER = 6;
	private static final double[] FLAKE = rgb(0xDCE8F6);
	private static final double[] BLACK = rgb(0);

	private XmasPaint() {
	}

	public static int[] room(Style style) {
		return style == Style.GARLAND ? new int[] { 1, 3, 1, 1 } : new int[] { 1, 2, 1, 1 };
	}

	static int[] margin(Style style) {
		return style == Style.GARLAND ? new int[] { 6, 2, 4, 2 } : new int[] { 17, 6, 2, 2 };
	}

	public static void plan(List<El> els) {
		El hero = biggest(els, HEADROOM);
		if (hero == null) hero = biggest(els, Integer.MIN_VALUE);
		for (El e : els) {
			e.seed = Pix.strHash(e.id);
			e.hero = e == hero;
			e.below = e.above = e.belowScreen = e.aboveScreen = null;
			e.surfY = null;
		}
		for (El a : els) {
			for (El b : els) {
				if (a == b) continue;
				int g = b.y - (a.y + a.h);
				int x0 = Math.max(a.x, b.x);
				int x1 = Math.min(a.x + a.w, b.x + b.w);
				if (g < 0 || g > LINK_GAP || x1 - x0 < LINK_OVERLAP) continue;
				a.belowScreen = new El.Link(g, x0 - a.x, x1 - a.x);
				b.aboveScreen = new El.Link(g, x0 - b.x, x1 - b.x);
				a.below = local(a.belowScreen, a.scale());
				b.above = local(b.aboveScreen, b.scale());
			}
		}
	}

	private static El biggest(List<El> els, int minY) {
		El best = null;
		for (El e : els) {
			if (e.kind != El.Kind.HUD || e.y < minY) continue;
			if (best == null || (long) e.w * e.h > (long) best.w * best.h) best = e;
		}
		return best;
	}

	private static El.Link local(El.Link l, double scale) {
		return scale == 1 ? l
				: new El.Link((int) Math.round(l.gap() / scale), (int) Math.round(l.x0() / scale), (int) Math.round(l.x1() / scale));
	}

	public static Buf paint(El e, Opts o) {
		int[] m = margin(o.style);
		Buf b = new Buf(e.bw + m[2] + m[3], e.bh + m[0] + m[1], m[2], m[0]);
		panel(b, e, o.opacity);
		flakes(b, e, o);
		if (o.style == Style.GARLAND) garland(b, e, o);
		else snowfall(b, e, o.t);
		return b;
	}

	private static void panel(Buf b, El e, double opacity) {
		int w = e.bw;
		int h = e.bh;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				boolean edge = x == 0 || y == 0 || x == w - 1 || y == h - 1;
				b.set(x, y, edge ? XmasArt.EDGE : XmasArt.PANEL, opacity);
			}
		}
		if (e.kind == El.Kind.BOARD && e.header > 0) {
			for (int x = 1; x < w - 1; x++) b.set(x, e.header, XmasArt.EDGE, opacity);
		}
	}

	// behind the text and inside the box only, so the snow never covers the game
	private static void flakes(Buf b, El e, Opts o) {
		if (o.snow == Snow.OFF) return;
		int w = e.bw;
		int top = room(o.style)[1] + 1;
		int fall = e.bh - 1 - top;
		if (w < 8 || fall < 8) return;
		int n = Math.max(1, (int) Math.round(w * fall / (o.snow == Snow.HEAVY ? 260.0 : 520.0)));
		double sec = o.t / 1000.0;
		for (int j = 0; j < n; j++) {
			double depth = h2(j, 2, e.seed);
			double y = (sec * (3 + depth * 4) + h2(j, 3, e.seed) * fall) % fall;
			int x = (int) Math.round(2 + h2(j, 1, e.seed) * (w - 5) + 1.4 * Math.sin(sec * (0.4 + h2(j, 5, e.seed) * 0.5) + j * 1.7));
			double fade = Math.min(1, Math.min(y, fall - 1 - y) / 3.0);
			if (x < 1 || x > w - 2) continue;
			b.put(x, top + (int) y, FLAKE, (0.16 + depth * 0.2) * fade);
		}
	}

	private static void snowfall(Buf b, El e, long t) {
		cap(b, e);
		icicles(b, e, t);
		int tx = e.bw - TREE_ROOM;
		if (e.hero && e.kind == El.Kind.HUD && tx > 12 && !sheltered(e, tx, LINK_GAP + 1) && !sheltered(e, tx + 8, LINK_GAP + 1)) {
			int ty = e.surf(tx + 4) - XmasArt.TREE.length + 2;
			stamp(b, XmasArt.TREE, tx, ty, null);
			b.put(tx + 4, ty, XmasArt.SNOW_TOP, 0.5 * breath(t, 0.3, 2600));
		}
	}

	// under a box closer than the decoration is high, a strip too short to decorate beside that box counts too
	private static boolean sheltered(El e, int x, int need) {
		if (e.above == null || e.above.gap() >= need) return false;
		int x0 = e.above.x0() < OPEN_MIN ? 0 : e.above.x0();
		int x1 = e.bw - e.above.x1() < OPEN_MIN ? e.bw : e.above.x1();
		return x >= x0 && x < x1;
	}

	private static int[] snowHeights(El e) {
		int w = e.bw;
		int[] up = new int[w];
		Arrays.fill(up, SNOW_DEPTH);
		int x = 3 + (int) (h2(0, 1, e.seed) * 5);
		for (int i = 0; x < w - 3; i++) {
			int[] mound = XmasArt.MOUNDS[(int) (h2(i, 2, e.seed) * XmasArt.MOUNDS.length)];
			if (x + mound.length <= w - 3) System.arraycopy(mound, 0, up, x, mound.length);
			x += mound.length + 3 + (int) (h2(i, 3, e.seed) * 9);
		}
		for (x = 0; x < w; x++) {
			if (sheltered(e, x, SNOW_NEED) || x == 0 || x == w - 1) up[x] = 1;
		}
		for (x = 1; x < w; x++) up[x] = Math.min(up[x], up[x - 1] + 1);
		for (x = w - 2; x >= 0; x--) up[x] = Math.min(up[x], up[x + 1] + 1);
		return up;
	}

	private static void cap(Buf b, El e) {
		int w = e.bw;
		int[] up = snowHeights(e);
		e.surfY = new Integer[w];
		for (int x = -1; x <= w; x++) {
			boolean side = x < 0 || x >= w;
			int in = Math.clamp(x, 0, w - 1);
			if (side && sheltered(e, in, SNOW_NEED)) continue;
			int top = side ? -1 : -up[x];
			int bottom = side ? 2 : drip(e, x, up);
			boolean slope = !side && x > 0 && up[x - 1] > up[x];
			for (int y = top; y <= bottom; y++) {
				double[] c = y == top ? (slope ? XmasArt.SNOW : XmasArt.SNOW_TOP)
						: y == bottom ? (bottom > 0 ? XmasArt.SNOW_SHADE : XmasArt.SNOW_MID)
						: y == bottom - 1 && bottom > 0 ? XmasArt.SNOW_MID : XmasArt.SNOW;
				b.set(x, y, c, 1);
			}
			if (!side) {
				b.put(x, bottom + 1, BLACK, 0.35);
				e.surfY[x] = top;
			}
		}
	}

	private static int drip(El e, int x, int[] up) {
		if (x < 2 || x >= e.bw - 2 || up[x] < SNOW_DEPTH) return 0;
		return XmasArt.DRIPS.charAt(Math.floorMod(x + e.seed, XmasArt.DRIPS.length())) - '0';
	}

	private static void icicles(Buf b, El e, long t) {
		int w = e.bw;
		int h = e.bh;
		int count = w >= 120 ? 3 : w >= 56 ? 2 : w >= 20 ? 1 : 0;
		List<int[]> tips = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			String[] ice = XmasArt.ICE[(e.seed + i) % XmasArt.ICE.length];
			int len = ice[0].length();
			int slot = (e.seed + i) % 3;
			int x0 = slot == 0 ? 3 : slot == 1 ? w - 3 - len : w * 3 / 5 - len / 2;
			for (int r = 0; r < ice.length; r++) {
				for (int c = 0; c < len; c++) {
					char ch = ice[r].charAt(c);
					int x = x0 + c;
					boolean frozen = e.below != null && x >= e.below.x0() && x < e.below.x1() && r >= e.below.gap();
					if (ch == '.' || frozen) continue;
					b.set(x, h + r, XmasArt.colour(ch, null), 1);
					if (ch == 'j') tips.add(new int[] { x, h + r });
				}
			}
		}
		if (tips.isEmpty()) return;
		long tt = t + e.seed * 400L;
		int[] tip = tips.get((int) (h2((int) Math.floorDiv(tt, 3400), 4, e.seed) * tips.size()));
		double f = Math.floorMod(tt, 3400) / 3400.0;
		if (f < 0.3) b.put(tip[0], tip[1], XmasArt.SNOW_TOP, Math.sin(f / 0.3 * Math.PI));
	}

	private static void garland(Buf b, El e, Opts o) {
		int w = e.bw;
		String[] rows = XmasArt.GARLAND;
		int period = rows[0].length();
		double[] accent = rgb(o.accent);
		e.surfY = new Integer[w];
		boolean bow = !sheltered(e, 0, GARLAND_NEED) && w > 24;
		for (int x = -1; x <= w; x++) {
			boolean in = x >= 0 && x < w;
			if (sheltered(e, Math.clamp(x, 0, w - 1), GARLAND_NEED) || bow && x < BOW_COVER) {
				if (in) e.surfY[x] = 0;
				continue;
			}
			int u = Math.floorMod(x + 1, period);
			for (int r = 0; r < rows.length; r++) {
				double[] c = XmasArt.colour(rows[r].charAt(u), accent);
				if (c != null) b.set(x, r - GARLAND_UP, c, 1);
			}
			if (in) e.surfY[x] = rows[0].charAt(u) != '.' ? -GARLAND_UP : rows[1].charAt(u) != '.' ? 1 - GARLAND_UP : 2 - GARLAND_UP;
		}
		for (int x = bow ? BOW_COVER : 0; x < w; x++) {
			if (Math.floorMod(x + 1, period) != XmasArt.GARLAND_LIGHT || sheltered(e, x, GARLAND_NEED)) continue;
			double glow = 0.5 + 0.5 * breath(o.t, h2(x, 1, e.seed), 2800 + h2(x, 2, e.seed) * 2200);
			b.put(x, 0, XmasArt.LIGHT, 0.45 + 0.55 * glow);
			b.put(x - 1, 0, XmasArt.LIGHT, glow * 0.3);
			b.put(x + 1, 0, XmasArt.LIGHT, glow * 0.3);
			b.put(x, -1, XmasArt.LIGHT, glow * 0.3);
			b.put(x, 1, XmasArt.LIGHT, glow * 0.3);
		}
		if (bow) stamp(b, XmasArt.BOW, -3, -5, accent);
	}

	private static void stamp(Buf b, String[] rows, int x0, int y0, double[] accent) {
		for (int y = 0; y < rows.length; y++) {
			for (int x = 0; x < rows[y].length(); x++) {
				double[] c = XmasArt.colour(rows[y].charAt(x), accent);
				if (c != null) b.set(x0 + x, y0 + y, c, 1);
			}
		}
	}
}
