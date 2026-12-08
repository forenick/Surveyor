package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.JournalLayout;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

// the journals edit mode: the right panel lists what a table shows (journal-edit-design.md)
final class LayoutPanel {
	// one saved list each
	enum Which {
		SHAFTS("Columns", JournalLayout.SHAFTS), SESSIONS("Columns", JournalLayout.SESSIONS);

		final String title;
		final List<String> defaults;

		Which(String title, List<String> defaults) {
			this.title = title;
			this.defaults = defaults;
		}

		List<String> saved(JournalLayout layout) {
			return switch (this) {
				case SHAFTS -> layout.shaftList();
				case SESSIONS -> layout.sessionList();
			};
		}

		// null = default
		JournalLayout with(JournalLayout layout, List<String> list) {
			return switch (this) {
				case SHAFTS -> layout.withShafts(list);
				case SESSIONS -> layout.withSessions(list);
			};
		}
	}

	// labels in catalogue order. notes: id -> a few words after the name. fit null = no room bar
	record Part(Which which, Map<String, String> labels, Map<String, String> samples, Map<String, String> notes, TableColumns.Fit fit) {
		List<String> catalogue() {
			return List.copyOf(labels.keySet());
		}

		List<String> shown() {
			return LayoutEdit.shown(which.saved(layout()), catalogue(), which.defaults);
		}
	}

	private record Row(Which which, String id, boolean shown, FlowLayout view) {
	}

	// display choices
	private static final int ROW_HEIGHT = JournalTable.ROW_HEIGHT;
	private static final int PADDING = 6;
	private static final int LETTER = 6;
	private static final int DRAG_START = 3;
	private static final int MARK = 0xFFFFFF55;
	private static final int GREEN = 0xCC55FF55;
	private static final int RED = 0xCCFF5555;

	private final JournalScreen screen;
	private boolean editing;
	private final List<Row> rows = new ArrayList<>();
	private final Map<Which, UIComponent> notShown = new EnumMap<>(Which.class);
	private final Map<Which, Part> parts = new EnumMap<>(Which.class);
	private KeptScroll scroll;
	// mouse down on a row, not let go yet
	private Row pressed;
	private double pressX;
	private double pressY;
	private boolean moved;
	// place among the shown rows, -1 = not shown
	private int gap;

	LayoutPanel(JournalScreen screen) {
		this.screen = screen;
	}

	private static JournalLayout layout() {
		return Surveyor.SETTINGS.get().journalLayout();
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	boolean editing() {
		return editing;
	}

	void open() {
		editing = true;
	}

	// false = wasnt open
	boolean close() {
		if (!editing) return false;
		editing = false;
		pressed = null;
		return true;
	}

	// no rebuild under a held row
	boolean busy() {
		return pressed != null;
	}

	void beforeBuild() {
		rows.clear();
		notShown.clear();
		parts.clear();
		scroll = null;
	}

	FlowLayout build(int width, String about, List<Part> list) {
		int inner = width - 2 * PADDING;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fill(100));
		panel.surface(ScreenParts.PANEL);
		panel.padding(Insets.of(PADDING));
		FlowLayout top = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		top.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent title = label("§eEdit layout");
		title.horizontalSizing(Sizing.expand());
		top.child(title);
		FlowLayout x = new HoverFlow(Sizing.content(), Sizing.content(), HoverFlow.SMALL);
		x.padding(Insets.of(1, 1, 2, 2));
		x.child(label("§f×"));
		x.mouseDown().subscribe((event, doubleClick) -> {
			done();
			return true;
		});
		top.child(x);
		panel.child(top);
		LabelComponent aboutLabel = wrapped("§7" + about);
		aboutLabel.margins(Insets.of(2, 4, 0, 0));
		panel.child(aboutLabel);

		FlowLayout content = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		for (Part part : list) {
			parts.put(part.which(), part);
			part(content, part, inner - KeptScroll.GUTTER);
		}
		scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), content);
		scroll.tag("layout");
		content.padding(Insets.right(KeptScroll.GUTTER));
		panel.child(scroll);

		FlowLayout buttons = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		buttons.gap(4);
		buttons.margins(Insets.top(4));
		int half = (inner - 4) / 2;
		buttons.child(button("Reset", half, list.stream().anyMatch(p -> !p.which().saved(layout()).equals(p.which().defaults)), () -> reset(list)));
		buttons.child(button("Done", inner - 4 - half, true, this::done));
		panel.child(buttons);
		return panel;
	}

	private static ButtonComponent button(String text, int width, boolean active, Runnable action) {
		ButtonComponent button = PackButton.button(Component.literal(text), b -> action.run());
		button.sizing(Sizing.fixed(width), Sizing.fixed(16));
		button.active(active);
		return button;
	}

	private void part(FlowLayout content, Part part, int inner) {
		LabelComponent title = label("§f" + part.which().title);
		title.margins(Insets.of(content.children().isEmpty() ? 0 : 6, 2, 0, 0));
		content.child(title);
		if (part.fit() != null) roomBar(content, part.fit());
		List<String> shown = part.shown();
		for (String id : shown) content.child(row(part, id, true, inner));
		LabelComponent header = label("§7Not shown");
		header.sizing(Sizing.fill(100), Sizing.fixed(ROW_HEIGHT));
		header.verticalTextAlignment(VerticalAlignment.CENTER);
		header.margins(Insets.top(2));
		notShown.put(part.which(), header);
		content.child(header);
		for (String id : LayoutEdit.hidden(shown, part.catalogue())) content.child(row(part, id, false, inner));
	}

	// letters at 6 px, display choice
	private static void roomBar(FlowLayout content, TableColumns.Fit fit) {
		FlowLayout track = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(3));
		track.surface(Surface.flat(0x30FFFFFF));
		int percent = fit.available() <= 0 ? 100 : (int) Math.clamp(Math.round(100.0 * fit.need() / fit.available()), 0, 100);
		BoxComponent fill = UIComponents.box(Sizing.fill(percent), Sizing.fill(100));
		fill.fill(true);
		fill.color(Color.ofArgb(fit.full() ? RED : GREEN));
		track.child(fill);
		content.child(track);
		int letters = Math.max(0, fit.available() - fit.need() - JournalTable.COLUMN_GAP) / LETTER;
		LabelComponent line = wrapped(fit.full() ? "§cFull: hide a column to make room"
				: letters == 0 ? "§8No room for more" : "§8Room for about " + letters + " more letters");
		line.margins(Insets.of(2, 2, 0, 0));
		content.child(line);
	}

	// whole row: click flips it, drag moves it. mouse comes from the screen, not owo
	private FlowLayout row(Part part, String id, boolean shown, int inner) {
		Font font = font();
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW_HEIGHT), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(3);
		FlowLayout grip = UIContainers.horizontalFlow(Sizing.fixed(7), Sizing.fixed(9));
		grip.surface(ScreenParts.GRIP);
		row.child(grip);
		String name = (shown ? "§f" : "§7") + part.labels().get(id);
		String note = part.notes().get(id);
		String action = shown ? "§8×" : "§8+";
		row.child(label(name));
		int used = 7 + 3 + font.width(name) + 3 + font.width(action);
		if (note != null && used + font.width(note) + 3 <= inner) {
			row.child(label(note));
			used += font.width(note) + 3;
		}
		// dropped if both dont fit
		String sample = part.samples().get(id);
		boolean fits = sample != null && used + 6 + font.width(sample) <= inner;
		LabelComponent value = label(fits ? sample : "");
		value.horizontalSizing(Sizing.expand());
		value.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		row.child(value);
		row.child(label(action));
		rows.add(new Row(part.which(), id, shown, row));
		return row;
	}

	private void done() {
		close();
		screen.rebuild(true);
	}

	private void reset(List<Part> list) {
		Surveyor.SETTINGS.change(s -> {
			JournalLayout layout = s.journalLayout();
			for (Part part : list) layout = part.which().with(layout, null);
			return s.withJournalLayout(layout);
		});
		screen.rebuild(true);
	}

	private void save(Part part, List<String> shown) {
		Which which = part.which();
		List<String> catalogue = part.catalogue();
		Surveyor.SETTINGS.change(s -> s.withJournalLayout(
				which.with(s.journalLayout(), LayoutEdit.saved(shown, which.saved(s.journalLayout()), catalogue))));
		screen.rebuild(true);
	}

	// true = a row took the click
	boolean grab(MouseButtonEvent click) {
		if (!editing || click.button() != 0 || scroll == null || !scroll.isInBoundingBox(click.x(), click.y())) return false;
		for (Row row : rows) {
			if (!row.view().isInBoundingBox(click.x(), click.y())) continue;
			pressed = row;
			pressX = click.x();
			pressY = click.y();
			moved = false;
			return true;
		}
		return false;
	}

	void dragTo(double mouseX, double mouseY) {
		if (pressed == null) return;
		if (!moved && Math.hypot(mouseX - pressX, mouseY - pressY) < DRAG_START) return;
		moved = true;
		UIComponent header = notShown.get(pressed.which());
		if (header != null && mouseY >= header.y()) {
			gap = -1;
			return;
		}
		List<int[]> shown = new ArrayList<>();
		for (Row row : rows) {
			if (row.which() == pressed.which() && row.shown()) shown.add(new int[]{row.view().y(), row.view().height()});
		}
		gap = LayoutEdit.gap(mouseY, shown);
	}

	// no move = a click
	void release() {
		if (pressed == null) return;
		Row row = pressed;
		pressed = null;
		Part part = parts.get(row.which());
		if (part == null) return;
		List<String> shown = part.shown();
		List<String> after;
		if (!moved) after = row.shown() ? LayoutEdit.hide(shown, row.id()) : LayoutEdit.show(shown, row.id());
		else if (gap < 0) after = LayoutEdit.hide(shown, row.id());
		else after = LayoutEdit.show(shown, row.id(), gap);
		if (!after.equals(shown)) save(part, after);
	}

	void draw(GuiGraphicsExtractor graphics) {
		if (pressed == null || !moved || scroll == null) return;
		FlowLayout from = pressed.view();
		if (inView(from.y()) && inView(from.y() + from.height())) {
			graphics.fill(from.x(), from.y(), from.x() + from.width(), from.y() + from.height(), 0x30FFFFFF);
		}
		int y;
		if (gap < 0) {
			UIComponent header = notShown.get(pressed.which());
			y = header.y() + header.height();
		} else {
			List<Row> shown = rows.stream().filter(r -> r.which() == pressed.which() && r.shown()).toList();
			if (shown.isEmpty()) return;
			y = gap < shown.size() ? shown.get(gap).view().y() : shown.getLast().view().y() + shown.getLast().view().height();
		}
		if (inView(y)) graphics.fill(from.x(), y - 1, from.x() + from.width(), y + 1, MARK);
	}

	// the list scrolls, rows past its edges still have a place
	private boolean inView(int y) {
		return y >= scroll.y() && y <= scroll.y() + scroll.height();
	}
}
