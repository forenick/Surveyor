package dev.skysurveyor.hud;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import dev.skysurveyor.hud.HudLayout.Align;
import dev.skysurveyor.screen.HoverFlow;
import dev.skysurveyor.screen.PackButton;
import dev.skysurveyor.screen.Parts;

import static dev.skysurveyor.screen.ScreenParts.label;

final class EditorParts {
	static final int CHOICE = 14;
	static final int ROW = 16;
	static final int ROW_PAD = 4;
	static final int MENU_SWATCH = 10;
	static final int TIP_WIDTH = 240;
	static final int HOVER = 0x20FFFFFF;
	static final int OUTLINE_SELECTED = 0xFFFFFF55;
	static final int RANGE_TEXT = 0xAAAAAA;
	static final String[] COLOR_NAMES = {"Black", "Dark Blue", "Dark Green", "Dark Aqua", "Dark Red",
			"Dark Purple", "Gold", "Gray", "Dark Gray", "Blue", "Green", "Aqua", "Red", "Light Purple", "Yellow", "White"};
	static final String[] RESET_ICON = {
			"..XXXX.X",
			".X....XX",
			"X....XXX",
			"X.......",
			"X.......",
			"X......X",
			".X....X.",
			"..XXXX.."};

	private EditorParts() {
	}

	static FlowLayout row(Runnable click) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.surface(Parts.ROW);
		row.padding(Insets.horizontal(ROW_PAD));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.mouseDown().subscribe((mouse, doubled) -> {
			if (mouse.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			click.run();
			return true;
		});
		return row;
	}

	static ButtonComponent colourButton(Font font, int argb, String name, Consumer<ButtonComponent> action) {
		String text = name + " §7▾";
		ButtonComponent button = drawnButton(name, action);
		button.horizontalSizing(Sizing.fixed(4 + 8 + 4 + font.width(text) + 4));
		button.renderer((graphics, b, delta) -> {
			PackButton.RENDERER.draw(graphics, b, delta);
			int x = b.getX() + 5;
			int y = b.getY() + (b.getHeight() - 8) / 2;
			graphics.fill(x - 1, y - 1, x + 9, y + 9, 0xFF000000);
			graphics.fill(x, y, x + 8, y + 8, argb);
			graphics.text(font, text, x + 11, y, 0xFFFFFFFF, true);
		});
		return button;
	}

	// asks once more in its own place before it does something big
	static final class SureButton extends PackButton {
		private final String text;
		private final Runnable click;
		private boolean asked;

		SureButton(String text, Runnable click) {
			super(Component.literal(text), b -> ((SureButton) b).pressed());
			this.text = text;
			this.click = click;
			sizing(Sizing.fixed(Minecraft.getInstance().font.width(text) + 14), Sizing.fixed(HEIGHT));
		}

		private void pressed() {
			if (asked) {
				click.run();
				return;
			}
			asked = true;
			setMessage(Component.literal("Really?"));
			renderer(ALERT);
		}

		void calmDown() {
			if (!asked) return;
			asked = false;
			setMessage(Component.literal(text));
			renderer(RENDERER);
		}
	}

	static List<FormattedCharSequence> tipLines(Font font, String text) {
		return font.split(Component.literal(text), TIP_WIDTH);
	}

	private static void drawIcon(GuiGraphicsExtractor graphics, String[] icon, int x0, int y0) {
		for (int row = 0; row < icon.length; row++) {
			for (int col = 0; col < 8; col++) {
				if (icon[row].charAt(col) == 'X') graphics.fill(x0 + col, y0 + row, x0 + col + 1, y0 + row + 1, 0xFFFFFFFF);
			}
		}
	}

	private static ButtonComponent drawnButton(String name, Consumer<ButtonComponent> action) {
		ButtonComponent button = new DrawnButton(name, action);
		button.horizontalSizing(Sizing.content(4));
		button.verticalSizing(Sizing.fixed(PackButton.HEIGHT));
		return button;
	}

	static ButtonComponent iconButton(String[] icon, String name, Consumer<ButtonComponent> action) {
		ButtonComponent button = drawnButton(name, action);
		button.horizontalSizing(Sizing.fixed(PackButton.HEIGHT));
		button.renderer((graphics, b, delta) -> {
			PackButton.RENDERER.draw(graphics, b, delta);
			drawIcon(graphics, icon, b.getX() + (b.getWidth() - 8) / 2, b.getY() + (b.getHeight() - icon.length) / 2);
		});
		return button;
	}

	private static final class DrawnButton extends PackButton {
		private final String name;

		DrawnButton(String name, Consumer<ButtonComponent> action) {
			// owo draws the message over our own drawing, so it stays empty and only the narrator gets the name
			super(Component.empty(), action);
			this.name = name;
		}

		@Override
		protected MutableComponent createNarrationMessage() {
			return wrapDefaultNarrationMessage(Component.literal(name));
		}
	}

	static Identifier icon(String name) {
		return Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/" + name + ".png");
	}

	static FlowLayout menuEntry(String text, Runnable action) {
		HoverRow row = new HoverRow();
		row.horizontalSizing(Sizing.content());
		row.padding(Insets.of(1, 1, 3, 6));
		row.child(label(text));
		row.mouseDown().subscribe((click, doubled) -> {
			action.run();
			return true;
		});
		return row;
	}

	static String name(Enum<?> option) {
		String lower = option.name().toLowerCase(Locale.ROOT);
		return option == Align.CENTER ? "Centre" : Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
	}

	static final class HoverRow extends HoverFlow {
		HoverRow() {
			super(Sizing.fill(100), Sizing.content(), HOVER);
			gap(2);
			verticalAlignment(VerticalAlignment.CENTER);
			padding(Insets.vertical(1));
		}
	}

	static final class Chip extends FlowLayout {
		private final LabelComponent label;

		Chip(String text, int color, Runnable action) {
			super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
			cursorStyle(CursorStyle.HAND);
			label = label(text);
			color(color);
			child(label);
			mouseDown().subscribe((click, doubled) -> {
				if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
				action.run();
				return true;
			});
		}

		void color(int color) {
			label.color(Color.ofRgb(color));
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			super.draw(graphics, mouseX, mouseY, partialTicks, delta);
			if (isInBoundingBox(mouseX, mouseY)) graphics.fill(x, y, x + width, y + height, HOVER);
		}
	}
}
