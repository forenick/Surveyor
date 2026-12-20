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
			Set<String> added = new HashSet<>(saved.keySet());
			added.removeAll(old.keySet());
			assertTrue(Set.of("tiers", "synced").containsAll(added), added.toString());
			assertTrue(gear.synced());
			gear.slot(Gear.INVENTORY, null, NOW);
			JsonObject after = gear.toJson();
			for (String key : old.keySet()) {
				if (!key.equals("slots")) assertEquals(old.get(key), after.get(key), key);
			}
			for (String slot : old.getAsJsonObject("slots").keySet()) {
				if (slot.equals(Gear.INVENTORY)) continue;
				assertEquals(old.getAsJsonObject("slots").get(slot), after.getAsJsonObject("slots").get(slot), slot);
			}
			assertFalse(Owned.of(Upgrades.defaults(), gear).all(Owned.Place.SHAFT, NOW).isEmpty());
		}));
	}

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
		assertEquals(gear.toJson(), Gear.fromJson(gear.toJson().toString()).toJson());
	}

	@Test
	void aFormat2RelicStaysARelic() {
		String old = "{\"version\":1,\"tiers\":2,\"marks\":{\"relic_of_power\":{\"at\":1,\"tier\":0},\"divan_helmet\":{\"at\":1,\"tier\":3}},"
				+ "\"goal\":{\"id\":\"relic_of_power\",\"tier\":0,\"set_at\":1,\"saved\":5,\"reached\":false,\"from\":-1}}";
		Gear gear = Gear.fromJson(old);
		Upgrades all = Upgrades.defaults();
		assertEquals("Relic of Power", all.get("relic_of_power").tiers().get(gear.mark("relic_of_power").tier()).name());
		assertEquals("Relic of Power", all.get("relic_of_power").tiers().get(gear.goal().tier()).name());
		assertEquals("Divan's Helmet", all.get("divan_helmet").tiers().get(gear.mark("divan_helmet").tier()).name());
		assertEquals(gear.toJson(), Gear.fromJson(gear.toJson().toString()).toJson());
		assertEquals(3, Gear.fromJson(old.replace("\"tiers\":2,", "")).mark("relic_of_power").tier());
	}
}
