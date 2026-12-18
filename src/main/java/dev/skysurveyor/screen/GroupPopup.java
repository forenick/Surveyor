package dev.skysurveyor.screen;

import java.util.List;
import java.util.Objects;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.ColorGrid;
import dev.skysurveyor.hud.FreeTextArea;
import dev.skysurveyor.journal.SessionBook;

import static dev.skysurveyor.screen.ScreenParts.label;

final class GroupPopup {
	static final Object KEY = new Object();
	private static final String FREE_COLORS = "ab6d9ec5";
	private static final int PAD = 4;
	private static final int GAP = 3;
	private static final int WIDTH = 130;
	private static final int FIELD = 14;
	private static final int GRID = 26;
	private static final int BUTTON = 16;

	private final Runnable changed;
	private List<Long> ids;
	private Long member;
	private String color;
	private String typedName;
	private String typedNote;
	private TextBoxComponent name;
	private FreeTextArea note;
	private Dropdown.Anchor anchor;
	private boolean beside;

	GroupPopup(Runnable changed) {
		this.changed = changed;
	}

	void startNew(List<Long> sessionIds, UIComponent button) {
		forget();
		ids = List.copyOf(sessionIds);
		color = freeColor(Surveyor.JOURNAL.sessionBook());
		typedName = "";
		anchor = Dropdown.Anchor.of(button);
		beside = false;
	}

	void startEdit(long anyMember, UIComponent bar) {
		forget();
		SessionBook.Group group = Surveyor.JOURNAL.sessionBook().group(anyMember);
		if (group == null) return;
		member = anyMember;
		color = group.color();
		typedName = Objects.requireNonNullElse(group.name(), "");
		typedNote = Objects.requireNonNullElse(group.note(), "");
		anchor = Dropdown.Anchor.of(bar);
		beside = true;
	}

	private void forget() {
		ids = null;
		member = null;
		name = null;
		note = null;
		typedNote = null;
	}

	FlowLayout build(int screenWidth, int screenHeight, int pad, Runnable refresh) {
		keepTyped();
		int line = Minecraft.getInstance().font.lineHeight;
		int noteHeight = 4 * line + 8;
		boolean edit = member != null;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(WIDTH + 2 * PAD), Sizing.content());
		panel.surface(JournalScreen.OVERLAY);
		panel.padding(Insets.of(PAD));
		panel.gap(GAP);
		panel.mouseDown().subscribe((event, doubleClick) -> true);

		name = UIComponents.textBox(Sizing.fill(100));
		name.verticalSizing(Sizing.fixed(FIELD));
		name.setMaxLength(SessionBook.MAX_NAME);
		name.text(typedName);
		name.setHint(Component.literal("Group name").setStyle(EditBox.SEARCH_HINT_STYLE));
		ScreenParts.rehome(name);
		panel.child(name);

		panel.child(ColorGrid.of(color, code -> {
			color = code;
			if (member != null) save();
			refresh.run();
		}, (c, text) -> c.tooltip(Component.literal(text))));

		if (edit) {
			panel.child(label("§7Note"));
			note = new FreeTextArea(Sizing.fill(100), Sizing.fixed(noteHeight), true);
			note.setCharacterLimit(SessionBook.MAX_NOTE);
			note.text(typedNote);
			panel.child(note);
		}

		FlowLayout buttons = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		buttons.horizontalAlignment(HorizontalAlignment.RIGHT);
		ButtonComponent button = edit ? PackButton.sized("Ungroup", 8, b -> ungroup()) : PackButton.sized("Group", 8, b -> group());
		buttons.child(button);
		panel.child(buttons);

		int height = 2 * PAD + FIELD + GAP + GRID + GAP + BUTTON + (edit ? line + GAP + noteHeight + GAP : 0);
		int width = WIDTH + 2 * PAD;
		int x = beside ? anchor.x() + anchor.width() + 2 : anchor.x() + anchor.width() - width;
		int y = beside ? anchor.y() : anchor.y() + anchor.height() + 1;
		if (y + height > screenHeight - pad) y = beside ? screenHeight - pad - height : anchor.y() - 1 - height;
		x = Math.max(pad, Math.min(x, screenWidth - pad - width));
		y = Math.max(pad, y);
		panel.positioning(Positioning.absolute(x - pad, y - pad));
		return panel;
	}

	void focusName(FocusHandler focus) {
		// owo focuses only on keyboard cycle
		if (name != null && focus != null) focus.focus(name, UIComponent.FocusSource.KEYBOARD_CYCLE);
	}

	boolean nameFocused() {
		return name != null && name.isFocused();
	}

	boolean editing() {
		return member != null;
	}

	void group() {
		if (ids == null) return;
		keepTyped();
		Surveyor.sessionBook(Surveyor.JOURNAL.sessionBook().withGroup(ids, typedName, color));
		ids = null;
		changed.run();
	}

	void closed() {
		save();
		forget();
		changed.run();
	}

	boolean save() {
		if (member == null) return false;
		keepTyped();
		SessionBook book = Surveyor.JOURNAL.sessionBook();
		SessionBook.Group had = book.group(member);
		if (had == null) return false;
		SessionBook now = book.withGroupEdit(member, typedName, typedNote, color);
		SessionBook.Group group = now.group(member);
		if (Objects.equals(group.name(), had.name()) && Objects.equals(group.note(), had.note()) && group.color().equals(had.color())) return false;
		return Surveyor.sessionBook(now);
	}

	private void ungroup() {
		if (member == null) return;
		Surveyor.sessionBook(Surveyor.JOURNAL.sessionBook().withoutGroup(member));
		member = null;
		changed.run();
	}

	private void keepTyped() {
		if (name != null) typedName = name.getValue();
		if (note != null) typedNote = note.getValue();
	}

	private static String freeColor(SessionBook book) {
		for (char c : FREE_COLORS.toCharArray()) {
			String code = String.valueOf(c);
			if (book.groups().stream().noneMatch(g -> g.color().equals(code))) return code;
		}
		return FREE_COLORS.substring(0, 1);
	}
}
