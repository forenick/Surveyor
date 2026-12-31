package dev.skysurveyor.coleweight;

import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.skills.Powder;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WeightsTest {
	private static final Weights WEIGHTS = new Weights(Map.of());

	private static JournalEntry shaft(String json) {
		return new Gson().fromJson("{\"loots\":[]," + json + "}", JournalEntry.class);
	}

	private static JournalEntry looted(String items) {
		return new Gson().fromJson("{\"loots\":[{\"type\":\"Lapis\",\"items\":[" + items + "]}]}", JournalEntry.class);
	}

	private static MiningEntry mined(String item, long count) {
		return new MiningEntry(1, 1, 1, Map.of(item, count), false, null);
	}

	@Test
	void oneOfEachPart() {
		assertEquals(1, WEIGHTS.xp(2_400_000), 1e-9);
		assertEquals(1, WEIGHTS.outside(mined("Rough Jade Gemstone", 1_450_000)), 1e-9);
		assertEquals(1, WEIGHTS.outside(mined("Flawed Jade Gemstone", 18_125)), 1e-9);
		assertEquals(1, WEIGHTS.outside(mined("Glacite", 80_000)), 1e-9);
		assertEquals(1, WEIGHTS.outside(mined("Enchanted Glacite", 500)), 1e-9);
		assertEquals(576 / 2e6, WEIGHTS.outside(mined("Enchanted Hard Stone", 1)), 1e-9);
		assertEquals(1, WEIGHTS.outside(mined("Lapis Lazuli", 1_000_000)), 1e-9);
		assertEquals(1, WEIGHTS.outside(mined("Copper Ingot", 850_000)), 1e-9);
		assertEquals(1, WEIGHTS.outside(mined("Nether Quartz", 600_000)), 1e-9);
	}

	@Test
	void powder() {
		assertEquals(6, WEIGHTS.powder(new Powder(700_000, 1_400_000, 2_100_000)), 1e-9);
	}

	@Test
	void whatHasNoCostCountsForNothing() {
		assertEquals(0, WEIGHTS.outside(mined("Titanium", 100_000)));
		assertEquals(0, WEIGHTS.outside(mined("Enchanted Copper Ingot", 10)), "the Sacks message has its Copper Ingots too");
		assertEquals(0, WEIGHTS.outside(mined("Concentrated Stone", 10)), "made in the sack, its Enchanted Hard Stone stays counted");
	}

	@Test
	void aShaft() {
		assertEquals(1 + 0.5, WEIGHTS.shaft(shaft("\"gems\":{\"gem\":\"Jade\",\"rough\":1449920,\"tailFlawed\":1},\"exitPowder\":350000")), 1e-9);
		assertEquals(160 / 67_000.0, WEIGHTS.shaft(shaft("\"metal\":{\"metal\":\"Tungsten\",\"enchanted\":1}")), 1e-9);
		assertEquals(0.5, WEIGHTS.shaft(shaft("\"otherDrops\":{\"Hard Stone\":1000000}")), 1e-9);
		assertEquals(0, WEIGHTS.shaft(shaft("\"exitPowder\":0")), "an old shaft without gems, metal or drops");
	}

	@Test
	void gemsOfAnotherColourInAShaft() {
		assertEquals((320 + 40 * 80 + 2 * 6_400) / 1.45e6,
				WEIGHTS.shaft(shaft("\"otherDrops\":{\"Rough Sapphire Gemstone\":320,\"Flawed Amber Gemstone\":40,\"Fine Peridot Gemstone\":2}")), 1e-9);
	}

	@Test
	void corpseLoot() {
		assertEquals((60 * 80 + 8 * 6_400 + 512_000) / 1.45e6, WEIGHTS.shaft(looted("""
				{"item":"Flawed Citrine Gemstone","count":60},{"item":"Fine Onyx Gemstone","count":8},{"item":"Flawless Peridot Gemstone","count":1}""")), 1e-9);
		assertEquals(2 * 160 / 65_000.0 + 3 * 160 / 67_000.0, WEIGHTS.shaft(looted("""
				{"item":"Enchanted Umber","count":2},{"item":"Enchanted Tungsten","count":3}""")), 1e-9);
		assertEquals(0, WEIGHTS.shaft(looted("""
				{"item":"Refined Tungsten","count":1},{"item":"Glacite Jewel","count":2},{"item":"Umber Key","count":1}""")));
	}

	@Test
	void aSession() {
		assertEquals(2, WEIGHTS.session(List.of(shaft("\"exitPowder\":700000")), List.of(mined("Umber", 65_000))), 1e-9);
		assertEquals(0, WEIGHTS.session(List.of(), List.of()));
	}

	@Test
	void sinceTheListLastChanged() {
		List<JournalEntry> shafts = List.of(shaft("\"enteredAt\":1000,\"durationMillis\":400,\"exitPowder\":700000"));
		List<MiningEntry> outside = List.of(mined("Umber", 65_000));
		assertEquals(2, WEIGHTS.since(1, shafts, outside), 1e-9);
		assertEquals(1, WEIGHTS.since(2, shafts, outside), 1e-9);
		assertEquals(0.25, WEIGHTS.since(1300, shafts, outside), 1e-9, "the list came in with a quarter of the shaft to go");
		assertEquals(0, WEIGHTS.since(1400, shafts, outside));
	}

	@Test
	void newerCosts() {
		Weights newer = new Weights(Map.of("Gemstone", 2_900_000.0, "Glacite", 160_000.0));
		assertEquals(0.5, newer.outside(mined("Rough Jade Gemstone", 1_450_000)), 1e-9);
		assertEquals(0.5, newer.outside(mined("Enchanted Glacite", 500)), 1e-9);
		assertEquals(1, newer.xp(2_400_000), 1e-9);
		assertEquals(1, new Weights(Map.of("Titanium", 1_000.0)).outside(mined("Titanium", 1_000)), 1e-9, "a new collection");
	}
}
