package dev.skysurveyor.mining;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

// Hypixel's cracks come a ping late, so this times them by how long your last blocks of that kind took
public final class BlockCracks {
	public interface Drawer {
		// 0 = just hit, 1 = as long as your blocks usually take
		void draw(long pos, double share);
	}

	static final int LAST_STAGE = 9;
	static final int MIN_BLOCKS = 5;
	private static final int TIMES_KEPT = 15;
	// quicker is a block mined in one hit, slower is a break in between
	private static final long SHORTEST = 100;
	private static final long LONGEST = 3_000;
	// Hypixel keeps the progress of a block you leave for about this long, after that it starts over
	private static final long KEPT = 3_000;
	// a block you left still goes within this
	private static final long GOES_WITHIN = 500;
	// left past this share of its time, nearly every block goes without another hit
	private static final double NEARLY = 0.6;

	private static final class Mined {
		final String kind;
		final long usual; // 0 = too few blocks of this kind yet
		long since;
		long before;
		long left = -1;
		boolean again;

		Mined(String kind, long usual, long now) {
			this.kind = kind;
			this.usual = usual;
			this.since = now;
		}

		long held(long now) {
			if (left < 0) return before + now - since;
			return before >= NEARLY * usual ? before + now - left : before;
		}
	}

	private final Map<String, Deque<Long>> times = new HashMap<>();
	private final Map<Long, Mined> blocks = new HashMap<>();
	private Mined current;

	public void onHit(long pos, String block, boolean boost, long now) {
		blocks.values().removeIf(mined -> mined.left >= 0 && now - mined.left > KEPT);
		String kind = (block.endsWith("_pane") ? block.substring(0, block.length() - "_pane".length()) : block) + (boost ? " boost" : "");
		Mined mined = blocks.get(pos);
		if (mined != null && mined == current) return;
		onRelease(now);
		if (mined == null || !mined.kind.equals(kind)) {
			boolean earlier = mined != null;
			mined = new Mined(kind, usual(kind), now);
			mined.again = earlier;
			blocks.put(pos, mined);
		} else {
			mined.since = now;
			mined.left = -1;
			mined.again = true;
		}
		current = mined;
	}

	public void onRelease(long now) {
		if (current == null) return;
		current.before = current.held(now);
		current.left = now;
		current = null;
	}

	public void onBreak(long pos, long now) {
		Mined mined = blocks.remove(pos);
		if (mined == null) return;
		if (mined == current) current = null;
		long took = now - mined.since;
		if (mined.again || took < SHORTEST || took > LONGEST || mined.left >= 0 && now - mined.left > GOES_WITHIN) return;
		Deque<Long> last = times.computeIfAbsent(mined.kind, k -> new ArrayDeque<>());
		last.addLast(took);
		if (last.size() > TIMES_KEPT) last.removeFirst();
	}

	public void onWorldChange() {
		blocks.clear();
		current = null;
	}

	public void draw(long now, Drawer drawer) {
		for (Map.Entry<Long, Mined> entry : blocks.entrySet()) {
			Mined mined = entry.getValue();
			if (mined.usual == 0 || mined.left >= 0 && now - mined.left > GOES_WITHIN) continue;
			drawer.draw(entry.getKey(), Math.min(1, (double) mined.held(now) / mined.usual));
		}
	}

	static int stage(double share) {
		return (int) Math.min(LAST_STAGE, share * (LAST_STAGE + 1));
	}

	public boolean isYours(long pos) {
		return blocks.containsKey(pos);
	}

	private long usual(String kind) {
		Deque<Long> last = times.get(kind);
		if (last == null || last.size() < MIN_BLOCKS) return 0;
		return last.stream().sorted().skip(last.size() / 2).findFirst().orElseThrow();
	}
}
