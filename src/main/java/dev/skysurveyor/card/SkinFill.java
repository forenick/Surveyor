package dev.skysurveyor.card;

public final class SkinFill {
	public static final int SKIN = 64;

	public record Layer(int width, int height, int[] argb) {
		public Layer {
			if (argb.length != width * height) throw new IllegalArgumentException("layer is " + argb.length + " pixels, not " + width + "x" + height);
		}
	}

	public record Pose(Layer inner, Layer outer, Layer prop) {
		public Pose {
			if (!same(inner, outer) || prop != null && !same(inner, prop)) throw new IllegalArgumentException("pose layers differ in size");
		}

		private static boolean same(Layer a, Layer b) {
			return a.width() == b.width() && a.height() == b.height();
		}
	}

	private SkinFill() {
	}

	public static Layer fill(int[] skin, Pose pose) {
		if (skin.length != SKIN * SKIN) throw new IllegalArgumentException("skin is " + skin.length + " pixels, not 64x64");
		int n = pose.inner().argb().length;
		float[] r = new float[n], g = new float[n], b = new float[n], a = new float[n];
		layer(skin, pose.inner().argb(), true, r, g, b, a);
		layer(skin, pose.outer().argb(), false, r, g, b, a);
		if (pose.prop() != null) prop(pose.prop().argb(), r, g, b, a);
		int[] out = new int[n];
		for (int i = 0; i < n; i++) {
			if (a[i] <= 0) continue;
			float d = Math.max(a[i], 1e-6f);
			out[i] = byteOf(a[i]) << 24 | byteOf(r[i] / d) << 16 | byteOf(g[i] / d) << 8 | byteOf(b[i] / d);
		}
		return new Layer(pose.inner().width(), pose.inner().height(), out);
	}

	private static void layer(int[] skin, int[] map, boolean opaque, float[] r, float[] g, float[] b, float[] a) {
		for (int i = 0; i < map.length; i++) {
			int m = map[i];
			if ((m >>> 24) <= 127) continue;
			// a map pixel: red and green are the skin's x and y times 4, blue is the light
			int u = (m >> 16 & 0xFF) / 4;
			int v = (m >> 8 & 0xFF) / 4;
			float lit = (m & 0xFF) / 255f;
			int c = skin[v * SKIN + u];
			float k = opaque ? 1f : (c >>> 24) / 255f;
			blend(i, (c >> 16 & 0xFF) / 255f * lit, (c >> 8 & 0xFF) / 255f * lit, (c & 0xFF) / 255f * lit, k, r, g, b, a);
		}
	}

	private static void prop(int[] map, float[] r, float[] g, float[] b, float[] a) {
		for (int i = 0; i < map.length; i++) {
			int p = map[i];
			float k = (p >>> 24) / 255f;
			if (k <= 0) continue;
			blend(i, (p >> 16 & 0xFF) / 255f, (p >> 8 & 0xFF) / 255f, (p & 0xFF) / 255f, k, r, g, b, a);
		}
	}

	private static void blend(int i, float red, float green, float blue, float k, float[] r, float[] g, float[] b, float[] a) {
		float keep = 1 - k;
		r[i] = r[i] * keep + red * k;
		g[i] = g[i] * keep + green * k;
		b[i] = b[i] * keep + blue * k;
		a[i] = Math.max(a[i], k);
	}

	private static int byteOf(float value) {
		return (int) Math.rint(Math.min(Math.max(value, 0f), 1f) * 255f);
	}

	public static int[] skin64(int width, int height, int[] argb) {
		if (width != SKIN || height != SKIN && height != SKIN / 2 || argb.length != width * height) {
			throw new IllegalArgumentException("skin is " + width + "x" + height);
		}
		int[] s = new int[SKIN * SKIN];
		System.arraycopy(argb, 0, s, 0, argb.length);
		boolean legacy = height == SKIN / 2;
		if (legacy) {
			copy(s, 4, 16, 16, 32, 4, 4);
			copy(s, 8, 16, 16, 32, 4, 4);
			copy(s, 0, 20, 24, 32, 4, 12);
			copy(s, 4, 20, 16, 32, 4, 12);
			copy(s, 8, 20, 8, 32, 4, 12);
			copy(s, 12, 20, 16, 32, 4, 12);
			copy(s, 44, 16, -8, 32, 4, 4);
			copy(s, 48, 16, -8, 32, 4, 4);
			copy(s, 40, 20, 0, 32, 4, 12);
			copy(s, 44, 20, -8, 32, 4, 12);
			copy(s, 48, 20, -16, 32, 4, 12);
			copy(s, 52, 20, -8, 32, 4, 12);
		}
		opaque(s, 0, 0, 32, 16);
		if (legacy) notchHack(s, 32, 0, 64, 32);
		opaque(s, 0, 16, 64, 32);
		opaque(s, 16, 48, 48, 64);
		return s;
	}

	private static void copy(int[] s, int x0, int y0, int dx, int dy, int w, int h) {
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				s[(y0 + dy + y) * SKIN + x0 + dx + w - 1 - x] = s[(y0 + y) * SKIN + x0 + x];
			}
		}
	}

	private static void opaque(int[] s, int x0, int y0, int x1, int y1) {
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) s[y * SKIN + x] |= 0xFF000000;
		}
	}

	private static void notchHack(int[] s, int x0, int y0, int x1, int y1) {
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				if ((s[y * SKIN + x] >>> 24) < 128) return;
			}
		}
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) s[y * SKIN + x] &= 0xFFFFFF;
		}
	}
}
