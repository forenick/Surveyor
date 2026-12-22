package dev.skysurveyor.screen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.joml.Vector2i;

import dev.skysurveyor.debug.EventLog;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;

public final class ScreenParts {
	public static final Surface PANEL = Surface.flat(0xE8141414).and(Surface.outline(0x30FFFFFF));
	public static final Surface OPAQUE_PANEL = Surface.flat(0xFF141414).and(Surface.outline(0x30FFFFFF));
	static final Surface OVERLAY = Surface.flat(0xFF141414).and(Surface.outline(0x50FFFFFF));
	static final int PADDING = 8;
	public static final int TIP_MARGIN = 5;
	// owo's own tooltips can run off the screen, this one stays inside
	public static final ClientTooltipPositioner FIT = (screenW, screenH, x, y, w, h) -> new Vector2i(
			clamp(x + 12 + w <= screenW - TIP_MARGIN ? x + 12 : x - 12 - w, w, screenW), clamp(y - 12, h, screenH));
	public static final Surface GRIP = (graphics, c) -> {
		int x = c.x() + (c.width() - 3) / 2;
		int y = c.y() + (c.height() - 5) / 2;
		for (int dx = 0; dx <= 2; dx += 2) {
			for (int dy = 0; dy <= 4; dy += 2) graphics.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, 0xFFA0A0A0);
		}
	};

	private ScreenParts() {
	}

	public static int clamp(int pos, int size, int screen) {
		return Math.max(TIP_MARGIN, Math.min(pos, screen - TIP_MARGIN - size));
	}

	public static LabelComponent label(String text) {
		return new SafeLabel(Component.literal(text));
	}

	public static LabelComponent wrapped(String text) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fill(100));
		return label;
	}

	public static String clip(Font font, String text, int max) {
		return clip(font::width, text, max);
	}

	public static String clip(ToIntFunction<String> width, String text, int max) {
		if (width.applyAsInt(text) <= max) return text;
		int low = 0;
		int high = text.length();
		// binary search, because Caxton shapes the text on every width call
		while (low < high) {
			int mid = (low + high + 1) >>> 1;
			if (width.applyAsInt(text.substring(0, codeSafe(text, mid)) + "…") <= max) low = mid;
			else high = mid - 1;
		}
		return text.substring(0, codeSafe(text, low)).stripTrailing() + "…";
	}

	private static int codeSafe(String text, int cut) {
		return cut > 0 && text.charAt(cut - 1) == '§' ? cut - 1 : cut;
	}

	public static String strip(String text) {
		return text.replaceAll("§.", "");
	}

	public static <T> T pick(Map<UIComponent, T> tips, int mouseX, int mouseY, Predicate<UIComponent> shown) {
		T picked = null;
		long smallest = Long.MAX_VALUE;
		for (Map.Entry<UIComponent, T> tip : tips.entrySet()) {
			UIComponent c = tip.getKey();
			long area = (long) c.width() * c.height();
			if (area < smallest && shown.test(c) && c.isInBoundingBox(mouseX, mouseY)) {
				smallest = area;
				picked = tip.getValue();
			}
		}
		return picked;
	}

	// Caxton scrolls the first letter out of a box filled at zero width, so move the cursor home after the layout
	public static void rehome(TextBoxComponent field) {
		field.moveCursorToEnd(false);
		field.moveCursorToStart(false);
	}

	static void openFolder(EventLog log, String name, Supplier<Path> folder) {
		Util.nonCriticalIoPool().execute(() -> {
			try {
				Path path = folder.get();
				Files.createDirectories(path);
				McCompat.openPath(path);
			} catch (IOException e) {
				log.add(System.currentTimeMillis(), EventLog.Kind.ERROR, "Could not open the " + name + " folder: " + e.getMessage());
			}
		});
	}

	static List<ClientTooltipComponent> tips(List<Component> lines) {
		List<ClientTooltipComponent> tips = new ArrayList<>();
		for (Component line : lines) tips.add(ClientTooltipComponent.create(line.getVisualOrderText()));
		return tips;
	}

	static FlowLayout withTips(FlowLayout row, List<ClientTooltipComponent> tooltip) {
		row.tooltip(tooltip);
		row.children().forEach(child -> child.tooltip(tooltip));
		return row;
	}

	static void tip(UIComponent component, List<String> lines) {
		applyTooltip(component, lines.stream().map(line -> (Component) Component.literal(line)).toList());
	}

	static void clickable(UIComponent component, String what, Runnable click) {
		component.cursorStyle(CursorStyle.HAND);
		component.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			Guard.run(what, click);
			return true;
		});
	}

	static FlowLayout closeX(String text, Insets padding, String what, Runnable close) {
		FlowLayout x = new HoverFlow(Sizing.content(), Sizing.content(), HoverFlow.SMALL);
		x.padding(padding);
		x.child(label(text));
		clickable(x, what, close);
		return x;
	}

	static FlowLayout panelWith(UIComponent child, Sizing width, Sizing height) {
		FlowLayout panel = UIContainers.verticalFlow(width, height);
		panel.surface(PANEL);
		panel.padding(Insets.of(8));
		panel.child(child);
		return panel;
	}

	static BoxComponent divider() {
		return UIComponents.box(Sizing.fill(100), Sizing.fixed(1)).color(Color.ofArgb(0x1FFFFFFF)).fill(true);
	}

	static void applyTooltip(UIComponent component, List<Component> tooltip) {
		component.tooltip(tooltip);
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) applyTooltip(child, tooltip);
		}
	}

	static List<String> wrap(Font font, int width, String colour, String text) {
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String next = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && font.width(next) > width) {
				lines.add(colour + line);
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(next);
			}
		}
		if (!line.isEmpty()) lines.add(colour + line);
		return lines;
	}
}
