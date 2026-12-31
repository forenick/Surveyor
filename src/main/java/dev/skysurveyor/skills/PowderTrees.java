package dev.skysurveyor.skills;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

// the tab list shows the powder left in the HOTM tree in use, so swapping trees moves it by millions
// left minus all powder counted so far only changes when powder is spent, that's how a tree is recognised
final class PowderTrees {
	// more at once is a tree not seen before or a reset. our own limit, not the game's
	static final long MAX_GAIN = 250_000;
	// our own pick too: a tree for mining and one for spawning, each before and after spending powder
	private static final int KEEP = 4;

	private final Deque<Powder> trees = new ArrayDeque<>();
	private Powder counted = Powder.NONE;

	void loaded(List<PowderGain> lines) {
		for (PowderGain line : lines) {
			counted = counted.plus(line.gained());
			use(line.tree());
		}
	}

	// null = a tree not seen before, so nobody knows what came in
	Powder gain(Powder left) {
		Powder least = null;
		Powder from = null;
		for (Powder tree : trees) {
			Powder gain = left.minus(tree).minus(counted);
			// the least of them: two trees nearly the same would else count the difference on every swap
			if (!gain.isGain(least == null ? MAX_GAIN : least.most())) continue;
			least = gain;
			from = tree;
		}
		use(least == null ? left.minus(counted) : from);
		if (least != null) counted = counted.plus(least);
		return least;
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
