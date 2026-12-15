package dev.skysurveyor.settings;

// "skills" in config.json since 0.32 (suggestions-032), names never rename. not a setting, the mod writes it
// miningXp = last total xp the action bar showed, null = never seen
public record SkillSettings(Long miningXp) {
	public static final SkillSettings DEFAULTS = new SkillSettings(null);

	public SkillSettings repaired() {
		return miningXp == null || miningXp < 0 ? DEFAULTS : this;
	}

	public SkillSettings withMiningXp(Long value) {
		return new SkillSettings(value);
	}
}
