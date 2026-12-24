package dev.skysurveyor.screen;

import java.util.function.Consumer;

import io.wispforest.owo.mixin.ui.access.AbstractWidgetAccessor;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class IconButton extends PackButton {
	private static final int ICON = 8;
	private final Identifier icon;

	IconButton(Identifier icon, Consumer<ButtonComponent> onPress) {
		super(Component.empty(), onPress);
		this.icon = icon;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		renderer.draw((OwoUIGraphics) graphics, this, delta);
		graphics.blit(RenderPipelines.GUI_TEXTURED, icon, getX() + (width - ICON) / 2, getY() + (height - ICON) / 2, 0, 0, ICON, ICON, ICON, ICON);
		// javac won't cast a final class to the interface owo's mixin adds, so go through Object
		var tooltip = ((AbstractWidgetAccessor) (Object) this).owo$getTooltip();
		if (isHovered && tooltip.get() != null) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, tooltip.get().toCharSequence(Minecraft.getInstance()), DefaultTooltipPositioner.INSTANCE,
					mouseX, mouseY, false);
		}
	}
}
