package dev.skysurveyor.screen;

import java.util.function.Consumer;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.resources.Identifier;

// the i next to a heading, click shows the details under it (Nick 12-08: no hint lines)
final class Info {
	private static final Identifier ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/info_icon.png");
	private static final Identifier ICON_ON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/info_on_icon.png");
	static final int SIZE = 8;

	private Info() {
	}

	// head + i on one line, text shows under it while open
	static FlowLayout block(UIComponent head, String text, int width) {
		return block(head, text, width, false, open -> {
		});
	}

	// open + toggled: kept by the screen over a rebuild
	static FlowLayout block(UIComponent head, String text, int width, boolean open, Consumer<Boolean> toggled) {
		FlowLayout block = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		FlowLayout line = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		line.gap(4);
		line.verticalAlignment(VerticalAlignment.CENTER);
		line.child(head);
		block.child(line);
		if (text == null || text.isEmpty()) return block;
		LabelComponent body = ScreenParts.label("§7" + text);
		body.horizontalSizing(Sizing.fixed(width));
		body.margins(Insets.top(1));
		if (open) block.child(body);
		Icon[] icon = new Icon[1];
		icon[0] = icon(open, () -> {
			if (icon[0].open) block.removeChild(body);
			else block.child(body);
			icon[0].open(!icon[0].open);
			toggled.accept(icon[0].open);
		});
		line.child(icon[0].holder);
		return block;
	}

	// open = yellow, so is hover. caller does what a click shows
	static Icon icon(boolean open, Runnable click) {
		Icon icon = new Icon(open);
		icon.holder.mouseEnter().subscribe(() -> {
			icon.hover = true;
			icon.paint();
		});
		icon.holder.mouseLeave().subscribe(() -> {
			icon.hover = false;
			icon.paint();
		});
		icon.holder.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != 0) return false;
			click.run();
			return true;
		});
		return icon;
	}

	static final class Icon {
		final FlowLayout holder = UIContainers.horizontalFlow(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
		private boolean open;
		private boolean hover;

		private Icon(boolean open) {
			this.open = open;
			holder.cursorStyle(CursorStyle.HAND);
			paint();
		}

		void open(boolean value) {
			open = value;
			paint();
		}

		private void paint() {
			swap(holder, open || hover);
		}
	}

	private static void swap(FlowLayout holder, boolean on) {
		holder.clearChildren();
		holder.child(UIComponents.texture(on ? ICON_ON : ICON, 0, 0, SIZE, SIZE, SIZE, SIZE).blend(true));
	}
}
