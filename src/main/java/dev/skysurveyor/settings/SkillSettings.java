package dev.skysurveyor.settings;

import dev.skysurveyor.skills.SkillLevels;

public record SkillSettings(Long miningXp, Long miningTotal) {
	public static final SkillSettings DEFAULTS = new SkillSettings(null, null);

	public SkillSettings repaired() {
		return miningTotal == null || miningTotal >= 0 ? this : withMiningTotal(null);
	}

	public Long total() {
		if (miningTotal != null) return miningTotal;
		long capped = SkillLevels.total(SkillLevels.CAP);
		return miningXp != null && miningXp >= capped ? (Long) (miningXp + capped) : null;
	}

	public SkillSettings withMiningTotal(Long value) {
		return new SkillSettings(miningXp, value);
	}
}
