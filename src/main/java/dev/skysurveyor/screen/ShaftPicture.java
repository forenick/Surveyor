package dev.skysurveyor.screen;

import java.util.Locale;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

// a gem's shaft in the edge of the game's button, so a resource pack changes it too
final class ShaftPicture extends BaseUIComponent {
	static final int HEIGHT = 128;
	private static final int LEAST = 60;
	private static final int EDGE = 3;
	private static final int LINES = 2;
	private static final int WIDE = 206;
	private static final int HIGH = 128;

	private final Identifier texture;
	private final int gem;

	private ShaftPicture(String gem, int colour, int width, int height) {
		texture = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/shaft/" + gem.toLowerCase(Locale.ROOT) + ".png");
		this.gem = colour;
		sizing(Sizing.fixed(width), Sizing.fixed(height));
	}

	// null when there is too little room to see anything in it
	static ShaftPicture of(String gem, int colour, int width, int room) {
		return room < LEAST ? null : new ShaftPicture(gem, colour, Math.min(width, WIDE), Math.min(room, HEIGHT));
	}

	// one pixel of the picture is one of the screen's, the rest is cut off on all sides
	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PackButton.SPRITES.enabled(), x, y, width, height);
		graphics.fill(x + EDGE, y + EDGE, x + width - EDGE, y + height - EDGE, 0xFF000000);
		graphics.fill(x + EDGE + 1, y + EDGE + 1, x + width - EDGE - 1, y + height - EDGE - 1, gem);
		int cut = EDGE + LINES;
		int wide = width - 2 * cut;
		int high = height - 2 * cut;
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + cut, y + cut, (WIDE - wide) / 2, (HIGH - high) / 2, wide, high, WIDE, HIGH);
	}
}
