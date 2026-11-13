package dev.skysurveyor.screen;

import java.util.function.Consumer;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.UIComponents;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

// vanillas button sprites so resource packs apply. owo's VANILLA is its own copy
public final class PackButton {
	private static final WidgetSprites SPRITES = new WidgetSprites(Identifier.withDefaultNamespace("widget/button"),
			Identifier.withDefaultNamespace("widget/button_disabled"), Identifier.withDefaultNamespace("widget/button_highlighted"));

	// hover only, focus would stay lit after a click
	public static final ButtonComponent.Renderer RENDERER = (graphics, b, delta) -> graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
			SPRITES.get(b.active, b.isHovered()), b.getX(), b.getY(), b.getWidth(), b.getHeight());

	private PackButton() {
	}

	public static ButtonComponent button(Component text, Consumer<ButtonComponent> onPress) {
		return UIComponents.button(text, onPress).renderer(RENDERER);
	}
}
