package dev.skysurveyor.hud;

import java.util.List;

// every alert title's text. & codes, {name} = the ability, effect or deployable. display choices
public enum AlertText {
	READY("ready", "Ready title", "&a{ability} ready", "", "{ability}"),
	HOLD("hold", "Hold your boost", "&6Hold your {ability}", "&7It won't be back before you freeze", "{ability}"),
	PITY("pity", "Pity stuck alert", "&cPity not going up", "&7Switch lobbies to fix it", null),
	EFFECT("effect", "Effect ran out alert", "&c{effect} ran out", "", "{effect}"),
	DEPLOYABLE_OUT("deployable_out", "Deployable alert", "&c{deployable} ran out", "", "{deployable}"),
	DEPLOYABLE_NONE("deployable_none", "Deployable alert", "&cNo {deployable}", "&7None active in this shaft", "{deployable}");

	private final String id;
	private final String setting;
	private final String title;
	private final String line;
	// null = no name in it
	private final String placeholder;

	AlertText(String id, String setting, String title, String line, String placeholder) {
		this.id = id;
		this.setting = setting;
		this.title = title;
		this.line = line;
		this.placeholder = placeholder;
	}

	// config.json keys, never rename
	public String id() {
		return id;
	}

	// the settings row it belongs to
	public String setting() {
		return setting;
	}

	public String defaultTitle() {
		return title;
	}

	public String defaultLine() {
		return line;
	}

	public String placeholder() {
		return placeholder;
	}

	public EntryTitle.Text text(String name) {
		return text(title, line, name);
	}

	// empty line = none
	public EntryTitle.Text text(String title, String line, String name) {
		String shownLine = fill(line, name);
		return new EntryTitle.Text(fill(title, name), shownLine.isEmpty() ? List.of() : List.of(shownLine), 1);
	}

	private String fill(String text, String name) {
		String out = colors(text);
		return placeholder == null || name == null ? out : out.replace(placeholder, name);
	}

	// &c -> §c, only real codes
	public static String colors(String text) {
		return text.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
	}

	public static List<AlertText> of(String setting) {
		return java.util.Arrays.stream(values()).filter(t -> t.setting.equals(setting)).toList();
	}
}
