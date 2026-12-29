package dev.skysurveyor.detection;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.MiningPlaces;
import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.ShaftEvent.ZoneChanged;
import dev.skysurveyor.journal.MiningEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ZoneTest {
	private static final Path GOLEMFORGE = Path.of("src/test/resources/samples/golemforge-2026-12-08.jsonl");
	private static final Path ROUND = Path.of("src/test/resources/samples/mining-round-2026-12-24.jsonl");

	@Test
	void theCopperRunIsInTheGolemforge() throws IOException {
		List<JsonObject> records = RecordingReplay.read(GOLEMFORGE);
		List<ZoneChanged> zones = new ArrayList<>();
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
			if (event instanceof ZoneChanged moved) zones.add(moved);
		}, null);
		// the log's session came from a shaft the sample leaves out
		feed.run().newSession(RecordingReplay.time(records.get(1)));
		MiningPlaces places = MiningPlaces.defaults();
		Map<String, Integer> hits = new LinkedHashMap<>();
		long lastSacks = 0;
		for (JsonObject record : records) {
			feed.accept(record);
			ShaftTracker tracker = feed.tracker();
			switch (RecordingReplay.type(record)) {
				case "block_hit" -> hits.merge(places.place(tracker.area(), tracker.zone()) + ", " + tracker.zone(), 1, Integer::sum);
				case "chat" -> lastSacks = RecordingReplay.time(record);
				default -> {
				}
			}
		}

		assertEquals(List.of(zone("Dwarven Mines", "Dwarven Base Camp"), zone("Golemforge", "Golemforge"), zone("Golemforge", "Golemheart Mine"),
				zone("Golemforge", "Golemforge"), zone("Golemforge", "Copper Mine"), zone("Private Island", "Your Island"), zone("Golemforge", null),
				zone("Golemforge", "Golemforge"), zone("Golemforge", "Copper Mine"), zone("Golemforge", "Golemforge")), zones);
		assertEquals(Map.of("Golemforge, Golemheart Mine", 4, "Golemforge, Golemforge", 7, "Golemforge, Copper Mine", 594), hits);
		assertNotNull(feed.run().activeSession(lastSacks), "a session ran, so only the area kept the copper out");
		assertEquals(List.of(), feed.mining(), "the shaft journal counts nothing off its island");
		assertEquals(Map.of("Copper Ingot", 245_009L, "Cobblestone", 9_207L), total(feed.elsewhere()));
		assertEquals(List.of("2199294, Golemforge, Copper Mine"),
				feed.elsewhere().stream().map(entry -> entry.sessionId() + ", " + entry.place(places) + ", " + entry.zone()).distinct().toList(),
				"the trip to the island in between didn't split the session");
	}

	@Test
	void aRoundOfEveryMiningIsland() throws IOException {
		List<JsonObject> records = RecordingReplay.read(ROUND);
		MiningPlaces places = MiningPlaces.defaults();
		List<String> order = new ArrayList<>();
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
			if (!(event instanceof ZoneChanged moved)) return;
			String place = places.place(moved.area(), moved.zone());
			if (order.isEmpty() || !order.getLast().equals(place)) order.add(place);
		}, null);
		Map<String, Integer> hits = new LinkedHashMap<>();
		for (JsonObject record : records) {
			feed.accept(record);
			ShaftTracker tracker = feed.tracker();
			if (RecordingReplay.type(record).equals("block_hit")) hits.merge(places.place(tracker.area(), tracker.zone()), 1, Integer::sum);
		}

		assertEquals(List.of("Glacite Tunnels", "Dwarven Mines", "Golemforge", "Deep Caverns", "Dwarven Mines", "Crystal Hollows", "Dwarven Mines",
				"Glacite Tunnels"), order);
		assertEquals(Map.of("Golemforge", 181, "Deep Caverns", 234, "Dwarven Mines", 318, "Crystal Hollows", 765, "Glacite Tunnels", 1), hits);
		assertEquals(List.of("Dwarven Mines, Upper Mines", "Dwarven Mines, Upper Mines", "Dwarven Mines, Far Reserve", "Dwarven Mines, Royal Mines"),
				feed.mining().stream().map(entry -> entry.place(places) + ", " + entry.zone()).toList(), "the shaft journal counts only its own island");
		assertEquals(List.of("30464, Golemforge", "93364, Deep Caverns", "297565, Crystal Hollows"),
				feed.elsewhere().stream().map(entry -> entry.sessionId() + ", " + entry.place(places)).distinct().toList());
		Map<String, Long> elsewhere = total(feed.elsewhere());
		assertEquals(15, feed.elsewhere().size());
		assertEquals(55_767, elsewhere.get("Copper Ingot"));
		assertEquals(26_320, elsewhere.get("Redstone Dust"));
		assertEquals(2_188, elsewhere.get("Diamond"));
		assertEquals(534, elsewhere.get("Flawed Topaz Gemstone"));
	}

	@Test
	void aZoneWaitsForTheAreaAndNoneKeepsTheLastOne() {
		List<ShaftEvent> events = new ArrayList<>();
		ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), events::add);
		tracker.onWorldChange(0);
		tracker.onScoreboard(10, List.of(" \ue067 Glacite Tunnels"));
		assertEquals(List.of(), events);
		tracker.onTabList(20, List.of("Area: Dwarven Mines"));
		tracker.onScoreboard(30, List.of(" \ue067 None"));
		tracker.onScoreboard(40, List.of(" \ue067 Great Glacite Lake"));
		tracker.onWorldChange(50);
		tracker.onTabList(60, List.of("Area: Dwarven Mines"));

		assertEquals(List.of(zone("Dwarven Mines", "Glacite Tunnels"), zone("Dwarven Mines", "Great Glacite Lake"), zone("Dwarven Mines", null)), events);
	}

	private static Map<String, Long> total(List<MiningEntry> mined) {
		Map<String, Long> total = new LinkedHashMap<>();
		for (MiningEntry entry : mined) entry.items().forEach((item, count) -> total.merge(item, count, Long::sum));
		return total;
	}

	private static ZoneChanged zone(String area, String zone) {
		return new ZoneChanged(area, zone);
	}
}
