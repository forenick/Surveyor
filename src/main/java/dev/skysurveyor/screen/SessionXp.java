package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongFunction;

import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.skills.SkillLevels;
import dev.skysurveyor.skills.XpRoad;
import dev.skysurveyor.util.Format;

// the Mining XP Surveyor saw in some sessions, and how far the next levels are at that pace
record SessionXp(long xp, Double perHour, SkillLevels.Level level) {
	private static final int LEVELS = 2;

	static SessionXp of(List<SessionSummary> sessions, LongFunction<Long> gained, SkillLevels.Level level) {
		long xp = 0;
		long millis = 0;
		for (SessionSummary session : sessions) {
			Long seen = gained.apply(session.id());
			if (seen == null) continue;
			xp += seen;
			millis += session.rateMillis();
		}
		return new SessionXp(xp, xp == 0 ? null : JournalStats.perHour(xp, millis), level);
	}

	boolean any() {
		return xp != 0 || level != null;
	}

	List<XpRoad.Step> steps() {
		return XpRoad.of(level, perHour, LEVELS);
	}

	List<String> tip() {
		List<String> tip = new ArrayList<>();
		tip.add("§fMining XP §7" + Format.number(xp));
		tip.add("§7From your action bar, only what Surveyor saw");
		if (level != null) tip.add("§7Level §f" + level.level() + " §8" + StatsText.brief(level.done()) + " of " + StatsText.brief(level.need()));
		return tip;
	}
}
