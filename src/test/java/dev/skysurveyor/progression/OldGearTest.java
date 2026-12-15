package dev.skysurveyor.progression;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// progression.json older versions wrote: marks, goal + menu reads must come back whole
// 0.30.0-alpha.48 + alpha.70 = nicks own (12-15), item uuids swapped for made up ones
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
			// added since: tiers, only next to a mark or goal
			Set<String> added = new HashSet<>(saved.keySet());
			added.removeAll(old.keySet());
			assertTrue(Set.of("tiers").containsAll(added), added.toString());
			// reading his inventory adds, never drops
			gear.slot(Gear.INVENTORY, null, NOW);
			JsonObject after = gear.toJson();
			for (String key : old.keySet()) {
				if (!key.equals("slots")) assertEquals(old.get(key), after.get(key), key);
			}
			for (String slot : old.getAsJsonObject("slots").keySet()) {
				// the read above
				if (slot.equals(Gear.INVENTORY)) continue;
				assertEquals(old.getAsJsonObject("slots").get(slot), after.getAsJsonObject("slots").get(slot), slot);
			}
			// and the list still builds on it
			assertFalse(Owned.of(Upgrades.defaults(), gear).all(Owned.Place.SHAFT, NOW).isEmpty());
		}));
	}

	// b4 format 2 a ladder started at its old first tier (Upgrade.added): divans helmet was 0, a legendary scatha too
	@Test
	void oldTiersKeepTheirMeaning() {
		String old = "{\"version\":1,\"marks\":{\"divan_helmet\":{\"at\":1,\"tier\":0},\"scatha_pet\":{\"at\":1,\"tier\":-1},\"drill_base\":{\"at\":1,\"tier\":2}},"
				+ "\"goal\":{\"id\":\"scatha_pet\",\"tier\":0,\"set_at\":1,\"saved\":5,\"reached\":false,\"from\":-1}}";
		Gear gear = Gear.fromJson(old);
		Upgrades all = Upgrades.defaults();
		assertEquals("Divan's Helmet", all.get("divan_helmet").tiers().get(gear.mark("divan_helmet").tier()).name());
		assertEquals(-1, gear.mark("scatha_pet").tier());
		assertEquals(2, gear.mark("drill_base").tier());
		assertEquals("Scatha Pet (Legendary)", all.get("scatha_pet").tiers().get(gear.goal().tier()).name());
		assertEquals(-1, gear.goal().from());
		// saved w/ its numbering: not moved twice
		assertEquals(gear.toJson(), Gear.fromJson(gear.toJson().toString()).toJson());
	}
}
