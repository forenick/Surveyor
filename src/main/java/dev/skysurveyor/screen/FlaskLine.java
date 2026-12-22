package dev.skysurveyor.screen;

import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.network.chat.Component;

final class FlaskLine {
	static final int GUTTER = 6;
	static final String ID = "flask-line";
	private static final int COLOR = 0xFFFFAA00;
	private static final int LINE_X = 2;
	private static final int TICK = 3;

	private FlaskLine() {
	}

	static void gutter(FlowLayout row, int gutter) {
		if (gutter <= 0) return;
		Insets padding = row.padding().get();
		row.padding(padding.withLeft(padding.left() + gutter));
	}

	static void add(FlowLayout row, boolean top, boolean bottom, int shafts, Consumer<Boolean> pick) {
		int width = row.padding().get().left();
		FlowLayout piece = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(JournalTable.ROW_HEIGHT));
		piece.positioning(Positioning.absolute(-width, 0));
		// the line sits in the row's left padding, where owo clips children
		row.allowOverflow(true);
		piece.id(ID);
		piece.surface((graphics, c) -> {
			int x = c.x() + LINE_X;
			int y0 = c.y() + (top ? 1 : 0);
			int y1 = c.y() + c.height() - (bottom ? 1 : 0);
			graphics.fill(x, y0, x + 1, y1, COLOR);
			if (top) graphics.fill(x, y0, x + TICK, y0 + 1, COLOR);
			if (bottom) graphics.fill(x, y1 - 1, x + TICK, y1, COLOR);
		});
		piece.cursorStyle(CursorStyle.HAND);
		piece.tooltip(Component.literal("§6Flask: §7" + shafts + (shafts == 1 ? " shaft" : " shafts")));
		piece.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			pick.accept(event.hasControlDown() || event.hasShiftDown());
			return true;
		});
		row.child(piece);
	}
}
