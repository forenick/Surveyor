package dev.skysurveyor.effects;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OldEffectsTest {
	private static final String FILE = "effects.json";

	@TestFactory
	Stream<DynamicTest> oldTimersAllComeBack() {
		return OldSaves.withFile(FILE).stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			JsonObject left = JsonParser.parseString(OldSaves.read(dir.resolve(FILE))).getAsJsonObject().getAsJsonObject("left");
			Map<String, Long> saved = new LinkedHashMap<>();
			left.entrySet().forEach(e -> saved.put(e.getKey(), e.getValue().getAsLong()));
			EffectTimers timers = new EffectTimers(new EffectText(TextPatterns.defaults()));
			timers.restore(saved);
			assertEquals(saved, timers.saved());
		}));
	}
}
