package dev.skysurveyor.progression;

import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

// progression.json older versions wrote: marks, goal + menu reads must come back whole
// 0.30.0-alpha.48 = nicks own (12-15), item uuids swapped for made up ones
class OldGearTest {
	private static final long NOW = 1_800_000_000_000L;

	@TestFactory
	Stream<DynamicTest> oldGearLoadsAndSavesWhole() {
		return OldSaves.withFile("progression.json").stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			String raw = OldSaves.read(dir.resolve("progression.json"));
			JsonObject old = JsonParser.parseString(raw).getAsJsonObject();
			Gear gear = Gear.fromJson(raw);
			JsonObject saved = gear.toJson();
			for (String key : old.keySet()) assertEquals(old.get(key), saved.get(key), key);
			assertEquals(old.keySet(), saved.keySet());
			// reading his inventory adds, never drops
			gear.slot(Gear.INVENTORY, null, NOW);
			JsonObject after = gear.toJson();
			for (String key : old.keySet()) {
				if (!key.equals("slots")) assertEquals(old.get(key), after.get(key), key);
			}
			for (String slot : old.getAsJsonObject("slots").keySet()) {
				assertEquals(old.getAsJsonObject("slots").get(slot), after.getAsJsonObject("slots").get(slot), slot);
			}
			// and the list still builds on it
			assertFalse(Owned.of(Upgrades.defaults(), gear).all(Owned.Place.SHAFT, NOW).isEmpty());
		}));
	}
}
