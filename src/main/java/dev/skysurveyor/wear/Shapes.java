package dev.skysurveyor.wear;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Resources;

final class Shapes {
	private final Map<Wearable, Shape> shapes = new ConcurrentHashMap<>();

	void load() {
		for (Wearable wearable : Wearable.values()) {
			// one broken file doesn't take the others along
			Guard.run("shape " + wearable.id, () -> shapes.put(wearable, read(wearable)));
		}
	}

	static Shape read(Wearable wearable) {
		return Shape.parse(String.join("\n", Resources.lines("/assets/skysurveyor/cosmetic/" + wearable.id + ".json")));
	}

	// null until it's read
	Shape get(Wearable wearable) {
		return wearable == null ? null : shapes.get(wearable);
	}
}
