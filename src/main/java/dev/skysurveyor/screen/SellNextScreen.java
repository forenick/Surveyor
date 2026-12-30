package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// the Sell plan without a menu of Hypixel's next to it
public final class SellNextScreen extends OwoScreen {
	// a click meant for the menu that just closed may not press Open
	private static final long NO_CLICK_MS = 250;

	private final long openedAt = System.currentTimeMillis();

	public SellNextScreen() {
		super(Component.literal("Sell plan"));
	}

	@Override
	protected void build(FlowLayout root) {
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		extractTransparentBackground(graphics);
	}

	@Override
	protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.onDraw(graphics, mouseX, mouseY, delta);
		if (!SellPanel.drawAlone(this, graphics, mouseX, mouseY)) onClose();
	}

	@Override
	protected boolean onClick(MouseButtonEvent click, boolean doubled) {
		if (System.currentTimeMillis() - openedAt >= NO_CLICK_MS) SellPanel.click(this, click.x(), click.y(), click.button());
		return true;
	}
}
