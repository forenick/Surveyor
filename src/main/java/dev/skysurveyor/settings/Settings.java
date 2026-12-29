package dev.skysurveyor.settings;

import static dev.skysurveyor.settings.Records.with;

// field names in all of these records are the keys in config.json, a renamed one loses what players set
public record Settings(MoneySettings money, JournalSettings journal, SummarySettings summary, PersonalBestSettings personalBests,
		DevSettings dev, EntryTitleSettings entryTitle, WaypointSettings waypoints, CalculatorSettings calculator, BadgeSettings badges,
		MiningSettings mining, SoundSettings sounds, TitleSettings titles, JournalLayout journalLayout,
		LooksSettings looks, PortalSettings portal, SkillSettings skills, UpdateSettings updates, ScreenSettings screen,
		CosmeticSettings cosmetics, WearSettings wear, PerformanceSettings performance) {
	public static final Settings DEFAULTS = new Settings(MoneySettings.DEFAULTS, JournalSettings.DEFAULTS, SummarySettings.DEFAULTS,
			PersonalBestSettings.DEFAULTS, DevSettings.DEFAULTS, EntryTitleSettings.DEFAULTS,
			WaypointSettings.DEFAULTS, CalculatorSettings.DEFAULTS, BadgeSettings.DEFAULTS, MiningSettings.DEFAULTS,
			SoundSettings.DEFAULTS, TitleSettings.DEFAULTS, JournalLayout.DEFAULTS, LooksSettings.DEFAULTS,
			PortalSettings.DEFAULTS, SkillSettings.DEFAULTS, UpdateSettings.DEFAULTS, ScreenSettings.DEFAULTS,
			CosmeticSettings.DEFAULTS, WearSettings.DEFAULTS, PerformanceSettings.DEFAULTS);

	public Settings withMoney(MoneySettings value) {
		return with(this, "money", value);
	}

	public Settings withJournal(JournalSettings value) {
		return with(this, "journal", value);
	}

	public Settings withSummary(SummarySettings value) {
		return with(this, "summary", value);
	}

	public Settings withPersonalBests(PersonalBestSettings value) {
		return with(this, "personalBests", value);
	}

	public Settings withEntryTitle(EntryTitleSettings value) {
		return with(this, "entryTitle", value);
	}

	public Settings withWaypoints(WaypointSettings value) {
		return with(this, "waypoints", value);
	}

	public Settings withDev(DevSettings value) {
		return with(this, "dev", value);
	}

	public Settings withCalculator(CalculatorSettings value) {
		return with(this, "calculator", value);
	}

	public Settings withBadges(BadgeSettings value) {
		return with(this, "badges", value);
	}

	public Settings withMining(MiningSettings value) {
		return with(this, "mining", value);
	}

	public Settings withSounds(SoundSettings value) {
		return with(this, "sounds", value);
	}

	public Settings withTitles(TitleSettings value) {
		return with(this, "titles", value);
	}

	public Settings withJournalLayout(JournalLayout value) {
		return with(this, "journalLayout", value);
	}

	public Settings withPortal(PortalSettings value) {
		return with(this, "portal", value);
	}

	public Settings withLooks(LooksSettings value) {
		return with(this, "looks", value);
	}

	public Settings withSkills(SkillSettings value) {
		return with(this, "skills", value);
	}

	public Settings withUpdates(UpdateSettings value) {
		return with(this, "updates", value);
	}

	public Settings withScreen(ScreenSettings value) {
		return with(this, "screen", value);
	}

	public Settings withCosmetics(CosmeticSettings value) {
		return with(this, "cosmetics", value);
	}

	public Settings withWear(WearSettings value) {
		return with(this, "wear", value);
	}

	public Settings withPerformance(PerformanceSettings value) {
		return with(this, "performance", value);
	}
}
