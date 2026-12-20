package dev.skysurveyor.screen;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.renderer.RenderPipelines;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class ChipButton extends FlowLayout {
	private static final int HEIGHT = 14;
	private static final int PAD = 6;

	private ChipButton() {
		super(Sizing.content(), Sizing.fixed(HEIGHT), Algorithm.HORIZONTAL);
		cursorStyle(CursorStyle.HAND);
	}

	static FlowLayout of(String text, boolean on, List<String> tip, Runnable click) {
		FlowLayout chip = new ChipButton();
		chip.verticalAlignment(VerticalAlignment.CENTER);
		chip.horizontalAlignment(HorizontalAlignment.CENTER);
		chip.padding(Insets.horizontal(PAD));
		chip.child(label((on ? "§e" : "§f") + text));
		tip(chip, tip);
		chip.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			click.run();
			return true;
		});
		return chip;
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PackButton.SPRITES.get(true, isInBoundingBox(mouseX, mouseY)), x, y, width, height);
		super.draw(graphics, mouseX, mouseY, partialTicks, delta);
	}
}
