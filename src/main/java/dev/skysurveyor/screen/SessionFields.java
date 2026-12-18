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
	private static final int FIELD = 14;
	private static final int NOTE_LINES = 4;

	private Long id;
	private TextBoxComponent name;
	private FreeTextArea note;

	UIComponent nameBox(long sessionId) {
		id = sessionId;
		name = UIComponents.textBox(Sizing.fill(100));
		name.verticalSizing(Sizing.fixed(FIELD));
		name.setMaxLength(SessionBook.MAX_NAME);
		name.text(Objects.requireNonNullElse(Surveyor.JOURNAL.sessionBook().name(sessionId), ""));
		name.setHint(Component.literal("Name").setStyle(EditBox.SEARCH_HINT_STYLE));
		ScreenParts.rehome(name);
		return name;
	}

	UIComponent noteBox(long sessionId) {
		id = sessionId;
		FlowLayout part = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		part.gap(2);
		part.margins(Insets.top(3));
		part.child(label("§7Note"));
		note = new FreeTextArea(Sizing.fill(100), Sizing.fixed(NOTE_LINES * Minecraft.getInstance().font.lineHeight + 8), true);
		note.setCharacterLimit(SessionBook.MAX_NOTE);
		note.text(Objects.requireNonNullElse(Surveyor.JOURNAL.sessionBook().note(sessionId), ""));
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
		SessionBook book = Surveyor.JOURNAL.sessionBook();
		SessionBook now = book;
		if (name != null) now = now.withName(id, name.getValue());
		if (note != null) now = now.withNote(id, note.getValue());
		if (Objects.equals(now.name(id), book.name(id)) && Objects.equals(now.note(id), book.note(id))) return false;
		return Surveyor.sessionBook(now);
	}

	void forget() {
		id = null;
		name = null;
		note = null;
	}
}
