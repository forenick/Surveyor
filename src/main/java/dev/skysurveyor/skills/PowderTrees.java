package dev.skysurveyor.skills;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

// the tab list shows the powder left in the HOTM tree in use, so swapping trees moves it by millions
// left minus all powder counted so far only changes when powder is spent, that's how a tree is recognised
final class PowderTrees {
	// more at once is a tree not seen before or a reset. our own limit, not the game's
	static final long MAX_GAIN = 250_000;
	private static final int KEEP = 4;

	private final Deque<Powder> trees = new ArrayDeque<>();
	private Powder counted = Powder.NONE;

	void loaded(List<PowderGain> lines) {
		for (PowderGain line : lines) {
			counted = counted.plus(line.gained());
			use(line.tree());
		}
	}

	Powder gain(Powder left) {
		for (Powder tree : trees) {
			Powder gain = left.minus(tree).minus(counted);
			if (!gain.isGain(MAX_GAIN)) continue;
			use(tree);
			counted = counted.plus(gain);
			return gain;
		}
		use(left.minus(counted));
		return Powder.NONE;
	}

	Powder inUse() {
		return trees.peekFirst();
	}

	private void use(Powder tree) {
		trees.remove(tree);
		trees.addFirst(tree);
		if (trees.size() > KEEP) trees.removeLast();
	}
}
