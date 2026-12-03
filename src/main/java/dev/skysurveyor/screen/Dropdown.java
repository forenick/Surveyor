package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

// guide, settings + pb dropdowns. closing stays w/ each screen
final class Dropdown {
	static final int ITEM = 12;

	private Dropdown() {
	}

	// kept past a rebuild, the button is a new one then
	record Anchor(int x, int y, int width, int height) {
		static Anchor of(UIComponent c) {
			return new Anchor(c.x(), c.y(), c.width(), c.height());
		}

		boolean contains(double px, double py) {
			return px >= x && px < x + width && py >= y && py < y + height;
		}
	}

	// widest label + item padding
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
			// left only, like chips and rows
			if (event.button() != 0) return false;
			action.run();
			return true;
		});
		return item;
	}

	static FlowLayout panel(UIComponent list) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		panel.surface(JournalScreen.OVERLAY);
		panel.padding(Insets.of(2));
		panel.child(list);
		return panel;
	}

	// under the button, above if no room, else on the bottom edge. right edges line up
	// pad = root's padding, absolute is inside it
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
