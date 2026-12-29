package dev.skysurveyor.settings;

import java.util.List;

import dev.skysurveyor.settings.SettingsList.Category;
import dev.skysurveyor.settings.SettingsList.Section;

// what the settings page shows: a category or what a search finds, and the setting that is picked in it
public final class SettingsView {
	private String category = SettingsList.CATEGORIES.getFirst().id();
	private String query = "";
	private Setting picked;

	// a category's id or a setting's name. a setting that is folded away opens on the one it belongs to
	public void open(String at, Settings settings) {
		for (Category c : SettingsList.CATEGORIES) {
			if (c.id().equals(at)) {
				open(c);
				return;
			}
			Setting shown = null;
			for (Setting setting : c.settings()) {
				if (!setting.folded(settings)) shown = setting;
				if (!setting.name().equals(at)) continue;
				open(c);
				picked = shown;
				return;
			}
		}
	}

	public void open(Category c) {
		category = c.id();
		query = "";
		picked = null;
	}

	public Category category() {
		return SettingsList.CATEGORIES.stream().filter(c -> c.id().equals(category)).findFirst().orElseThrow();
	}

	public boolean searching() {
		return !query.isBlank();
	}

	public String query() {
		return query;
	}

	public void search(String typed) {
		query = typed;
		picked = null;
	}

	public int hits(Category c) {
		return c.matching(query).settings().size();
	}

	// a search has one section per category, and shows what is folded away too
	public List<Section> sections(Settings settings) {
		if (searching()) {
			return SettingsList.CATEGORIES.stream().map(c -> new Section(c.name(), c.matching(query).settings())).filter(s -> !s.settings().isEmpty()).toList();
		}
		return category().sections().stream().map(s -> new Section(s.name(), s.settings().stream().filter(one -> !one.folded(settings)).toList()))
				.filter(s -> !s.settings().isEmpty()).toList();
	}

	public List<Setting> shown(Settings settings) {
		return sections(settings).stream().flatMap(s -> s.settings().stream()).toList();
	}

	public void pick(Setting setting) {
		picked = setting;
	}

	// null when nothing is picked, or when what was picked is folded away now
	public Setting picked(Settings settings) {
		return picked != null && shown(settings).contains(picked) ? picked : null;
	}
}
