package dev.skysurveyor.skills;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.util.Resources;

// the game stops at 60, past that this is SkyHanni's overflow rule: the step per level doubles every 10 levels
public final class SkillLevels {
	public static final int CAP = 60;
	private static final long OVERFLOW_START = 7_000_000;
	private static final long OVERFLOW_SLOPE = 600_000;
	public static final int MAX_LEVEL = 300;

	private static long[] costs;

	public record Level(int level, long done, long need) {
		public long left() {
			return Math.max(0, need - done);
		}
	}

	private SkillLevels() {
	}

	static long[] parse(List<String> lines) {
		List<Long> out = new ArrayList<>();
		for (String line : lines) {
			line = line.strip();
			if (line.isEmpty() || line.startsWith("#")) continue;
			out.add(Long.parseLong(line));
		}
		return out.stream().mapToLong(Long::longValue).toArray();
	}

	private static synchronized long[] costs() {
		if (costs == null) {
			List<String> lines = Resources.lines("/skysurveyor/skill_levels.txt");
			if (lines == null) throw new IllegalStateException("skysurveyor/skill_levels.txt missing");
			long[] read = parse(lines);
			if (read.length != CAP) throw new IllegalStateException("skysurveyor/skill_levels.txt needs " + CAP + " levels, has " + read.length);
			costs = read;
		}
		return costs;
	}

	public static long cost(int level) {
		long[] c = costs();
		if (level < 0) return c[0];
		if (level < CAP) return c[level];
		long need = OVERFLOW_START + OVERFLOW_SLOPE;
		long slope = OVERFLOW_SLOPE;
		for (int at = CAP + 1; at <= level; at++) {
			need += slope;
			if (at % 10 == 0) slope *= 2;
		}
		return need;
	}

	public static long total(int level) {
		long total = 0;
		for (int at = 0; at < Math.min(level, MAX_LEVEL); at++) total += cost(at);
		return total;
	}

	public static Level of(long total) {
		long base = 0;
		int level = 0;
		long need = cost(0);
		while (level < MAX_LEVEL && total >= base + need) {
			base += need;
			level++;
			need = cost(level);
		}
		return new Level(level, Math.max(0, total - base), need);
	}

	// works since no two levels up to 60 cost the same
	public static Integer levelForNeed(long need) {
		long[] c = costs();
		for (int level = 0; level < CAP; level++) {
			if (c[level] == need) return level;
		}
		return null;
	}

	public static int nextRound(int level) {
		return (level / 10 + 1) * 10;
	}
}
