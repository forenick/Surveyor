package dev.skysurveyor.settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.journal.PersonalBests.Def;
import dev.skysurveyor.journal.StatsRange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigRepairTest {
	@Test
	void outOfRangeValuesLoadRepairedAndWriteNothing(@TempDir Path tmp) throws Exception {
		Path file = tmp.resolve("config.json");
		String text = """
				{
				  "mining": {"swapDrillCold": 500, "cooldownSeconds": 0, "countdownSeconds": 7, "pityAlert": false},
				  "money": {"bazaarTax": -3.0, "vanguardMinutes": 99, "gemTier": "fine"},
				  "summary": {"seconds": 100, "show": "chat"},
				  "entryTitle": {"seconds": 0, "verdict": false},
				  "looks": {"opacity": 5, "moves": false},
				  "portal": {"lineWidth": 9, "lineColor": "red", "boxColor": "#55ffff", "beamHeight": 500, "box": false},
				  "waypoints": {"color": "purple", "corpseColor": "#abcdef"},
				  "skills": {"miningTotal": -1, "miningXp": 5},
				  "titles": {"texts": {"pity.title": null, "pity.line": "soon"}}
				}""";
		Files.writeString(file, text);
		long written = Files.getLastModifiedTime(file).toMillis();
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		Settings loaded = config.get();

		assertEquals(50, loaded.mining().swapDrillCold());
		assertEquals(30, loaded.mining().cooldownSeconds());
		assertEquals(5, loaded.mining().countdownSeconds());
		assertFalse(loaded.mining().isPityAlert());
		assertEquals(1.125, loaded.money().bazaarTax());
		assertEquals(10, loaded.money().vanguardMinutes());
		assertEquals(MoneySettings.GemTier.FINE, loaded.money().gemTier());
		assertEquals(5.0, loaded.summary().seconds());
		assertEquals(SummarySettings.Show.CHAT, loaded.summary().show());
		assertEquals(5.0, loaded.entryTitle().seconds());
		assertFalse(loaded.entryTitle().isVerdict());
		assertEquals(LooksSettings.MIN_OPACITY, loaded.looks().opacity());
		assertFalse(loaded.looks().moves());
		assertEquals(PortalSettings.MAX_WIDTH, loaded.portal().lineWidth());
		assertEquals("#D955FFFF", loaded.portal().lineColor());
		assertEquals("#55FFFF", loaded.portal().boxColor());
		assertEquals(PortalSettings.MAX_BEAM, loaded.portal().beamHeight());
		assertFalse(loaded.portal().box());
		assertEquals("#FF55FF", loaded.waypoints().color());
		assertEquals("#abcdef", loaded.waypoints().corpseColor());
		assertNull(loaded.skills().miningTotal());
		assertEquals(5L, loaded.skills().miningXp());
		assertEquals(Map.of("pity.line", "soon"), loaded.titles().texts());

		assertTrue(config.readCleanly());
		assertEquals(text, Files.readString(file));
		assertEquals(written, Files.getLastModifiedTime(file).toMillis());
	}

	@Test
	void lenientSectionsSkipWrongTypesKeyByKey(@TempDir Path tmp) throws Exception {
		Path file = tmp.resolve("config.json");
		String text = """
				{
				  "journal": {"byDay": "true", "pauseSeconds": 5.5, "pauseAtSpawn": false, "statsRange": 7, "spawnChart": []},
				  "personalBests": {"list": [5, {"stat": 7}, {"stat": "session_rate", "best": 4, "name": "Rate"}]},
				  "calculator": {"typed": {"setup": "35", "back_mined": 20}, "keyLoot": 5, "folded": ["play", 7], "spawnGem": 3, "range": []},
				  "journalLayout": {"shafts": 5, "card": ["coins", 7, "eff"]}
				}""";
		Files.writeString(file, text);
		long written = Files.getLastModifiedTime(file).toMillis();
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		Settings loaded = config.get();

		assertTrue(loaded.journal().byDay());
		assertEquals(JournalSettings.DEFAULTS.pauseSeconds(), loaded.journal().pauseSeconds());
		assertFalse(loaded.journal().pauseAtSpawn());
		assertEquals(StatsRange.ALL_TIME, loaded.journal().statsRange());
		assertEquals(JournalSettings.DEFAULTS.spawnChart(), loaded.journal().spawnChart());
		assertEquals(List.of(new Def("session_rate", null, null, "Rate")), loaded.personalBests().list());
		assertEquals(Map.of("back_mined", 20.0), loaded.calculator().typed());
		assertEquals(CalculatorSettings.DEFAULTS.keyLoot(), loaded.calculator().keyLoot());
		assertEquals(List.of("play"), loaded.calculator().folded());
		assertNull(loaded.calculator().spawnGem());
		assertEquals(CalculatorSettings.DEFAULTS.range(), loaded.calculator().range());
		assertNull(loaded.journalLayout().shafts());
		assertEquals(List.of("coins", "eff"), loaded.journalLayout().card());

		assertTrue(config.readCleanly());
		assertEquals(text, Files.readString(file));
		assertEquals(written, Files.getLastModifiedTime(file).toMillis());
	}

	private record Nested(JournalLayout layout, JournalSettings journal) {
	}

	@Test
	void lenientSectionsAreWrittenLikeAnyRecord() {
		Gson plain = new GsonBuilder().setPrettyPrinting().create();
		JournalLayout layout = JournalLayout.DEFAULTS.withCard(List.of("coins", "eff"));
		JournalSettings journal = JournalSettings.DEFAULTS.withByDay(true).withStatsRange(StatsRange.SINCE_PATCH);
		CalculatorSettings calculator = CalculatorSettings.DEFAULTS.withTyped("setup", 35.0).withFolded("play", true);
		PersonalBestSettings bests = PersonalBestSettings.DEFAULTS.withList(List.of(new Def("session_rate", null, Def.LOWEST, "Rate")));
		for (Object value : List.of(layout, journal, calculator, bests, PersonalBestSettings.DEFAULTS, new Nested(layout, journal)))
			assertEquals(plain.toJson(value), ConfigFile.GSON.toJson(value));
	}
}
