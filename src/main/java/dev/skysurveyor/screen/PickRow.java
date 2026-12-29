package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;

// a row to click. the picked one has an edge around it, the one under the mouse is lit
class PickRow extends FlowLayout {
	private boolean picked;

	PickRow(int width, Metrics look, String what, Runnable click) {
		super(Sizing.fixed(width), Sizing.fixed(look.row()), Algorithm.HORIZONTAL);
		verticalAlignment(VerticalAlignment.CENTER);
		padding(Insets.left(look.cellPad()));
		surface(Parts.ROW);
		ScreenParts.clickable(this, what, click);
	}

	void picked(boolean on) {
		picked = on;
		surface(on ? Parts.picked(true, true) : Parts.ROW);
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		super.draw(graphics, mouseX, mouseY, partialTicks, delta);
		if (!picked && ListRow.over(this, mouseX, mouseY)) graphics.fill(x, y, x + width, y + height, ListRow.LIT);
	}
}
