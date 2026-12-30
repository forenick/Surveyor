package dev.skysurveyor.performance;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// which armour stands are Base Camp's decoration: invisible, without a name or armor, and they never moved
// corpses, name lines, pets and mobs are stands too, so with any doubt it isn't decoration
final class FarStands {
	// Base Camp with every prop in it, the Great Glacite Lake starts behind it
	private static final int[] FROM = {-60, 100, 150};
	private static final int[] TO = {60, 140, 260};

	record Stand(int id, double x, double y, double z, boolean invisible, boolean named, boolean armored) {
		private boolean plain() {
			return invisible && !named && !armored && in(0, x) && in(1, y) && in(2, z);
		}

		private static boolean in(int axis, double at) {
			return at >= FROM[axis] && at <= TO[axis];
		}

		private boolean at(Stand other) {
			return x == other.x && y == other.y && z == other.z;
		}
	}

	private final Map<Integer, Stand> first = new HashMap<>();
	private final Set<Integer> moved = new HashSet<>();
	private Set<Integer> props = Set.of();

	// a stand counts from the second time it's seen, a pet that just came in hasn't moved yet either
	void onScan(List<Stand> stands) {
		Set<Integer> found = new HashSet<>();
		Set<Integer> here = new HashSet<>();
		for (Stand stand : stands) {
			here.add(stand.id());
			Stand before = first.putIfAbsent(stand.id(), stand);
			if (before == null) continue;
			if (!stand.at(before)) moved.add(stand.id());
			if (stand.plain() && !moved.contains(stand.id())) found.add(stand.id());
		}
		first.keySet().retainAll(here);
		moved.retainAll(here);
		props = found;
	}

	// asked with the stand as it is now, one that moved or put something on since the last scan is drawn at once
	boolean isProp(Stand now) {
		if (!props.contains(now.id())) return false;
		if (!now.at(first.get(now.id()))) moved.add(now.id());
		return now.plain() && !moved.contains(now.id());
	}

	// stand ids start over on every server
	void clear() {
		first.clear();
		moved.clear();
		props = Set.of();
	}
}
