package dev.skysurveyor.screen;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;

// says better than average without the colour. drawn, because not every font has an arrow
final class UpArrow extends BaseUIComponent {
	static final int WIDTH = 5;
	private static final int HEIGHT = 7;
	private static final int GREEN = 0xFF55FF55;
	private static final int SHADOW = 0xFF153F15;

	UpArrow() {
		sizing(Sizing.fixed(WIDTH), Sizing.fixed(HEIGHT));
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		arrow(graphics, x + 1, y + 1, SHADOW);
		arrow(graphics, x, y, GREEN);
	}

	private static void arrow(OwoUIGraphics graphics, int x, int y, int colour) {
		graphics.fill(x + 2, y, x + 3, y + HEIGHT, colour);
		graphics.fill(x + 1, y + 1, x + 4, y + 2, colour);
		graphics.fill(x, y + 2, x + 1, y + 3, colour);
		graphics.fill(x + 4, y + 2, x + 5, y + 3, colour);
	}
}
