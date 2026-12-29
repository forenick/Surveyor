package dev.skysurveyor.screen;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

// the font only stays sharp at whole sizes: twice as big or, without the room, as big as the rest
final class BigText extends BaseUIComponent {
	static final int HEIGHT = 16;
	private final Font font = Minecraft.getInstance().font;
	private final Component text;
	private final int scale;

	BigText(String text, int room) {
		this.text = Component.literal(text);
		scale = 2 * font.width(this.text) <= room ? 2 : 1;
	}

	@Override
	protected int determineHorizontalContentSize(Sizing sizing) {
		return scale * font.width(text);
	}

	@Override
	protected int determineVerticalContentSize(Sizing sizing) {
		return HEIGHT;
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y + (HEIGHT - 8 * scale) / 2f);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, 0, 0, 0xFFFFFFFF, true);
		graphics.pose().popMatrix();
	}
}
