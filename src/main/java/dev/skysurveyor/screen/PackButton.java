package dev.skysurveyor.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

// vanilla sprites so resource packs apply, owo has its own copy
public class PackButton extends ButtonComponent {
	static final WidgetSprites SPRITES = new WidgetSprites(Identifier.withDefaultNamespace("widget/button"),
			Identifier.withDefaultNamespace("widget/button_disabled"), Identifier.withDefaultNamespace("widget/button_highlighted"));

	public static final int HEIGHT = 16;
	private static final int PAD = 20;

	public static final ButtonComponent.Renderer RENDERER = tinted(-1);
	public static final ButtonComponent.Renderer ALERT = tinted(0xFFFF7A6E);
	static final ButtonComponent.Renderer NEWS = tinted(0xFF7AE07A);

	// a clicked button keeps focus, so focus only lights it up for keyboard players
	private static ButtonComponent.Renderer tinted(int colour) {
		return (graphics, b, delta) -> graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
				SPRITES.get(b.active, b.isHovered() || b.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()), b.getX(), b.getY(),
				b.getWidth(), b.getHeight(), colour);
	}

	private static final ButtonComponent.Renderer LIT = (graphics, b, delta) -> {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITES.disabled(), b.getX(), b.getY(), b.getWidth(), b.getHeight());
		graphics.drawRectOutline(b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, 0x80000000 | ScreenLook.onRgb());
	};

	private BooleanSupplier litWhile = () -> false;

	public PackButton(Component text, Consumer<ButtonComponent> onPress) {
		super(text, onPress);
		renderer(RENDERER);
	}

	// some packs draw pressed and normal buttons the same, so a picked one has its own edge
	PackButton lit() {
		renderer(LIT);
		return this;
	}

	// a menu opens and closes without a rebuild, so ask at every draw
	PackButton litWhile(BooleanSupplier on) {
		litWhile = on;
		renderer((graphics, b, delta) -> (on.getAsBoolean() ? LIT : RENDERER).draw(graphics, b, delta));
		return this;
	}

	@Override
	public Component getMessage() {
		// the constructor of the game's widget asks for it too, before there is a supplier
		return litWhile != null && litWhile.getAsBoolean() ? Component.literal(ScreenLook.on() + ScreenParts.strip(super.getMessage().getString())) : super.getMessage();
	}

	public static ButtonComponent button(Component text, Consumer<ButtonComponent> onPress) {
		return new PackButton(text, onPress);
	}

	public static ButtonComponent sized(String text, Consumer<ButtonComponent> onPress) {
		return sized(text, PAD, onPress);
	}

	public static ButtonComponent sized(String text, int pad, Consumer<ButtonComponent> onPress) {
		return sized(text, pad, HEIGHT, onPress);
	}

	public static ButtonComponent sized(String text, int pad, int height, Consumer<ButtonComponent> onPress) {
		return sized(button(Component.literal(text), onPress), text, pad, height);
	}

	public static ButtonComponent choice(String text, boolean on, int pad, int height, Consumer<ButtonComponent> onPress) {
		return sized((on ? ScreenLook.on() : "§f") + text, pad, height, onPress);
	}

	// it keeps focus after a click, and Enter would press it again
	public static ButtonComponent clickOnly(String text, int pad, Consumer<ButtonComponent> onPress) {
		return sized(new PackButton(Component.literal(text), onPress) {
			@Override
			public boolean keyPressed(KeyEvent event) {
				return false;
			}
		}, text, pad, HEIGHT);
	}

	private static ButtonComponent sized(ButtonComponent button, String text, int pad, int height) {
		button.horizontalSizing(Sizing.fixed(Minecraft.getInstance().font.width(text) + pad));
		button.verticalSizing(Sizing.fixed(height));
		return button;
	}
}
