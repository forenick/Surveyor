package dev.skysurveyor.settings;

import dev.skysurveyor.skills.SkillLevels;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

public record SkillSettings(Long miningXp, Long miningTotal, Boolean coleweightList) {
	public static final SkillSettings DEFAULTS = new SkillSettings(null, null, null);

	public SkillSettings {
		if (miningTotal != null && miningTotal < 0) miningTotal = null;
		coleweightList = or(coleweightList, true);
	}

	public boolean isColeweightList() {
		return coleweightList;
	}

	public SkillSettings withColeweightList(boolean value) {
		return with(this, "coleweightList", value);
	}

	public Long total() {
		if (miningTotal != null) return miningTotal;
		// miningXp is the old key: once maxed it leaves out the XP up to 60. too low to be maxed = can't tell
		long capped = SkillLevels.total(SkillLevels.CAP);
		return miningXp != null && miningXp >= capped ? (Long) (miningXp + capped) : null;
	}

	public SkillSettings withMiningTotal(Long value) {
		return with(this, "miningTotal", value);
	}
}
