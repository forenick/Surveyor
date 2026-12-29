package dev.skysurveyor.settings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.Layouts;
import dev.skysurveyor.calc.LeftOut;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.journal.StatsRange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalculatorSettingsTest {
	@Test
	void numbersTypedBeforeTheFiestaStatesStay() {
		JsonObject config = JsonParser.parseString(OldSaves.read(OldSaves.ROOT.resolve("0.27.0-alpha.2/config.json"))).getAsJsonObject();
		CalculatorSettings settings = CalculatorSettings.read(config.get("calculator"));
		assertEquals(Map.of("spawn", 100.0, "not_mining", 20.0, "setup", 40.0), settings.typed());
		assertEquals(CalculatorSettings.KeyLoot.WIKI, settings.keyLoot());
	}

	@Test
	void aFileFromBeforeMinedShaftsGetsTheDefault() {
		JsonObject config = JsonParser.parseString(OldSaves.read(OldSaves.ROOT.resolve("0.27.0-alpha.22/config.json"))).getAsJsonObject();
		CalculatorSettings settings = CalculatorSettings.read(config.get("calculator"));
		assertEquals(CalculatorSettings.MinedShafts.NEWEST_5, settings.minedShafts());
		assertEquals(92.0, settings.typed().get("spawn"));
		assertEquals(20.0, settings.typed().get("back_mined"));
		assertEquals(0.66, settings.typed().get("efficiency_CRYS_9"));
		assertEquals(7, settings.typed().size());
	}

	@Test
	void spawnGemSavesAndLoads() {
		JsonObject config = JsonParser.parseString(OldSaves.read(OldSaves.ROOT.resolve("0.28.0-alpha.14/config.json"))).getAsJsonObject();
		assertNull(CalculatorSettings.read(config.get("calculator")).spawnGem());
		assertFalse(ConfigFile.GSON.toJsonTree(CalculatorSettings.DEFAULTS).getAsJsonObject().has("spawnGem"));
		CalculatorSettings jade = CalculatorSettings.DEFAULTS.withSpawnGem("JADE");
		JsonObject json = ConfigFile.GSON.toJsonTree(jade).getAsJsonObject();
		assertEquals("JADE", json.get("spawnGem").getAsString());
		assertEquals(jade, CalculatorSettings.read(json));
		assertNull(jade.withTyped("spawn", 90.0).reset().spawnGem(), "reset all drops the pick");
	}

	@Test
	void foldsSaveAndOldFilesOpenEverything() {
		JsonObject config = JsonParser.parseString(OldSaves.read(OldSaves.ROOT.resolve("0.28.0-alpha.39/config.json"))).getAsJsonObject();
		CalculatorSettings old = CalculatorSettings.read(config.get("calculator"));
		assertNull(old.folded());
		assertFalse(old.isFolded("play"));
		assertFalse(ConfigFile.GSON.toJsonTree(old).getAsJsonObject().has("folded"), "nothing folded = no key");
		CalculatorSettings folded = old.withFolded("routes", true);
		JsonObject json = ConfigFile.GSON.toJsonTree(folded).getAsJsonObject();
		assertEquals("routes", json.getAsJsonArray("folded").get(0).getAsString());
		assertEquals(folded, CalculatorSettings.read(json));
		assertEquals(folded.folded(), folded.withTyped("spawn", 90.0).reset().folded(), "reset all keeps folds");
		assertFalse(ConfigFile.GSON.toJsonTree(folded.withFolded("routes", false)).getAsJsonObject().has("folded"));
	}

	@Test
	void foldedTitlesComeBackAsIds() {
		JsonObject json = JsonParser.parseString("{\"folded\": [\"How you play\", \"Your gear\", \"Your shafts\", \"Efficiency per layout\","
				+ " \"Route blocks per layout\", \"Past shafts\", \"Later panel\", 3, null, [], \"past\", \"gear\"]}").getAsJsonObject();
		CalculatorSettings read = CalculatorSettings.read(json);
		assertEquals(List.of("play", "gear", "shafts", "layouts", "routes", "past", "Later panel"), read.folded());
		for (String id : List.of("play", "gear", "shafts")) assertTrue(read.isFolded(id), id);
		assertFalse(read.isFolded("Past shafts"));
		JsonObject saved = ConfigFile.GSON.toJsonTree(read.withFolded("past", false)).getAsJsonObject();
		assertEquals("[\"play\",\"gear\",\"shafts\",\"layouts\",\"routes\",\"Later panel\"]", saved.get("folded").toString());
	}

	@Test
	void resetAllKeepsYellowUpTo() {
		CalculatorSettings typed = CalculatorSettings.DEFAULTS.withTyped("close_call", 800_000.0).withTyped("spawn", 90.0);
		assertEquals(Map.of("close_call", 800_000.0), typed.reset().typed());
		assertEquals(500_000.0, CalculatorSettings.DEFAULTS.typedOr(NumberId.CLOSE_CALL, 500_000));
		assertEquals(Map.of(), typed.withSetting(NumberId.CLOSE_CALL, 500_000, 500_000).reset().typed(), "start = key gone");
	}

	@Test
	void perkLevelsStayThroughResetAll() {
		CalculatorSettings typed = CalculatorSettings.DEFAULTS.withSetting(NumberId.REFINED_MIND, 5, 0).withSetting(NumberId.GLOSSY_FORTUNE, 10, 0)
				.withTyped("spawn", 90.0);
		assertEquals(Map.of("refined_mind", 5.0, "glossy_fortune", 10.0), typed.reset().typed());
		assertEquals(Map.of("glossy_fortune", 10.0), typed.withSetting(NumberId.REFINED_MIND, 0, 0).reset().typed(), "0 = key gone");
		JsonObject json = new JsonObject();
		JsonObject map = new JsonObject();
		map.addProperty("refined_mind", 6);
		map.addProperty("glossy_fortune", 2.5);
		json.add("typed", map);
		assertEquals(Map.of(), CalculatorSettings.read(json).typed());
		map.addProperty("refined_mind", 5);
		map.addProperty("glossy_fortune", 10);
		assertEquals(Map.of("refined_mind", 5.0, "glossy_fortune", 10.0), CalculatorSettings.read(json).typed());
	}

	@Test
	void aTypedLostTicksSurvivesUnread() {
		CalculatorSettings settings = CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"spawn\":92,\"lost_ticks\":2.5}}"));
		assertNull(Fiesta.idOf("lost_ticks"));
		assertEquals(Map.of("spawn", 92.0, "lost_ticks", 2.5), settings.typed());
		JsonObject json = ConfigFile.GSON.toJsonTree(settings.withTyped("spawn", 90.0)).getAsJsonObject();
		assertEquals(2.5, json.getAsJsonObject("typed").get("lost_ticks").getAsDouble());
		assertEquals(Map.of("spawn", 90.0, "lost_ticks", 2.5), CalculatorSettings.read(json).typed());
	}

	@Test
	void minedShaftsSavesAndLoads() {
		CalculatorSettings ten = CalculatorSettings.DEFAULTS.withTyped("spawn", 92.0).withMinedShafts(CalculatorSettings.MinedShafts.NEWEST_10);
		JsonObject json = ConfigFile.GSON.toJsonTree(ten).getAsJsonObject();
		assertEquals("newest_10", json.get("minedShafts").getAsString());
		assertEquals(ten, CalculatorSettings.read(json));
		assertEquals(0, CalculatorSettings.MinedShafts.RANGE.count());
		assertEquals("range", ConfigFile.GSON.toJsonTree(ten.withMinedShafts(CalculatorSettings.MinedShafts.RANGE)).getAsJsonObject().get("minedShafts").getAsString());
		assertEquals(CalculatorSettings.MinedShafts.NEWEST_5,
				CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"spawn\":92},\"minedShafts\":\"newest_500\"}")).minedShafts());
		assertEquals(Map.of("spawn", 92.0), CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"spawn\":92},\"minedShafts\":{\"x\":1}}")).typed());
	}

	@Test
	void fractionalTicksAreOnUntilTurnedOff() {
		JsonObject config = JsonParser.parseString(OldSaves.read(OldSaves.ROOT.resolve("0.30.0-alpha.167/config.json"))).getAsJsonObject();
		CalculatorSettings old = CalculatorSettings.read(config.get("calculator"));
		assertTrue(old.countsFractionalTicks());
		assertFalse(ConfigFile.GSON.toJsonTree(old).getAsJsonObject().has("fractionalTicks"));
		CalculatorSettings off = old.withFractionalTicks(false);
		assertFalse(off.countsFractionalTicks());
		assertFalse(off.reset().countsFractionalTicks());
		JsonObject json = ConfigFile.GSON.toJsonTree(off).getAsJsonObject();
		assertEquals(off, CalculatorSettings.read(json));
		assertEquals(old, off.withFractionalTicks(true));
	}

	@Test
	void averageSpawnSavesAndLoads() {
		JsonObject config = JsonParser.parseString(OldSaves.read(OldSaves.ROOT.resolve("0.30.0-beta.3/config.json"))).getAsJsonObject();
		CalculatorSettings old = CalculatorSettings.read(config.get("calculator"));
		assertEquals(CalculatorSettings.AverageSpawn.AVERAGE, old.averageSpawn());
		CalculatorSettings middle = old.withTyped("spawn", 92.0).withAverageSpawn(CalculatorSettings.AverageSpawn.MIDDLE);
		JsonObject json = ConfigFile.GSON.toJsonTree(middle).getAsJsonObject();
		assertEquals("middle", json.get("averageSpawn").getAsString());
		assertEquals(middle, CalculatorSettings.read(json));
		assertEquals(CalculatorSettings.AverageSpawn.MIDDLE, middle.reset().withFolded("gear", true).withRange(middle.range()).averageSpawn());
		json.addProperty("averageSpawn", "mode");
		assertEquals(CalculatorSettings.AverageSpawn.AVERAGE, CalculatorSettings.read(json).averageSpawn());
		assertEquals(Map.of("spawn", 92.0), CalculatorSettings.read(json).typed());
	}

	@Test
	void commonKeyLootSavesAndLoads() {
		CalculatorSettings common = CalculatorSettings.DEFAULTS.withKeyLoot(CalculatorSettings.KeyLoot.COMMON);
		JsonObject json = ConfigFile.GSON.toJsonTree(common).getAsJsonObject();
		assertEquals("common", json.get("keyLoot").getAsString());
		assertEquals(common, CalculatorSettings.read(json));
	}

	@Test
	void openMetalIsOnlySavedWhenOn() {
		CalculatorSettings all = CalculatorSettings.DEFAULTS.withOpenMetal(true);
		JsonObject json = ConfigFile.GSON.toJsonTree(all).getAsJsonObject();
		assertEquals(all, CalculatorSettings.read(json));
		assertTrue(all.reset().opensMetal());
		assertEquals(null, ConfigFile.GSON.toJsonTree(all.withOpenMetal(false)).getAsJsonObject().get("openMetal"));
		json.addProperty("openMetal", "yes");
		assertEquals(false, CalculatorSettings.read(json).opensMetal());
	}

	@Test
	void keysPerFiestaState() {
		CalculatorSettings settings = CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"gems_per_block\":110,"
				+ "\"gems_per_block_cole\":140,\"other_flask\":-5,\"coins_per_spawn_flask\":2100000,\"ticks_4000\":0,\"some_later_key\":3}}"));
		assertEquals(Map.of("gems_per_block", 110.0, "gems_per_block_cole", 140.0, "coins_per_spawn_flask", 2_100_000.0, "some_later_key", 3.0),
				settings.typed());
		assertEquals("gems_per_block", Fiesta.typedKey(NumberId.GEMS_PER_BLOCK, Fiesta.State.NONE));
		assertEquals(NumberId.OTHER, Fiesta.idOf("other_flask"));
		assertEquals(null, Fiesta.idOf("efficiency_cole"));
	}

	@Test
	void efficiencyPerLayout() {
		CalculatorSettings settings = CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"efficiency\":0.6,"
				+ "\"efficiency_PERI_2\":0.66,\"efficiency_JASP_C\":1.4,\"efficiency_ONYX_C\":-0.1}}"));
		assertEquals(Map.of("efficiency", 0.6, "efficiency_PERI_2", 0.66), settings.typed());
		assertEquals("efficiency_PERI_2", Layouts.typedKey(dev.skysurveyor.calc.GameData.defaults().layout("PERI_2")));
		assertEquals("efficiency_CRYS_9", Layouts.typedKey(dev.skysurveyor.calc.GameData.defaults().layout("PERI_C")));
		assertEquals("CRYS_9", Layouts.layoutOf("efficiency_CRYS_9"));
		assertEquals("PERI_2", Layouts.layoutOf("efficiency_PERI_2"));
		assertEquals(null, Layouts.layoutOf("efficiency"));
		assertEquals(null, Layouts.layoutOf("efficiency_cole"));
		assertEquals(null, Layouts.layoutOf("setup_PERI_2"));
	}

	@Test
	void oldCrystalKeysMoveToTheirGroup() {
		assertEquals(Map.of("efficiency_CRYS_9", 0.9), CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"efficiency_PERI_C\":0.9}}")).typed());
		assertEquals(Map.of("efficiency_CRYS_9", 0.7),
				CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"efficiency_PERI_C\":0.9,\"efficiency_CRYS_9\":0.7}}")).typed());
		assertEquals(Map.of("efficiency_CRYS_9", 0.7),
				CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"efficiency_CRYS_9\":0.7,\"efficiency_PERI_C\":0.9}}")).typed());
	}

	@Test
	void aBadKeyLootKeepsTheTypedNumbersInOrder() {
		CalculatorSettings settings = CalculatorSettings.read(JsonParser.parseString("{\"typed\":{\"spawn\":100,\"setup\":70,"
				+ "\"efficiency\":0.6,\"freeze\":700},\"keyLoot\":{\"x\":1}}"));
		assertEquals(CalculatorSettings.KeyLoot.WIKI, settings.keyLoot());
		assertEquals(java.util.List.of("spawn", "setup", "efficiency", "freeze"), java.util.List.copyOf(settings.typed().keySet()));
	}

	@Test
	void yellowUpToInCoinsStaysCoins() {
		Setting.Number box = (Setting.Number) SettingsList.CATEGORIES.stream().flatMap(c -> c.sections().stream()).flatMap(x -> x.settings().stream())
				.filter(x -> x.name().equals("Yellow up to")).findFirst().orElseThrow();
		assertEquals("5%", box.defaultText());
		for (double coins : new double[] {1, 50, 99.5, 100, 500_000, 1_234_567}) {
			CalculatorSettings old = CalculatorSettings.DEFAULTS.withTyped("close_call", coins);
			assertEquals(coins, old.typedOr(NumberId.CLOSE_CALL, 0.05));
			assertEquals(coins, box.parse(box.show(coins)), "the box cant round it");
		}
		assertEquals(0.07, box.parse(box.show(0.07)), 1e-12);
		assertEquals("7%", box.show(0.07));
		assertNull(box.parse("lots"));
	}

	@Test
	void leftOutSavesLastAndComesBack(@TempDir Path tmp) throws IOException {
		Path file = tmp.resolve("config.json");
		Files.copy(OldSaves.ROOT.resolve("0.30.0-alpha.117/config.json"), file);
		JsonObject before = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		CalculatorSettings had = config.get().calculator();
		assertEquals(Map.of("spawn", 92.0, "close_call", 0.07), had.typed());
		assertNull(had.leftOut());
		assertEquals(before.get("calculator"), ConfigFile.GSON.toJsonTree(had), "nothing left out = no key");

		LeftOut leftOut = new LeftOut(List.of(1765500000000L), List.of(1765500123456L, 1765500999999L));
		config.save(ConfigSection.CALCULATOR, had, had.withLeftOut(leftOut));
		JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		JsonObject calculator = saved.getAsJsonObject("calculator");
		assertEquals("leftOut", List.copyOf(calculator.keySet()).getLast());
		assertEquals("{\"sessions\":[1765500000000],\"shafts\":[1765500123456,1765500999999]}", calculator.remove("leftOut").toString());
		assertEquals(before, saved, "only the new field");

		ConfigFile again = new ConfigFile(tmp);
		again.reloadIfChanged();
		assertEquals(leftOut, again.get().calculator().leftOut());
		assertEquals(had, again.get().calculator().withLeftOut(LeftOut.NONE));
		assertNull(again.get().calculator().reset().leftOut(), "reset all puts it back");
		assertEquals(leftOut, again.get().calculator().withTyped("spawn", 90.0).withFolded("play", false).withRange(StatsRange.ALL_TIME).leftOut());
	}

	@Test
	void aBrokenLeftOutKeepsTheRest() {
		for (String bad : List.of("5", "[]", "{\"sessions\": 4}", "{\"shafts\": [\"x\", null, {}]}")) {
			CalculatorSettings read = CalculatorSettings.read(JsonParser.parseString("{\"typed\": {\"spawn\": 90}, \"leftOut\": " + bad + "}"));
			assertEquals(90.0, read.typed().get("spawn"));
			assertNull(read.leftOut(), bad);
		}
	}
}
