package dev.skysurveyor.detection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.RecordingReplay.Entry;
import dev.skysurveyor.detection.RecordingReplay.EntryRow;
import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.RecordingReplay.LiveCheck;
import dev.skysurveyor.recorder.RecordingFiles;
import dev.skysurveyor.util.Guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class LiveCheckTest {
	// every build reads these, all of them take too long
	private static final int NEWEST = 20;
	private static final String PICKOBULUS = "{\"t\":%d,\"type\":\"chat\",\"legacy\":\"§aYou used your §6Pickobulus §aPickaxe Ability!\"}";

	@Test
	void startsAtTheFirstWorldChange() {
		LiveCheck check = RecordingReplay.liveCheck(records(
				"{\"t\":0,\"type\":\"start\",\"live\":true}",
				PICKOBULUS.formatted(10),
				"{\"t\":10,\"type\":\"live\",\"event\":\"PickaxeAbility[ability=Pickobulus]\"}",
				"{\"t\":100,\"type\":\"world_change\"}",
				"{\"t\":101,\"type\":\"live\",\"event\":\"ShaftLeft[TOPA_1 BYE +0 powder]\"}",
				PICKOBULUS.formatted(500),
				"{\"t\":500,\"type\":\"live\",\"event\":\"PickaxeAbility[ability=Pickobulus]\"}"));
		assertTrue(check.hasLive());
		assertEquals(1, check.live().size());
		assertEquals(-1, check.firstDifference());
	}

	@Test
	void findsTheFirstDifference() {
		LiveCheck check = RecordingReplay.liveCheck(records(
				"{\"t\":0,\"type\":\"start\",\"live\":true}",
				"{\"t\":100,\"type\":\"world_change\"}",
				PICKOBULUS.formatted(500),
				"{\"t\":500,\"type\":\"live\",\"event\":\"PickaxeAbility[ability=Mining Speed Boost]\"}",
				PICKOBULUS.formatted(900)));
		assertEquals(0, check.firstDifference());
	}

	@Test
	void missingLiveEventIsADifference() {
		LiveCheck check = RecordingReplay.liveCheck(records(
				"{\"t\":0,\"type\":\"start\",\"live\":true}",
				"{\"t\":100,\"type\":\"world_change\"}",
				PICKOBULUS.formatted(500)));
		assertEquals(0, check.firstDifference());
	}

	@Test
	void aReloadSwapsThePatternsFromThere() {
		String reworded = "{\"t\":%d,\"type\":\"chat\",\"legacy\":\"§aYou activated §6Pickobulus§a!\"}";
		LiveCheck check = RecordingReplay.liveCheck(records(
				"{\"t\":0,\"type\":\"start\",\"live\":true}",
				"{\"t\":100,\"type\":\"world_change\"}",
				reworded.formatted(300),
				"{\"t\":400,\"type\":\"patterns\",\"patternOverrides\":[\"ability.used ^You activated (?<ability>.+)!$\"]}",
				reworded.formatted(500),
				"{\"t\":500,\"type\":\"live\",\"event\":\"PickaxeAbility[ability=Pickobulus]\"}"));
		assertEquals(-1, check.firstDifference());
		assertEquals(1, check.replayed().size());
	}

	@Test
	void startLineSeedsThePet() {
		String golem = "§r §7[Lvl 100] §6Glacite Golem";
		LiveCheck check = RecordingReplay.liveCheck(records(
				"{\"t\":0,\"type\":\"start\",\"live\":true,\"version\":\"" + RecordingReplay.PET_SINCE
						+ "\",\"pet\":{\"name\":\"Glacite Golem\",\"level\":100,\"rarity\":\"6\",\"line\":\"" + golem + "\"}}",
				"{\"t\":100,\"type\":\"world_change\"}",
				"{\"t\":600,\"type\":\"tablist\",\"lines\":[\"§e§lPet:\",\"" + golem + "\"]}"));
		assertEquals(-1, check.firstDifference());
		assertEquals(0, check.replayed().size());
	}

	@Test
	void betaTwoHasNoPetLines() {
		String tab = "{\"t\":600,\"type\":\"tablist\",\"lines\":[\"§e§lPet:\",\"§r §7[Lvl 100] §6Glacite Golem\"]}";
		String start = "{\"t\":0,\"type\":\"start\",\"live\":true,\"version\":\"%s\"}";
		String world = "{\"t\":100,\"type\":\"world_change\"}";
		assertEquals(-1, RecordingReplay.liveCheck(records(start.formatted("0.30.0-beta.2"), world, tab)).firstDifference());
		assertEquals(0, RecordingReplay.liveCheck(records(start.formatted("0.30.0-beta.3"), world, tab)).firstDifference());
	}

	private static final String RARE_DROP = "{\"t\":%d,\"type\":\"chat\","
			+ "\"legacy\":\"§6§lRARE DROP! §9 Fine Citrine Gemstone §b(§b+103 Magic Find§b)\"}";
	private static final String RARE_DROP_LIVE = "{\"t\":%d,\"type\":\"live\","
			+ "\"event\":\"RareDrop[item=ItemCount[item=Fine Citrine Gemstone, count=1]]\"}";

	@Test
	void olderRecordingsSkipNewerEvents() {
		LiveCheck check = RecordingReplay.liveCheck(records(
				"{\"t\":0,\"type\":\"start\",\"live\":true}",
				"{\"t\":100,\"type\":\"world_change\"}",
				RARE_DROP.formatted(500),
				PICKOBULUS.formatted(600),
				"{\"t\":600,\"type\":\"live\",\"event\":\"PickaxeAbility[ability=Pickobulus]\"}"));
		assertEquals(-1, check.firstDifference());
		assertEquals(1, check.replayed().size());
	}

	@Test
	void newerRecordingsCheckThem() {
		String start = "{\"t\":0,\"type\":\"start\",\"live\":true,\"version\":\"0.25.0-alpha.16\"}";
		LiveCheck missing = RecordingReplay.liveCheck(records(start, "{\"t\":100,\"type\":\"world_change\"}", RARE_DROP.formatted(500)));
		assertEquals(0, missing.firstDifference());
		LiveCheck logged = RecordingReplay.liveCheck(records(start, "{\"t\":100,\"type\":\"world_change\"}", RARE_DROP.formatted(500),
				RARE_DROP_LIVE.formatted(500)));
		assertEquals(-1, logged.firstDifference());
	}

	@Test
	void zonesAreCheckedInLogsThatHaveThem() {
		String world = "{\"t\":100,\"type\":\"world_change\"}";
		String tab = "{\"t\":600,\"type\":\"tablist\",\"lines\":[\"§b§lArea: §7Golemforge\"]}";
		String live = "{\"t\":600,\"type\":\"live\",\"event\":\"ZoneChanged[area=Golemforge, zone=null]\"}";
		String with = "{\"t\":0,\"type\":\"start\",\"live\":true,\"zones\":true}";
		assertEquals(-1, RecordingReplay.liveCheck(records("{\"t\":0,\"type\":\"start\",\"live\":true}", world, tab)).firstDifference());
		assertEquals(0, RecordingReplay.liveCheck(records(with, world, tab)).firstDifference(), "the log says it has them and has none");
		assertEquals(-1, RecordingReplay.liveCheck(records(with, world, tab, live)).firstDifference());
	}

	@Test
	void minecraftVersionIsNoPartOfTheOrder() {
		String start = "{\"t\":0,\"type\":\"start\",\"live\":true,\"version\":\"0.25.0-alpha.100+26.3\"}";
		assertEquals("0.25.0-alpha.100", RecordingReplay.version(records(start)));
		LiveCheck missing = RecordingReplay.liveCheck(records(start, "{\"t\":100,\"type\":\"world_change\"}", RARE_DROP.formatted(500)));
		assertEquals(0, missing.firstDifference());
	}

	@Test
	void versionOrder() {
		assertTrue(RecordingReplay.compareVersions("0.25.0-alpha.16", "0.25.0-alpha.9") > 0);
		assertTrue(RecordingReplay.compareVersions("0.25.0", "0.25.0-alpha.16") > 0);
		assertTrue(RecordingReplay.compareVersions("0.25.0-beta.1", "0.25.0-alpha.16") > 0);
		assertTrue(RecordingReplay.compareVersions("0.24.0", "0.25.0-alpha.16") < 0);
		assertEquals(0, RecordingReplay.compareVersions("0.25.0-alpha.16", "0.25.0-alpha.16"));
	}

	@Test
	void oldRecordingsHaveNoLiveLines() {
		assertFalse(RecordingReplay.liveCheck(records("{\"t\":0,\"type\":\"start\"}", "{\"t\":12,\"type\":\"world_change\"}")).hasLive());
	}

	@Test
	void olderLogsMayHaveLostTheColdOfADeath() {
		String start = "{\"t\":0,\"type\":\"start\",\"live\":true,\"version\":\"%s\"}";
		String left = "ShaftLeft[JASP_1 DEATH +0 powder, corpses [], loots 2, campfires 0, cold %d, pristine {}]";
		for (String version : List.of("0.28.0-alpha.11", "0.30.0-beta.3")) {
			assertEquals(RecordingReplay.comparable(version, left.formatted(0)), RecordingReplay.comparable(version, left.formatted(-99)), version);
		}
		String now = RecordingReplay.LATE_START_SINCE;
		assertEquals(left.formatted(0), RecordingReplay.comparable(now, left.formatted(0)));
		String portal = left.formatted(0).replace("DEATH", "PORTAL");
		assertEquals(portal, RecordingReplay.comparable("0.28.0-alpha.11", portal), "only a death can lose it");
	}

	@Test
	void recordingsMatchLive() throws IOException {
		List<Path> files = logs();
		assumeTrue(!files.isEmpty(), "No recordings");
		int checked = 0;
		int played = 0;
		List<String> wrong = new ArrayList<>();
		for (Path file : files) {
			List<JsonObject> records = RecordingReplay.read(file);
			// a log that is still being written or was cut off by a crash can miss its last live line
			if (records.isEmpty() || !records.getLast().get("type").getAsString().equals("stop")) continue;
			LiveCheck check = RecordingReplay.liveCheck(records);
			if (!check.hasLive()) continue;
			checked++;
			if (!file.startsWith(RecordingReplay.RECORDINGS)) played++;
			String problem = problem(records, check);
			if (problem != null) wrong.add(file.getFileName() + " " + problem + ", run ./gradlew replay --args=\"" + file + "\"");
		}
		// build.gradle prints this line
		System.out.println("game logs compared: " + played);
		assertTrue(wrong.isEmpty(), () -> String.join("\n", wrong));
		assumeTrue(checked > 0, "No recordings with live lines");
	}

	private static String problem(List<JsonObject> records, LiveCheck check) {
		int diff = check.firstDifference();
		if (diff != -1) return "differs at live event " + (diff + 1);
		long errors = Guard.errorCount();
		Feed feed = Feed.of(records).all(records);
		if (Guard.errorCount() != errors) return "threw in the journal run";
		for (EntryRow row : RecordingReplay.entryCheck(records, feed.entries())) {
			if (!row.ok()) return "live entry " + row.live() + " replayed as " + row.replayed();
		}
		return null;
	}

	static List<Path> logs() throws IOException {
		List<Path> files = new ArrayList<>(logsIn(RecordingReplay.RECORDINGS));
		String gameLogs = System.getProperty("skysurveyor.gameLogs");
		if (gameLogs == null) return files;
		List<Path> played = logsIn(Path.of(gameLogs));
		boolean every = Boolean.getBoolean("skysurveyor.everyGameLog");
		files.addAll(every ? played : played.subList(Math.max(0, played.size() - NEWEST), played.size()));
		return files;
	}

	private static List<Path> logsIn(Path folder) throws IOException {
		if (!Files.isDirectory(folder)) return List.of();
		try (Stream<Path> list = Files.list(folder)) {
			return list.filter(RecordingFiles::isRecording).sorted().toList();
		}
	}

	private static final String ENTRY_START = "{\"t\":0,\"type\":\"start\",\"live\":true,\"version\":\"%s\"}";
	private static final String LIVE_ENTRY = "{\"t\":%d,\"type\":\"live_entry\",\"shaft\":\"%s\",\"entered\":%d,\"search\":%d}";

	@Test
	void entriesMatchWithinTolerance() {
		List<JsonObject> records = records(ENTRY_START.formatted("0.28.4-alpha.7"), LIVE_ENTRY.formatted(869_708, "JASP_1", 113_714, 109_293),
				LIVE_ENTRY.formatted(1_900_000, "ONYX_1", 1_000_000, 90_000));
		List<EntryRow> rows = RecordingReplay.checkEntries(records, List.of(entry("JASP_1", 113_712, 107_000L), entry("ONYX_1", 999_998, 90_004L)));
		assertFalse(rows.get(0).spawnChecked());
		assertTrue(rows.get(1).spawnChecked());
		assertTrue(rows.stream().allMatch(EntryRow::ok));
	}

	@Test
	void entryOffByMoreFails() {
		List<JsonObject> records = records(ENTRY_START.formatted("0.28.4-alpha.7"), LIVE_ENTRY.formatted(869_708, "JASP_1", 113_714, 109_293),
				LIVE_ENTRY.formatted(1_900_000, "ONYX_1", 1_000_000, 90_000));
		assertFalse(RecordingReplay.checkEntries(records, List.of(entry("JASP_1", 113_708, 109_293L), entry("ONYX_1", 1_000_000, 90_000L)))
				.get(0).ok());
		assertFalse(RecordingReplay.checkEntries(records, List.of(entry("JASP_1", 113_714, 109_293L), entry("ONYX_1", 1_000_000, 90_006L)))
				.get(1).ok());
		assertFalse(RecordingReplay.checkEntries(records, List.of(entry("JASP_1", 113_714, 109_293L))).get(1).ok());
	}

	@Test
	void olderLogsSkipTheSpawnTime() {
		List<JsonObject> records = records(ENTRY_START.formatted("0.28.0-alpha.22"), LIVE_ENTRY.formatted(10, "JASP_1", 1, 1),
				LIVE_ENTRY.formatted(20, "ONYX_1", 1_000, 90_000));
		EntryRow second = RecordingReplay.checkEntries(records, List.of(entry("JASP_1", 1, 1L), entry("ONYX_1", 1_000, 70_000L))).get(1);
		assertFalse(second.spawnChecked());
		assertTrue(second.ok());
	}

	@Test
	void entryBeforeTheLogIsSkipped() {
		List<JsonObject> records = records(ENTRY_START.formatted("0.30.0-alpha.16"), LIVE_ENTRY.formatted(11_000, "ONYX_2", -105_490, 109_115));
		EntryRow row = RecordingReplay.checkEntries(records, List.of(entry("ONYX_2", 500, null))).getFirst();
		assertTrue(row.beforeLog());
		assertTrue(row.ok());
		assertFalse(RecordingReplay.checkEntries(records(ENTRY_START.formatted("0.30.0-alpha.16"), LIVE_ENTRY.formatted(11_000, "ONYX_2", 400, 109_115)),
				List.of()).getFirst().ok(), "in the log + not replayed still fails");
	}

	@Test
	void perfectionIsCheckedOnceLogsHoldEveryHit() {
		String live = "{\"t\":728823,\"type\":\"live_entry\",\"shaft\":\"AMBE_1\",\"entered\":719768,\"search\":98193,\"perfection\":0.3}";
		Entry oneHitShort = new Entry("AMBE_1", 719_768, 98_193L, 2 / 9.0);
		for (String version : List.of("0.30.0-alpha.121", "0.30.0-beta.3")) {
			List<JsonObject> records = records(ENTRY_START.formatted(version), live);
			assertTrue(RecordingReplay.checkEntries(records, List.of(oneHitShort)).getFirst().ok(), version);
			assertFalse(RecordingReplay.checkEntries(records, List.of(entry("AMBE_1", 719_768, 98_193L))).getFirst().ok(), version);
		}
		for (String version : List.of(RecordingReplay.EVERY_HIT_SINCE, "0.30.0-beta.4", "0.30.0")) {
			List<JsonObject> records = records(ENTRY_START.formatted(version), live);
			assertFalse(RecordingReplay.checkEntries(records, List.of(oneHitShort)).getFirst().ok(), version);
			assertTrue(RecordingReplay.checkEntries(records, List.of(new Entry("AMBE_1", 719_768, 98_193L, 0.3))).getFirst().ok(), version);
		}
	}

	private static Entry entry(String shaft, long entered, Long search) {
		return new Entry(shaft, entered, search, null);
	}

	private static List<JsonObject> records(String... lines) {
		return Stream.of(lines).map(line -> JsonParser.parseString(line).getAsJsonObject()).toList();
	}

	@Test
	void olderLogsMayHaveTimedALateStart() {
		String first = LIVE_ENTRY.formatted(10, "JASP_1", 1, 1);
		String late = LIVE_ENTRY.formatted(20, "ONYX_1", 1_000, 12_000);
		for (String version : List.of("0.30.0-alpha.175", "0.30.0-beta.5", RecordingReplay.LATE_START_SINCE)) {
			List<JsonObject> records = records(ENTRY_START.formatted(version), first, late);
			EntryRow row = RecordingReplay.checkEntries(records, List.of(entry("JASP_1", 1, 1L), entry("ONYX_1", 1_000, null))).get(1);
			assertEquals(!version.equals(RecordingReplay.LATE_START_SINCE), row.ok(), version);
		}
	}
}
