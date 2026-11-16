package dev.skysurveyor.hud;

// sizes = display choices from docs/mockups/hud-graphs-v1.html
public sealed interface HudGraph {
	int ABOVE = 1;
	int BELOW = 2;

	int height();

	// text area at least this wide
	int minWidth();

	// fill 0..1, argb
	record Bar(double fill, int argb) implements HudGraph {
		public static final int HEIGHT = 3;
		public static final int MIN_WIDTH = 60;
		public static final int TRACK = 0x28FFFFFF;

		public Bar {
			fill = Math.clamp(fill, 0, 1);
		}

		@Override
		public int height() {
			return HEIGHT;
		}

		@Override
		public int minWidth() {
			return MIN_WIDTH;
		}

		// whole pixels of a w wide bar
		public int filled(int width) {
			return (int) Math.round(fill * width);
		}
	}
}
