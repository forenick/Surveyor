package dev.skysurveyor.screen;

import java.util.Objects;

import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.FreeTextArea;
import dev.skysurveyor.journal.SessionBook;

import static dev.skysurveyor.screen.ScreenParts.label;

final class SessionFields {
	static final int FIELD = 14;
	private static final int NOTE_LINES = 4;

	private Long id;
	private TextBoxComponent name;
	private FreeTextArea note;
	private String savedName;
	private String savedNote;

	UIComponent nameBox(long sessionId) {
		id = sessionId;
		savedName = Objects.requireNonNullElse(Surveyor.JOURNAL.sessionBook().name(sessionId), "");
		name = nameField(savedName, "Name");
		return name;
	}

	static TextBoxComponent nameField(String text, String hint) {
		TextBoxComponent field = UIComponents.textBox(Sizing.fill(100));
		field.verticalSizing(Sizing.fixed(FIELD));
		field.setMaxLength(SessionBook.MAX_NAME);
		field.text(text);
		field.setHint(Component.literal(hint).setStyle(EditBox.SEARCH_HINT_STYLE));
		ScreenParts.rehome(field);
		return field;
	}

	static int noteHeight() {
		return NOTE_LINES * Minecraft.getInstance().font.lineHeight + 8;
	}

	static FreeTextArea noteArea(String text) {
		FreeTextArea area = new FreeTextArea(Sizing.fill(100), Sizing.fixed(noteHeight()), true);
		area.setCharacterLimit(SessionBook.MAX_NOTE);
		area.text(text);
		return area;
	}

	UIComponent noteBox(long sessionId) {
		id = sessionId;
		FlowLayout part = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		part.gap(2);
		part.margins(Insets.top(3));
		part.child(label("§7Note"));
		savedNote = Objects.requireNonNullElse(Surveyor.JOURNAL.sessionBook().note(sessionId), "");
		note = noteArea(savedNote);
		part.child(note);
		return part;
	}

	boolean focused() {
		return name != null && name.isFocused() || note != null && note.isFocused();
	}

	boolean nameFocused() {
		return name != null && name.isFocused();
	}

	boolean poll() {
		return !focused() && save();
	}

	boolean save() {
		if (id == null) return false;
		String nameText = name == null ? null : name.getValue();
		String noteText = note == null ? null : note.getValue();
		if (Objects.equals(nameText, savedName) && Objects.equals(noteText, savedNote)) return false;
		SessionBook book = Surveyor.JOURNAL.sessionBook();
		SessionBook now = book;
		if (name != null) now = now.withName(id, nameText);
		if (note != null) now = now.withNote(id, noteText);
		boolean same = Objects.equals(now.name(id), book.name(id)) && Objects.equals(now.note(id), book.note(id));
		if (!same && !Surveyor.sessionBook(now)) return false;
		savedName = nameText;
		savedNote = noteText;
		return !same;
	}

	void forget() {
		id = null;
		name = null;
		note = null;
		savedName = null;
		savedNote = null;
	}
}
