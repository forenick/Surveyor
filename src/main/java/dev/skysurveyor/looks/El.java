package dev.skysurveyor.looks;

// w and h are on screen, bw and bh before the box's own scale
public final class El {
	public enum Kind {
		HUD, BOARD
	}

	record Link(int gap, int x0, int x1) {
	}

	final String id;
	final Kind kind;
	final int x;
	final int y;
	final int w;
	final int h;
	final int bw;
	final int bh;
	final boolean ground;
	final int header;

	int seed;
	boolean hero;
	Link below;
	Link above;
	Link belowScreen;
	Link aboveScreen;
	Integer[] surfY;

	public El(String id, Kind kind, int x, int y, int w, int h, int bw, int bh, boolean ground, int header) {
		this.id = id;
		this.kind = kind;
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.bw = bw;
		this.bh = bh;
		this.ground = ground;
		this.header = header;
	}

	public String id() {
		return id;
	}

	double scale() {
		return bw == 0 ? 1 : (double) w / bw;
	}

	int surf(int x) {
		if (surfY == null || x < 0 || x >= surfY.length || surfY[x] == null) return 0;
		return surfY[x];
	}
}
