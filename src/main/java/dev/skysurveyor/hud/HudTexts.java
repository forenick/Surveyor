package dev.skysurveyor.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

interface HudTexts {
	HudTexts PLAIN = (graphics, font, text, x, y) -> graphics.text(font, text, x, y, 0xFFFFFFFF, true);

	void draw(GuiGraphicsExtractor graphics, Font font, String text, int x, int y);
}
