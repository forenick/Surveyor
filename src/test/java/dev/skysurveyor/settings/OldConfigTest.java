package dev.skysurveyor.settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.calc.Layouts;
import dev.skysurveyor.hud.EntryTemplate;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OldConfigTest {
	@TestFactory
	Stream<DynamicTest> oldSettingsLoadAndSurviveSaves() {
		return OldSaves.withFile("config.json").stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			Path tmp = Files.createTempDirectory("old-config");
			Path file = tmp.resolve("config.json");
			Files.copy(dir.resolve("config.json"), file);
			String before = Files.readString(file);
			JsonObject old = JsonParser.parseString(before).getAsJsonObject();

			ConfigFile config = new ConfigFile(tmp);
			config.reloadIfChanged();
			assertEquals(before, Files.readString(file), "loading never rewrites it");
			boolean laid = old.has("journalLayout");
			if (laid) assertEquals(old.getAsJsonObject("journalLayout").getAsJsonArray("sessions").asList().stream().map(e -> e.getAsString()).toList(),
					config.get().journalLayout().sessions(), "own layout kept");
			else assertEquals(JournalLayout.DEFAULTS, config.get().journalLayout(), "old file = default layout");
			OldSaves.assertKept(old.get("money"), new Gson().toJsonTree(config.get().money()), "money",
					Map.of("money", Set.of("flaskPrice", "coldPotionPrice")));
			JsonObject entry = old.has("entryTitle") ? old.getAsJsonObject("entryTitle") : new JsonObject();
			if (entry.has("title")) {
				assertEquals(entry.get("title").getAsString(), config.get().entryTitle().template().title(), "own entry title kept");
				if (entry.has("lines")) assertEquals(entry.getAsJsonArray("lines").asList().stream().map(e -> e.getAsString()).toList(),
						config.get().entryTitle().template().lines(), "own entry lines kept");
			} else {
				assertEquals(EntryTemplate.DEFAULT, config.get().entryTitle().template(), "old file = default entry title");
				assertEquals(EntryTitleSettings.ShowIn.TITLE, config.get().entryTitle().showIn());
			}
			if (old.has("portal") && old.getAsJsonObject("portal").has("labelText"))
				assertEquals(old.getAsJsonObject("portal").get("labelText").getAsString(), config.get().portal().labelText(), "own label kept");

			boolean byDay = !config.get().journal().byDay();
			config.save(ConfigSection.JOURNAL, JournalSettings.DEFAULTS.withByDay(!byDay), JournalSettings.DEFAULTS.withByDay(byDay));
			JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			old.remove("journal");
			OldSaves.assertKept(old, saved, "config", Map.of());

			ConfigFile reloaded = new ConfigFile(tmp);
			reloaded.reloadIfChanged();
			assertEquals(byDay, reloaded.get().journal().byDay(), "by day comes back");
			assertEquals(config.get().money(), reloaded.get().money());

			MoneySettings changed = config.get().money().withGemTier(MoneySettings.GemTier.FINE).withBazaarTax(1.25);
			config.save(ConfigSection.MONEY, config.get().money(), changed);
			JsonObject afterMoney = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			JsonObject expected = saved.deepCopy();
			expected.remove("money");
			JsonObject withoutMoney = afterMoney.deepCopy();
			withoutMoney.remove("money");
			assertEquals(expected, withoutMoney, "only money changes");
			ConfigFile again = new ConfigFile(tmp);
			again.reloadIfChanged();
			assertEquals(changed, again.get().money(), "money comes back");
			assertEquals(byDay, again.get().journal().byDay());

			if (laid) return;
			JsonObject beforeLayout = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			JournalLayout layout = JournalLayout.DEFAULTS.withShafts(List.of("shaft", "coins", "exit"));
			config.save(ConfigSection.JOURNAL_LAYOUT, JournalLayout.DEFAULTS, layout);
			JsonObject withLayout = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			OldSaves.assertKept(beforeLayout, withLayout, "config", Map.of());
			ConfigFile laidOut = new ConfigFile(tmp);
			laidOut.reloadIfChanged();
			assertEquals(layout, laidOut.get().journalLayout(), "layout comes back");
			config.save(ConfigSection.JOURNAL_LAYOUT, layout, JournalLayout.DEFAULTS);
			assertEquals(beforeLayout, JsonParser.parseString(Files.readString(file)).getAsJsonObject(), "reset = the file as it was");
		}));
	}

	@TestFactory
	Stream<DynamicTest> oldFilesOpenOnTheOldRanges() {
		return OldSaves.withFile("config.json").stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			Path tmp = Files.createTempDirectory("old-config-range");
			Path file = tmp.resolve("config.json");
			Files.copy(dir.resolve("config.json"), file);
			JsonObject old = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			ConfigFile config = new ConfigFile(tmp);
			config.reloadIfChanged();
			assertEquals(StatsRange.ALL_TIME, config.get().journal().statsRange(), "stats opened on all-time");
			assertEquals(StatsRange.LAST_5_SESSIONS, config.get().calculator().range(), "calculator on last 5 sessions");

			JournalSettings journal = config.get().journal();
			config.save(ConfigSection.JOURNAL, journal, journal.withStatsRange(StatsRange.LAST_7_DAYS));
			CalculatorSettings calculator = config.get().calculator();
			assertEquals(AverageSpawn.AVERAGE, calculator.averageSpawn());
			config.save(ConfigSection.CALCULATOR, calculator, calculator.withRange(StatsRange.SINCE_PATCH).withAverageSpawn(AverageSpawn.MIDDLE));
			JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			assertEquals("last_7_days", saved.getAsJsonObject("journal").get("statsRange").getAsString());
			assertEquals("since_patch", saved.getAsJsonObject("calculator").get("range").getAsString());
			JsonObject kept = old.deepCopy();
			if (kept.has("journal") && kept.getAsJsonObject("journal").has("statsRange")) kept.getAsJsonObject("journal").addProperty("statsRange", "last_7_days");
			if (kept.has("calculator") && kept.getAsJsonObject("calculator").has("range")) kept.getAsJsonObject("calculator").addProperty("range", "since_patch");
			if (kept.has("calculator") && kept.getAsJsonObject("calculator").has("averageSpawn")) kept.getAsJsonObject("calculator").addProperty("averageSpawn", "middle");
			if (kept.has("calculator") && kept.getAsJsonObject("calculator").has("typed")) {
				JsonObject typed = kept.getAsJsonObject("calculator").getAsJsonObject("typed");
				for (String key : List.copyOf(typed.keySet())) {
					if (Layouts.movedCrystalKey(key) != null) typed.remove(key);
				}
			}
			if (kept.has("calculator") && kept.getAsJsonObject("calculator").has("folded")) {
				JsonArray ids = new JsonArray();
				kept.getAsJsonObject("calculator").getAsJsonArray("folded").forEach(e -> ids.add(FOLDED_IDS.getOrDefault(e.getAsString(), e.getAsString())));
				kept.getAsJsonObject("calculator").add("folded", ids);
			}
			OldSaves.assertKept(kept, saved, "config", Map.of());

			ConfigFile reloaded = new ConfigFile(tmp);
			reloaded.reloadIfChanged();
			assertEquals(StatsRange.LAST_7_DAYS, reloaded.get().journal().statsRange());
			assertEquals(StatsRange.SINCE_PATCH, reloaded.get().calculator().range());
			assertEquals(config.get().journal().byDay(), reloaded.get().journal().byDay());
			assertEquals(calculator.typed(), reloaded.get().calculator().typed(), "typed numbers stay");
			assertEquals(calculator.keyLoot(), reloaded.get().calculator().keyLoot());
			assertEquals(calculator.minedShafts(), reloaded.get().calculator().minedShafts());
			assertEquals(AverageSpawn.MIDDLE, reloaded.get().calculator().averageSpawn());
			assertEquals(calculator.folded(), reloaded.get().calculator().folded(), "folds stay");
			assertEquals(config.get().money(), reloaded.get().money());
		}));
	}

	private static final Map<String, String> FOLDED_IDS = Map.of("How you play", "play", "Your gear", "gear", "Your shafts", "shafts",
			"Efficiency per layout", "layouts", "Route blocks per layout", "routes", "Past shafts", "past");

	@Test
	void foldedTitlesComeBackAsIds() throws Exception {
		Path tmp = Files.createTempDirectory("old-config-folded");
		Path file = tmp.resolve("config.json");
		Files.copy(OldSaves.ROOT.resolve("0.28.0-alpha.50/config.json"), file);
		String before = Files.readString(file);
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		assertEquals(before, Files.readString(file), "loading never rewrites it");
		CalculatorSettings calculator = config.get().calculator();
		assertEquals(List.of("play", "shafts", "routes", "past"), calculator.folded());
		assertTrue(calculator.isFolded("routes"));
		assertFalse(calculator.isFolded("gear"));
		assertFalse(calculator.isFolded("layouts"));
		assertEquals(Map.of("setup", 35.0, "back_mined", 20.0), calculator.typed());

		config.save(ConfigSection.CALCULATOR, calculator, calculator.withFolded("past", false));
		JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		assertEquals("[\"play\",\"shafts\",\"routes\"]", saved.getAsJsonObject("calculator").get("folded").toString());
		JsonObject kept = JsonParser.parseString(before).getAsJsonObject();
		kept.getAsJsonObject("calculator").remove("folded");
		OldSaves.assertKept(kept, saved, "config", Map.of());
		ConfigFile reloaded = new ConfigFile(tmp);
		reloaded.reloadIfChanged();
		assertEquals(List.of("play", "shafts", "routes"), reloaded.get().calculator().folded());
		assertEquals(calculator.typed(), reloaded.get().calculator().typed());
		assertEquals(config.get().money(), reloaded.get().money());
	}
}
