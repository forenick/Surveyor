package dev.skysurveyor.settings;

// "skills" in config.json since 0.32 (suggestions-032), names never rename. not a setting, the mod writes it
// miningXp = the bars number up to 0.30.0-beta.2, too low past 60. never read, stays in the file
// miningTotal = last total xp, level 1 to 60 included, null = never seen
public record SkillSettings(Long miningXp, Long miningTotal) {
	public static final SkillSettings DEFAULTS = new SkillSettings(null, null);

	public SkillSettings repaired() {
		return miningTotal == null || miningTotal >= 0 ? this : withMiningTotal(null);
	}

	public SkillSettings withMiningTotal(Long value) {
		return new SkillSettings(miningXp, value);
	}
}
