package dev.skysurveyor.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;

// the coloured edge around a slot of Hypixel's menu, green is always the next click
final class SlotEdge {
	static final int GREEN = 0x55FF55;
	static final int YELLOW = 0xFFFF55;
	static final int RED = 0xFF5555;

	private SlotEdge() {
	}

	static void draw(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, Slot slot, int rgb) {
		AbstractContainerScreenAccessor at = (AbstractContainerScreenAccessor) screen;
		int x = at.skysurveyor$getLeftPos() + slot.x;
		int y = at.skysurveyor$getTopPos() + slot.y;
		graphics.fill(x, y, x + 16, y + 16, 0x33000000 | rgb);
		graphics.outline(x - 1, y - 1, 18, 18, 0xFF000000 | rgb);
	}
}
