package dev.skysurveyor.screen;

import java.util.Objects;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

import static dev.skysurveyor.screen.ScreenParts.OVERLAY;

final class Dropdown {
	static final int ITEM = 12;
	static final String ARROW = " §7▾";
	static final String DEFAULT_TAG = " §8(default)";

	private Dropdown() {
	}

	static final class Open {
		private Object key;
		private Anchor anchor;
		private Supplier<UIComponent> list;
		private FlowLayout root;
		private int width;
		private int height;
		private UIComponent catcher;
		private UIComponent shown;
		private Runnable onClose;

		boolean isOpen() {
			return key != null;
		}

		Object key() {
			return key;
		}

		boolean isOpen(Object which) {
			return key != null && key.equals(which);
		}

		void toggle(Object which, UIComponent button, Supplier<UIComponent> list) {
			toggle(which, button, list, null);
		}

		void toggle(Object which, UIComponent button, Supplier<UIComponent> list, Runnable onClose) {
			boolean same = isOpen(which);
			close();
			if (same) return;
			key = Objects.requireNonNull(which);
			anchor = Anchor.of(button);
			this.list = list;
			this.onClose = onClose;
			show();
		}

		void attach(FlowLayout root, int width, int height) {
			this.root = root;
			this.width = width;
			this.height = height;
			catcher = null;
			shown = null;
			show();
		}

		private void show() {
			if (key == null || root == null) return;
			Insets pad = root.padding().get();
			FlowLayout cover = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(height));
			cover.positioning(Positioning.absolute(-pad.left(), -pad.top()));
			cover.mouseDown().subscribe((event, doubleClick) -> close());
			catcher = cover;
			shown = list.get();
			root.child(catcher);
			root.child(shown);
		}

		void refresh() {
			if (key == null || root == null || shown == null) return;
			root.removeChild(shown);
			shown = list.get();
			root.child(shown);
		}

		boolean close() {
			if (key == null) return false;
			if (root != null) {
				if (catcher != null) root.removeChild(catcher);
				if (shown != null) root.removeChild(shown);
			}
			key = null;
			anchor = null;
			list = null;
			catcher = null;
			shown = null;
			Runnable after = onClose;
			onClose = null;
			if (after != null) after.run();
			return true;
		}

		boolean over(double x, double y) {
			return shown != null && shown.isInBoundingBox(x, y);
		}

		boolean click(double x, double y) {
			// a long list can cover its own button, a click there still closes it
			if (key == null || over(x, y) && !anchor.contains(x, y)) return false;
			close();
			return true;
		}

		void scroll(double x, double y) {
			if (key != null && !over(x, y)) close();
		}
	}

	record Anchor(int x, int y, int width, int height) {
		static Anchor of(UIComponent c) {
			return new Anchor(c.x(), c.y(), c.width(), c.height());
		}

		boolean contains(double px, double py) {
			return px >= x && px < x + width && py >= y && py < y + height;
		}
	}

	static int buttonWidth(Font font, Iterable<String> labels, int pad) {
		int widest = 0;
		for (String label : labels) widest = Math.max(widest, font.width(label + ARROW));
		return widest + pad;
	}

	static String itemText(String label, boolean picked, boolean isDefault, String colour) {
		return (picked ? ScreenLook.on() : colour) + label + (isDefault ? DEFAULT_TAG : "");
	}

	static String itemText(String label, boolean picked, boolean isDefault) {
		return itemText(label, picked, isDefault, "§f");
	}

	static int width(int min, Font font, Iterable<String> labels) {
		int width = min;
		for (String label : labels) width = Math.max(width, font.width(label) + 12);
		return width;
	}

	static FlowLayout item(Sizing width, int height, String text, Runnable action) {
		FlowLayout item = new HoverFlow(width, Sizing.fixed(height), HoverFlow.SMALL);
		item.padding(Insets.horizontal(5));
		item.verticalAlignment(VerticalAlignment.CENTER);
		item.child(ScreenParts.label(text));
		item.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			action.run();
			return true;
		});
		return item;
	}

	static FlowLayout panel(UIComponent list) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		panel.surface(OVERLAY);
		panel.padding(Insets.of(2));
		panel.child(list);
		return panel;
	}

	static FlowLayout under(UIComponent list, int items, int listWidth, Anchor anchor, int screenHeight, int pad) {
		int listHeight = items * ITEM + 4;
		int top = anchor.y() + anchor.height();
		if (top + listHeight > screenHeight - pad) {
			top = anchor.y() - listHeight >= pad ? anchor.y() - listHeight : Math.max(pad, screenHeight - pad - listHeight);
		}
		int left = Math.max(pad, anchor.x() + anchor.width() - listWidth - 4);
		FlowLayout panel = panel(list);
		panel.positioning(Positioning.absolute(left - pad, top - pad));
		return panel;
	}
}
