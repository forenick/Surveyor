package dev.skysurveyor.settings;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.google.gson.JsonElement;

// whole = not in the file while it's all default, so better defaults still reach the player
record ConfigSection<T>(String key, Class<T> type, Function<Settings, T> get, BiFunction<Settings, T, Settings> with, boolean whole) {
	static final ConfigSection<MoneySettings> MONEY = new ConfigSection<>("money", MoneySettings.class, Settings::money, Settings::withMoney, false);
	static final ConfigSection<JournalSettings> JOURNAL = new ConfigSection<>("journal", JournalSettings.class, Settings::journal,
			Settings::withJournal, false);
	static final ConfigSection<SummarySettings> SUMMARY = new ConfigSection<>("summary", SummarySettings.class, Settings::summary,
			Settings::withSummary, false);
	static final ConfigSection<PersonalBestSettings> PERSONAL_BESTS = new ConfigSection<>("personalBests", PersonalBestSettings.class,
			Settings::personalBests, Settings::withPersonalBests, true);
	static final ConfigSection<DevSettings> DEV = new ConfigSection<>("dev", DevSettings.class, Settings::dev, Settings::withDev, false);
	static final ConfigSection<EntryTitleSettings> ENTRY_TITLE = new ConfigSection<>("entryTitle", EntryTitleSettings.class, Settings::entryTitle,
			Settings::withEntryTitle, false);
	static final ConfigSection<WaypointSettings> WAYPOINTS = new ConfigSection<>("waypoints", WaypointSettings.class, Settings::waypoints,
			Settings::withWaypoints, false);
	static final ConfigSection<CalculatorSettings> CALCULATOR = new ConfigSection<>("calculator", CalculatorSettings.class, Settings::calculator,
			Settings::withCalculator, true);
	static final ConfigSection<BadgeSettings> BADGES = new ConfigSection<>("badges", BadgeSettings.class, Settings::badges,
			Settings::withBadges, false);
	static final ConfigSection<MiningSettings> MINING = new ConfigSection<>("mining", MiningSettings.class, Settings::mining,
			Settings::withMining, false);
	static final ConfigSection<SoundSettings> SOUNDS = new ConfigSection<>("sounds", SoundSettings.class, Settings::sounds,
			Settings::withSounds, false);
	static final ConfigSection<TitleSettings> TITLES = new ConfigSection<>("titles", TitleSettings.class, Settings::titles,
			Settings::withTitles, true);
	static final ConfigSection<JournalLayout> JOURNAL_LAYOUT = new ConfigSection<>("journalLayout", JournalLayout.class, Settings::journalLayout,
			Settings::withJournalLayout, true);
	static final ConfigSection<LooksSettings> LOOKS = new ConfigSection<>("looks", LooksSettings.class, Settings::looks, Settings::withLooks, false);
	static final ConfigSection<PortalSettings> PORTAL = new ConfigSection<>("portal", PortalSettings.class, Settings::portal,
			Settings::withPortal, false);
	static final ConfigSection<SkillSettings> SKILLS = new ConfigSection<>("skills", SkillSettings.class, Settings::skills,
			Settings::withSkills, true);
	static final ConfigSection<UpdateSettings> UPDATES = new ConfigSection<>("updates", UpdateSettings.class, Settings::updates,
			Settings::withUpdates, true);
	static final ConfigSection<ScreenSettings> SCREEN = new ConfigSection<>("screen", ScreenSettings.class, Settings::screen,
			Settings::withScreen, false);
	static final ConfigSection<CosmeticSettings> COSMETICS = new ConfigSection<>("cosmetics", CosmeticSettings.class, Settings::cosmetics,
			Settings::withCosmetics, false);
	static final ConfigSection<WearSettings> WEAR = new ConfigSection<>("wear", WearSettings.class, Settings::wear, Settings::withWear, false);
	static final ConfigSection<PerformanceSettings> PERFORMANCE = new ConfigSection<>("performance", PerformanceSettings.class,
			Settings::performance, Settings::withPerformance, false);
	// load order, new ones last
	static final List<ConfigSection<?>> ALL = List.of(MONEY, JOURNAL, SUMMARY, PERSONAL_BESTS, DEV, ENTRY_TITLE, WAYPOINTS, CALCULATOR, BADGES,
			MINING, SOUNDS, TITLES, JOURNAL_LAYOUT, LOOKS, PORTAL, SKILLS, UPDATES, SCREEN, COSMETICS, WEAR, PERFORMANCE);

	boolean isDefault(Settings settings) {
		return of(settings).equals(of(Settings.DEFAULTS));
	}

	T of(Settings settings) {
		return get.apply(settings);
	}

	Settings in(Settings settings, T value) {
		return with.apply(settings, value);
	}

	T read(JsonElement json) {
		return ConfigFile.GSON.fromJson(json, type);
	}
}
