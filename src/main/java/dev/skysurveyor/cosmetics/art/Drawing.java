package dev.skysurveyor.cosmetics.art;

// the plates that are drawn for exactly the width of a name, a loop of a few seconds
public enum Drawing {
	SURVEYOR(new SurveyorArt(), 18),
	FIRST_IN(new FirstInArt(), 19),
	GRAVE_TIDE(new GraveTideArt(), 7),
	OVERGROWN(new OvergrownArt(), 6),
	MOUNTAIN(new MountainArt(), 15),
	CROWN(new CrownArt(), 16),
	OLD_ONE(new OldOneArt(), 9);

	static final int FRAMES = 48;
	private static final int LOOP_MILLIS = 4000;
	public static final int DETAIL = Canvas.DETAIL;
	// room over the plate for what sticks out, in pixels of the game's text
	public static final int ABOVE = Canvas.ABOVE;
	public static final int HIGH = Canvas.HIGH / DETAIL;
	// one sheet with all frames, a single column of them is too high for some graphics cards
	private static final int COLUMNS = 4;
	private static final int STEP = 4;

	public interface Pixels {
		void set(int x, int y, int argb);
	}

	// how far a line above the name moves up
	public final int raise;
	private final Art art;

	Drawing(Art art, int raise) {
		this.art = art;
		this.raise = raise;
	}

	// names of almost the same width share one sheet
	public static int fit(int width) {
		return (width + STEP - 1) / STEP * STEP;
	}

	public static int wide(int width) {
		return width + 2 * Canvas.BESIDE;
	}

	public static int sheetWide(int width) {
		return Canvas.wide(width) * COLUMNS;
	}

	public static int sheetHigh() {
		return Canvas.HIGH * FRAMES / COLUMNS;
	}

	public static int frame(long millis) {
		return (int) (millis % LOOP_MILLIS * FRAMES / LOOP_MILLIS);
	}

	public static int left(int width, int frame) {
		return frame % COLUMNS * Canvas.wide(width);
	}

	public static int top(int frame) {
		return frame / COLUMNS * Canvas.HIGH;
	}

	public void sheet(int width, Pixels out) {
		for (int frame = 0; frame < FRAMES; frame++) frame(width, frame, left(width, frame), top(frame), out);
	}

	void frame(int width, int frame, int left, int top, Pixels out) {
		Canvas canvas = new Canvas(width, frame / (double) FRAMES);
		art.draw(canvas);
		for (int y = 0; y < Canvas.HIGH; y++) {
			for (int x = 0; x < Canvas.wide(width); x++) out.set(left + x, top + y, canvas.argb(x, y));
		}
	}
}
