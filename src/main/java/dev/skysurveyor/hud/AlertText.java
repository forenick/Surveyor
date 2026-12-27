package dev.skysurveyor.hud;

import java.util.List;

import dev.skysurveyor.settings.SettingsList;

public enum AlertText {
	READY("ready", SettingsList.READY_ALERT, "", "&a{ability} ready", "", "{ability}"),
	HOLD("hold", SettingsList.HOLD_BOOST, "", "&6Hold your {ability}", "&7It won't be back before you freeze", "{ability}"),
	PITY("pity", SettingsList.PITY_ALERT, "", "&cPity not going up", "&7Switch lobbies to fix it", null),
	EFFECT("effect", SettingsList.EFFECT_ALERT, "", "&c{effect} ran out", "", "{effect}"),
	DEPLOYABLE_OUT("deployable_out", SettingsList.DEPLOYABLE_ALERT, "Ran out", "&c{deployable} ran out", "", "{deployable}"),
	DEPLOYABLE_NONE("deployable_none", SettingsList.DEPLOYABLE_ALERT, "None out", "&cNo {deployable}", "&7None active in this shaft",
			"{deployable}"),
	SWAP_DRILL("swap_drill", SettingsList.SWAP_DRILL, "", "&bSwap drill", "&7{cold} Cold", "{cold}"),
	GOAL("goal", SettingsList.GOAL_ALERT, "", "&6Goal reached", "&f{upgrade}", "{upgrade}"),
	COOLDOWN_OVER("cooldown_over", SettingsList.COOLDOWN_ALERT, "Over", "&aShaft cooldown over", "", null),
	COOLDOWN_WAIT("cooldown_wait", SettingsList.COOLDOWN_ALERT, "Wait", "&cWait {time}", "&7Shaft cooldown", "{time}"),
	LEVEL_UP("level_up", SettingsList.LEVEL_UP_ALERT, "", "&3&lMINING {level}", "", "{level}"),
	COUNTDOWN("countdown", SettingsList.COUNTDOWN_ALERT, "", "&e{seconds}", "", "{seconds}"),
	METER_PICK("meter_pick", SettingsList.METER_ALERT, "Pick", "&dPick {drop}", "&7On your corpse RNG meter", "{drop}"),
	METER_OFF("meter_off", SettingsList.METER_ALERT, "Take off", "&dTake off {drop}", "&7From your corpse RNG meter", "{drop}");

	private final String id;
	private final String setting;
	private final String part;
	private final String title;
	private final String line;
	private final String placeholder;

	AlertText(String id, String setting, String part, String title, String line, String placeholder) {
		this.id = id;
		this.setting = setting;
		this.part = part;
		this.title = title;
		this.line = line;
		this.placeholder = placeholder;
	}

	// saved in config.json, never rename one
	public String id() {
		return id;
	}

	public String setting() {
		return setting;
	}

	public String part() {
		return part;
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

	public EntryTitle.Text text(String title, String line, String name) {
		String shownLine = fill(line, name);
		return new EntryTitle.Text(fill(title, name), shownLine.isEmpty() ? List.of() : List.of(shownLine), 1);
	}

	private String fill(String text, String name) {
		String out = colors(text);
		return placeholder == null || name == null ? out : out.replace(placeholder, name);
	}

	public static String colors(String text) {
		return text.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
	}

	public static List<AlertText> of(String setting) {
		return java.util.Arrays.stream(values()).filter(t -> t.setting.equals(setting)).toList();
	}
}
