package dev.skysurveyor.screen;

import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.util.Guard;

// folds the sidebar away on a small screen. folded, it says which page is open
final class FoldButton extends PackButton {
	private static final int LINES = 8;
	private static final int GAP = 5;
	private static final int PAD = 5;

	FoldButton(String page, Runnable click) {
		super(Component.literal(page), b -> Guard.run("fold sidebar", click));
		verticalSizing(Sizing.fixed(HEIGHT));
		horizontalSizing(Sizing.fixed(page.isEmpty() ? HEIGHT : LINES + GAP + Minecraft.getInstance().font.width(page) + 2 * PAD));
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		renderer.draw((OwoUIGraphics) graphics, this, delta);
		boolean alone = getMessage().getString().isEmpty();
		int left = getX() + (alone ? (width - LINES) / 2 : PAD);
		int top = getY() + (height - 7) / 2;
		for (int y = top; y < top + 9; y += 3) {
			graphics.fill(left + 1, y + 1, left + LINES + 1, y + 2, 0xFF3F3F3F);
			graphics.fill(left, y, left + LINES, y + 1, 0xFFFFFFFF);
		}
		Font font = Minecraft.getInstance().font;
		if (!alone) graphics.text(font, getMessage(), left + LINES + GAP, getY() + (height - 8) / 2, 0xFFFFFFFF, true);
	}
}
