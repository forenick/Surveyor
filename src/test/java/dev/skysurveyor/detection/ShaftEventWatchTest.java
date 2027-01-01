package dev.skysurveyor.detection;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.recorder.RecordingFiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ShaftEventWatchTest {
	private static final String FREEZING = "§f                  §b§lFORTUNATE FREEZING STARTED!";
	private static final String POWDER = "§f                          §b§l2X POWDER STARTED!";
	private static final String RAID = "§f                        §c§lGOBLIN RAID STARTED!";
	private static final Shaft SHAFT = new Shaft(0);
	private final ShaftEventWatch watch = new ShaftEventWatch(TextPatterns.defaults());

	@Test
	void bannerRightAfterTheWorldChange() {
		watch.onWorldChange(3_038_237);
		watch.onChat(FREEZING, 3_039_245);
		assertNull(watch.current(), "not in the shaft yet");
		watch.onEvent(new ShaftEvent.ShaftEntered(SHAFT));
		assertEquals("Fortunate Freezing", watch.current());
		watch.onEvent(new ShaftEvent.ShaftLeft(SHAFT));
		assertNull(watch.current(), "gone after leaving");
	}

	@Test
	void minesEventsArentTheShafts() {
		watch.onWorldChange(0);
		watch.onChat(RAID, 32_477);
		watch.onWorldChange(118_000);
		watch.onEvent(new ShaftEvent.ShaftEntered(SHAFT));
		assertNull(watch.current());
		watch.onEvent(new ShaftEvent.ShaftLeft(SHAFT));
		watch.onWorldChange(200_000);
		watch.onChat(POWDER, 209_492);
		watch.onEvent(new ShaftEvent.ShaftEntered(SHAFT));
		assertNull(watch.current(), "9.5 s after is too late");
	}

	@Test
	void insideCountsToo() {
		watch.onWorldChange(0);
		watch.onEvent(new ShaftEvent.ShaftEntered(SHAFT));
		watch.onChat(POWDER, 60_000);
		assertEquals("2x Powder", watch.current());
		watch.onChat("§7You have 2X POWDER STARTED! in a sentence", 61_000);
		assertEquals("2x Powder", watch.current());
	}

	@Test
	void names() {
		assertEquals("Fortunate Freezing", ShaftEventWatch.name("FORTUNATE FREEZING"));
		assertEquals("2x Powder", ShaftEventWatch.name("2X POWDER"));
		assertEquals("Already Nice", ShaftEventWatch.name("Already Nice"));
	}

	@Test
	void everyLog() throws Exception {
		String folder = System.getProperty("skysurveyor.gameLogs");
		assumeTrue(folder != null && Files.isDirectory(Path.of(folder)), "no game logs here");
		assumeTrue(Boolean.getBoolean("skysurveyor.everyGameLog"), "only with -PeveryGameLog");
		List<Path> logs;
		try (var list = Files.list(Path.of(folder))) {
			logs = list.filter(RecordingFiles::isRecording).sorted().toList();
		}
		Map<String, String> found = new TreeMap<>();
		for (Path log : logs) {
			List<JsonObject> records;
			try {
				records = RecordingReplay.read(log);
			} catch (Exception cutOff) {
				continue;
			}
			ShaftEventWatch live = new ShaftEventWatch(TextPatterns.defaults());
			for (JsonObject r : records) {
				long t = RecordingReplay.time(r);
				String type = r.get("type").getAsString();
				if (type.equals("world_change")) live.onWorldChange(t);
				else if (type.equals("chat") && r.has("legacy")) live.onChat(r.get("legacy").getAsString(), t);
				else if (type.equals("live")) {
					String event = r.get("event").getAsString();
					if (event.startsWith("ShaftEntered[")) {
						live.onEvent(new ShaftEvent.ShaftEntered(new Shaft(t)));
						if (live.current() != null) found.put(log.getFileName() + " " + event, live.current());
					} else if (event.startsWith("ShaftLeft[")) {
						live.onEvent(new ShaftEvent.ShaftLeft(new Shaft(t)));
					}
				}
			}
		}
		Map<String, String> want = Map.of("2026-11-22_13-34-12.jsonl.gz ShaftEntered[PERI_1]", "Fortunate Freezing",
				"2026-11-26_23-10-28.jsonl.gz ShaftEntered[AMET_1]", "2x Powder", "2026-11-27_00-36-39.jsonl.gz ShaftEntered[LITT_L]",
				"2x Powder", "2026-11-27_16-57-59.jsonl.gz ShaftEntered[TOPA_1]", "Fortunate Freezing",
				"2026-12-02_21-08-45.jsonl.gz ShaftEntered[JADE_1]", "Fortunate Freezing");
		for (Map.Entry<String, String> one : want.entrySet()) {
			if (!Files.exists(Path.of(folder, one.getKey().substring(0, one.getKey().indexOf(' '))))) continue;
			assertEquals(one.getValue(), found.get(one.getKey()), one.getKey());
		}
		for (String name : found.values()) assertTrue(List.of("Fortunate Freezing", "2x Powder", "Better Together").contains(name), name);
		assertTrue(found.size() >= 20, "20 by 12-09: " + found.size());
	}
}
