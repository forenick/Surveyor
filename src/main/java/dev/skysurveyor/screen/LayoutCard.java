package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.input.MouseButtonEvent;

import static dev.skysurveyor.screen.ScreenParts.label;

// Layout: which columns a list has and in what order. a shown one can be dragged
final class LayoutCard {
	private static final int ROW = 14;
	private static final int GRIP = 9;
	private static final Surface LIFTED = Surface.flat(0x30FFFFFF);

	record Columns(List<String> all, Supplier<List<String>> shown, Function<String, String> name, Consumer<List<String>> save, Runnable reset) {
	}

	private final PageHost host;
	private final Columns columns;
	private final Supplier<FlowLayout> more;
	private final List<FlowLayout> rows = new ArrayList<>();
	private boolean open;
	private String dragged;

	LayoutCard(PageHost host, Columns columns, Supplier<FlowLayout> more) {
		this.host = host;
		this.columns = columns;
		this.more = more;
	}

	boolean open() {
		return open;
	}

	boolean dragging() {
		return dragged != null;
	}

	boolean close() {
		if (!open) return false;
		open = false;
		dragged = null;
		return true;
	}

	ButtonComponent button() {
		return Parts.button("Layout", open, this::toggle);
	}

	void toggle() {
		if (!close()) open = true;
		host.rebuild(true);
	}

	Page.Panel panel() {
		return !open ? null : Page.Panel.of("§fLayout", "", width -> List.of(rows(), more.get()), List.of(Parts.button("Reset", () -> {
			columns.reset().run();
			host.rebuild(true);
		}), Parts.button("Done", this::toggle)));
	}

	private FlowLayout rows() {
		FlowLayout into = Parts.part(Parts.section("Columns"));
		rows.clear();
		List<String> shown = columns.shown().get();
		for (String id : shown) {
			FlowLayout row = row(id, true);
			rows.add(row);
			into.child(row);
		}
		for (String id : columns.all()) if (!shown.contains(id)) into.child(row(id, false));
		return into;
	}

	private FlowLayout row(String id, boolean on) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
		row.verticalAlignment(VerticalAlignment.CENTER);
		if (id.equals(dragged)) row.surface(LIFTED);
		FlowLayout grip = UIContainers.horizontalFlow(Sizing.fixed(GRIP), Sizing.fill(100));
		if (on) grip.surface(ScreenParts.GRIP);
		row.child(grip);
		UIComponent name = label((on ? "§f" : "§7") + columns.name().apply(id));
		name.margins(Insets.left(3));
		row.child(name);
		row.child(Parts.space());
		row.child(new Switch(on, false, now -> {
			List<String> shown = columns.shown().get();
			columns.save().accept(now ? LayoutEdit.show(shown, id, shown.size()) : LayoutEdit.hide(shown, id));
			host.rebuild(true);
		}));
		if (!on) return row;
		row.cursorStyle(CursorStyle.MOVE);
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			dragged = id;
			row.surface(LIFTED);
			return true;
		});
		return row;
	}

	static FlowLayout line(String name, UIComponent control, int height) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(height));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(label("§f" + name));
		row.child(Parts.space());
		row.child(control);
		return row;
	}

	boolean drag(MouseButtonEvent drag) {
		if (dragged == null) return false;
		List<String> shown = columns.shown().get();
		int from = shown.indexOf(dragged);
		int to = LayoutEdit.gap(drag.y(), rows.stream().map(row -> new int[] {row.y(), row.height()}).toList());
		if (from < 0 || to == from || to == from + 1) return true;
		columns.save().accept(LayoutEdit.show(shown, dragged, to));
		host.rebuild(true);
		return true;
	}

	boolean release() {
		if (dragged == null) return false;
		dragged = null;
		host.rebuild(true);
		return true;
	}
}
