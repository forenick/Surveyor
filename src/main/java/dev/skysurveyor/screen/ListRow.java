package dev.skysurveyor.screen;

import java.util.function.BooleanSupplier;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;

// a row that says when the mouse comes over it. the row the answer is about stays lit
final class ListRow extends FlowLayout {
	static final int LIT = 0x1BFFFFFF;
	private final BooleanSupplier shown;
	private final Runnable point;

	ListRow(int height, BooleanSupplier shown, Runnable point) {
		super(Sizing.fill(100), Sizing.fixed(height), Algorithm.HORIZONTAL);
		this.shown = shown;
		this.point = point;
		verticalAlignment(VerticalAlignment.CENTER);
		surface(Parts.ROW);
		cursorStyle(CursorStyle.HAND);
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		if (!shown.getAsBoolean() && over(this, mouseX, mouseY)) point.run();
		super.draw(graphics, mouseX, mouseY, partialTicks, delta);
		if (shown.getAsBoolean()) graphics.fill(x, y, x + width, y + height, LIT);
	}

	// a row scrolled out of its list, or under an open menu, still has the mouse in its box
	static boolean over(UIComponent row, int mouseX, int mouseY) {
		if (!row.isInBoundingBox(mouseX, mouseY) || row.root() == null) return false;
		for (UIComponent at = row.root().childAt(mouseX, mouseY); at != null; at = at.parent()) if (at == row) return true;
		return false;
	}
}
