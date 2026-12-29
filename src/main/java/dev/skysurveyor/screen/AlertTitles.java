package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.core.Sizing;

import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.settings.TitleSettings;

// the boxes for an alert's own title and the line under it
final class AlertTitles {
	private static final class Field {
		private final AlertText text;
		private final boolean line;
		private final TextBoxComponent box;
		private String last;
		private boolean pending;
		private int typedAt;

		Field(AlertText text, boolean line, TextBoxComponent box) {
			this.text = text;
			this.line = line;
			this.box = box;
			last = box.getValue();
		}
	}

	private final SettingsHost host;
	private final List<Field> fields = new ArrayList<>();

	AlertTitles(SettingsHost host) {
		this.host = host;
	}

	static String help(List<AlertText> texts) {
		String name = texts.getFirst().placeholder();
		return "§7& and a code for colours: &c red, &a green, &6 gold, &7 grey, &l bold."
				+ (name == null ? "" : " " + name + " is its name.") + " An empty line under it shows none.";
	}

	static String name(AlertText text, boolean line) {
		String what = text.part();
		if (line) return "§7" + (what.isEmpty() ? "Line under it" : what + " line");
		return "§7" + (what.isEmpty() ? "Title" : what + " title");
	}

	TextBoxComponent box(AlertText text, boolean line, int width) {
		TextBoxComponent box = UIComponents.textBox(Sizing.fixed(width));
		box.verticalSizing(Sizing.fixed(PackButton.HEIGHT));
		box.setMaxLength(TitleSettings.MAX_LENGTH);
		TitleSettings titles = host.settings().titles();
		box.text(line ? titles.line(text) : titles.title(text));
		fields.add(new Field(text, line, box));
		return box;
	}

	void clear() {
		fields.clear();
	}

	boolean typing() {
		return fields.stream().anyMatch(field -> field.box.isFocused());
	}

	boolean changed(List<AlertText> texts) {
		return texts.stream().anyMatch(text -> !host.settings().titles().isDefault(text));
	}

	void reset(List<AlertText> texts) {
		for (Field field : fields) field.pending = false;
		host.apply(s -> {
			TitleSettings titles = s.titles();
			for (AlertText text : texts) titles = titles.reset(text);
			return s.withTitles(titles);
		});
	}

	// Caxton cancels onValueChange, so owo's onChanged never fires: poll the text
	void poll() {
		for (Field field : List.copyOf(fields)) {
			String value = field.box.getValue();
			if (!value.equals(field.last)) {
				field.last = value;
				field.pending = true;
				field.typedAt = host.ticks();
			}
			if (field.pending && (!field.box.isFocused() || host.ticks() - field.typedAt >= NumberField.TYPE_DELAY)) {
				field.pending = false;
				host.apply(s -> s.withTitles(s.titles().with(field.text, field.line, value)));
				// applying saved the other boxes too and can replace them all, so stop here
				return;
			}
		}
	}

	void save() {
		TitleSettings titles = host.settings().titles();
		for (Field field : fields) {
			String value = field.box.getValue();
			if (!field.pending && value.equals(field.last)) continue;
			field.last = value;
			field.pending = false;
			titles = titles.with(field.text, field.line, value);
		}
		if (titles.equals(host.settings().titles())) return;
		TitleSettings next = titles;
		host.keep(s -> s.withTitles(next));
	}
}
