package dev.skysurveyor.screen;

import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import dev.skysurveyor.hud.HudColor;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.label;

// the pieces every page of SurveyorScreen and Edit HUD is made of
public final class Parts {
	static final Surface DIM = Surface.flat(0x84101010);
	public static final int BUTTON_GAP = 3;
	static final int LAPIS = 0x7777FF; // the game's own blue and purple are hard to read on a dark panel
	private static final int PURPLE = 0xD25AD2;
	static final int SECTION_UNDER = 4;
	static final int SQUARE = PackButton.HEIGHT;
	private static final int BUTTON_PAD = 14;
	static final int LINE = 0x24FFFFFF;
	private static final int ROW_FILL = 0x17FFFFFF;
	private static final int ROW_LINE = 0x48000000;
	private static final int TEXT = 9;
	private static final int PICKED_EDGE = 0x70FFFFFF;
	public static final Surface PANEL = (graphics, c) -> panel(graphics, c, ScreenLook.panel());
	// over the HUD boxes, their text would shine through a lighter one
	public static final Surface PANEL_ON_HUD = (graphics, c) -> panel(graphics, c, onHud());
	public static final Surface ROW = Surface.flat(ROW_FILL).and((graphics, c) -> bottomLine(graphics, c, ROW_LINE));
	static final Surface HEADING = (graphics, c) -> bottomLine(graphics, c, LINE);

	private Parts() {
	}

	public static Surface picked(boolean top, boolean bottom) {
		return Surface.flat(0x30FFFFFF).and((graphics, c) -> {
			int right = c.x() + c.width();
			int under = c.y() + c.height();
			graphics.fill(c.x(), c.y(), c.x() + 1, under, PICKED_EDGE);
			graphics.fill(right - 1, c.y(), right, under, PICKED_EDGE);
			if (top) graphics.fill(c.x() + 1, c.y(), right - 1, c.y() + 1, PICKED_EDGE);
			if (bottom) graphics.fill(c.x() + 1, under - 1, right - 1, under, PICKED_EDGE);
			else bottomLine(graphics, c, 0x48000000);
		});
	}

	private static void panel(OwoUIGraphics graphics, ParentUIComponent c, int colour) {
		panel(graphics, c.x(), c.y(), c.width(), c.height(), colour);
	}

	private static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int colour) {
		graphics.outline(x - 1, y - 1, width + 2, height + 2, 0x90000000);
		graphics.fill(x, y, x + width, y + height, colour);
		graphics.outline(x, y, width, height, 0x38FFFFFF);
	}

	static void panelOnHud(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		panel(graphics, x, y, width, height, onHud());
	}

	private static int onHud() {
		return Math.max(ScreenLook.panel() >>> 24, 0xF0) << 24 | ScreenLook.panel() & 0xFFFFFF;
	}

	static void row(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, ROW_FILL);
		graphics.fill(x, y + height - 1, x + width, y + height, ROW_LINE);
	}

	private static void bottomLine(OwoUIGraphics graphics, ParentUIComponent c, int colour) {
		graphics.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(), colour);
	}

	public static PackButton button(String text, boolean on, Runnable click) {
		PackButton button = new PackButton(Component.literal((on ? ScreenLook.on() : "") + text), b -> Guard.run("page button", click));
		if (on) button.lit();
		int width = Minecraft.getInstance().font.width(text);
		button.sizing(Sizing.fixed(text.length() == 1 ? SQUARE : width + BUTTON_PAD), Sizing.fixed(PackButton.HEIGHT));
		return button;
	}

	public static PackButton button(String text, Runnable click) {
		return button(text, false, click);
	}

	public static UIComponent space() {
		return UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
	}

	// in the middle of a list with nothing in it
	static FlowLayout message(String... lines) {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		box.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
		box.gap(5);
		for (String line : lines) box.child(label(line));
		return box;
	}

	static FlowLayout pair(String left, String right) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TEXT));
		row.child(label(left));
		row.child(space());
		if (!right.isEmpty()) row.child(label(right));
		return row;
	}

	public static FlowLayout section(String title) {
		return section(title, "");
	}

	static LabelComponent lapis(String text) {
		return new SafeLabel(Component.literal(text).withColor(LAPIS));
	}

	static FlowLayout section(String title, String right) {
		return section(title, right.isEmpty() ? null : label(right));
	}

	static FlowLayout section(String title, UIComponent right) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TEXT));
		row.gap(5);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.margins(Insets.of(11, SECTION_UNDER, 0, 0));
		row.child(label("§7" + title));
		row.child(UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(LINE)).fill(true));
		if (right != null) row.child(right);
		return row;
	}

	static FlowLayout part(UIComponent... rows) {
		FlowLayout part = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		part.children(List.of(rows));
		return part;
	}

	static FlowLayout value(Metrics look, String name, String value) {
		return value(look, label("§7" + name), value);
	}

	static FlowLayout value(Metrics look, UIComponent name, String value) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.line()));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(name);
		row.child(space());
		row.child(label(readable(value)));
		return row;
	}

	// §8 is hard to read on a see-through panel
	static String readable(String text) {
		return text.startsWith("§8") ? "§7" + text.substring(2) : text;
	}

	// as many on a row as fit, every row as wide as the panel
	public static FlowLayout buttons(List<ButtonComponent> buttons, int width) {
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		rows.gap(BUTTON_GAP);
		for (int from = 0, to; from < buttons.size(); from = to) {
			int widest = 0;
			for (to = from; to < buttons.size(); to++) {
				int wide = Math.max(widest, buttons.get(to).horizontalSizing().get().value);
				if (to > from && (to - from + 1) * (wide + BUTTON_GAP) - BUTTON_GAP > width) break;
				widest = wide;
			}
			rows.child(buttonRow(buttons.subList(from, to), width));
		}
		return rows;
	}

	private static FlowLayout buttonRow(List<ButtonComponent> buttons, int width) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(BUTTON_GAP);
		int left = width - BUTTON_GAP * (buttons.size() - 1);
		for (int i = 0; i < buttons.size(); i++) {
			int each = left / (buttons.size() - i);
			buttons.get(i).horizontalSizing(Sizing.fixed(each));
			left -= each;
			row.child(buttons.get(i));
		}
		return row;
	}

	static int readable(char code) {
		return 0xFF000000 | switch (code) {
			case '9' -> LAPIS;
			case '5' -> PURPLE;
			default -> HudColor.argb(String.valueOf(code));
		};
	}

	static Component readable(Component text) {
		String plain = text.getString();
		// a text of several parts can have fonts of its own
		if (!plain.contains("§9") && !plain.contains("§5") || !text.getSiblings().isEmpty()) return text;
		MutableComponent out = Component.empty().withStyle(text.getStyle());
		for (String part : plain.split("(?=§[95])")) {
			boolean blue = part.startsWith("§9");
			out.append(blue || part.startsWith("§5") ? Component.literal(part.substring(2)).withColor(blue ? LAPIS : PURPLE) : Component.literal(part));
		}
		return out;
	}
}
