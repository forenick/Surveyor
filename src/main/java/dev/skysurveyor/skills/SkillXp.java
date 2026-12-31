package dev.skysurveyor.skills;

import java.util.Locale;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

public final class SkillXp {
	// a bigger jump is another profile or a gap, so it isn't counted as XP. our own limit, not the game's
	static final long MAX_JUMP = 5_000_000;

	public record Reading(double plus, Long total, Long done, Long need, Double percent) {
	}

	public record Gain(long xp, Integer levelUp) {
		static final Gain NONE = new Gain(0, null);
	}

	// lower for the first bar after a world change, that's where a profile switch shows up
	// a Pickobulus blast that opens a portal is already 33k in one bar
	static final long MAX_WARP_JUMP = 100_000;

	private final TextPatterns patterns;
	private volatile Long total;
	private Long done;
	private Long need;
	private Integer liveLevel;
	private String lastBar;
	private boolean warped;

	public SkillXp(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public static Reading parse(TextPatterns patterns, String legacy) {
		Matcher m = patterns.match("skill.mining", TextPatterns.clean(legacy));
		if (m == null) return null;
		double plus = Double.parseDouble(m.group("plus").replace(",", ""));
		if (m.group("percent") != null) return new Reading(plus, null, null, null, Double.parseDouble(m.group("percent")));
		Long done = amount(m.group("done"));
		Long need = amount(m.group("need"));
		if (done == null || need == null) return null;
		// a maxed skill shows /0, and its number starts counting at level 60
		return need == 0 ? new Reading(plus, SkillLevels.total(SkillLevels.CAP) + done, null, null, null) : new Reading(plus, null, done, need, null);
	}

	static Long amount(String text) {
		String t = text.replace(",", "").toLowerCase(Locale.ROOT);
		double unit = 1;
		if (t.endsWith("k")) unit = 1e3;
		else if (t.endsWith("m")) unit = 1e6;
		if (unit > 1) t = t.substring(0, t.length() - 1);
		try {
			return Math.round(Double.parseDouble(t) * unit);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public Gain onActionBar(String legacy) {
		if (legacy.equals(lastBar)) return Gain.NONE;
		lastBar = legacy;
		Reading reading = parse(patterns, legacy);
		return reading == null ? Gain.NONE : onReading(reading);
	}

	public Gain onReading(Reading r) {
		if (r.percent() != null) return Gain.NONE;
		long most = warped ? MAX_WARP_JUMP : MAX_JUMP;
		warped = false;
		Long now = r.total();
		if (now == null) {
			Integer level = SkillLevels.levelForNeed(r.need());
			if (level != null) {
				now = SkillLevels.total(level) + r.done();
			} else {
				return byDone(r.done(), r.need(), most);
			}
		}
		done = null;
		need = null;
		Long before = total;
		total = now;
		int level = SkillLevels.of(now).level();
		Integer was = liveLevel;
		liveLevel = level;
		if (before == null) return Gain.NONE;
		long xp = now - before;
		if (xp <= 0 || xp > most) return Gain.NONE;
		return new Gain(xp, was != null && level > was ? level : null);
	}

	private Gain byDone(long nowDone, long nowNeed, long most) {
		total = null;
		liveLevel = null;
		Long beforeDone = done;
		Long beforeNeed = need;
		done = nowDone;
		need = nowNeed;
		if (beforeDone == null) return Gain.NONE;
		long xp = nowNeed == beforeNeed && nowDone >= beforeDone ? nowDone - beforeDone : beforeNeed - beforeDone + nowDone;
		return xp <= 0 || xp > most ? Gain.NONE : new Gain(xp, null);
	}

	public Long total() {
		return total;
	}

	public SkillLevels.Level level() {
		Long t = total();
		return t == null ? null : SkillLevels.of(t);
	}

	public void reset() {
		lastBar = null;
		warped = true;
	}
}
