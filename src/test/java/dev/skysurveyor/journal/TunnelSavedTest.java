package dev.skysurveyor.journal;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.mining.TunnelMeter;
import dev.skysurveyor.money.ItemPrice;

import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class TunnelSavedTest {
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	private record OldMiningEntry(int version, long sessionId, long at, Map<String, Long> items, boolean estimated, Map<String, ItemPrice> prices) {
	}

	private record OldMiningStats(long millis, long setupMillis, int blocks, int spread, String block, Double ticks, Double boostTicks, long boostMillis,
			long pausedMillis, Double blockTicks, Integer boostBlocks) {
	}

	@Test
	void newFieldsAreLastAndOldCodeReadsTheLine(@TempDir Path dir) throws Exception {
		Map<String, Long> items = new LinkedHashMap<>();
		items.put("Rough Jade Gemstone", 5_370L);
		items.put("Flawed Jade Gemstone", 810L);
		MiningEntry entry = new MiningEntry(MiningEntry.VERSION, 1_000L, 2_000L, items, false, Map.of("Rough Jade Gemstone", new ItemPrice(3.1, 3.3, null)))
				.withTunnel(new TunnelMeter.Counts(212, 9, 5.25, 61_000, 17_500, "Mining Speed Boost"));
		Path file = dir.resolve("mining.jsonl");
		new JsonLinesFile<>(file, MiningEntry.class, e -> e.items() != null, Runnable::run).append(entry);
		String line = Files.readString(file, StandardCharsets.UTF_8).strip();
		JsonObject json = JsonParser.parseString(line).getAsJsonObject();
		assertEquals(List.of("version", "sessionId", "at", "items", "estimated", "prices", "blocks", "spread", "cold", "minedMillis", "boostMillis",
				"ability"), new ArrayList<>(json.keySet()));
		assertEquals(List.of(entry), new JsonLinesFile<>(file, MiningEntry.class, e -> e.items() != null, Runnable::run).read());
		OldMiningEntry old = GSON.fromJson(line, OldMiningEntry.class);
		assertEquals(new OldMiningEntry(entry.version(), entry.sessionId(), entry.at(), entry.items(), entry.estimated(), entry.prices()), old);
	}

	@Test
	void nothingCountedWritesNoNewKeysButTheTimes() {
		MiningEntry entry = new MiningEntry(MiningEntry.VERSION, 1_000L, 2_000L, Map.of("Glacite", 64L), false, null)
				.withTunnel(new TunnelMeter.Counts(0, 0, null, 0, 0, null));
		JsonObject json = GSON.toJsonTree(entry).getAsJsonObject();
		assertFalse(json.has("cold"));
		assertFalse(json.has("ability"));
		assertEquals(0, json.get("blocks").getAsInt());
	}

	@Test
	void shaftColdIsLastInTheMiningObject() {
		MiningStats stats = stats().boostBlocks(200).cold(41.5).build();
		String text = GSON.toJson(stats);
		JsonObject json = JsonParser.parseString(text).getAsJsonObject();
		assertEquals("cold", new ArrayList<>(json.keySet()).getLast());
		assertEquals(stats, GSON.fromJson(text, MiningStats.class));
		assertEquals(new OldMiningStats(700_000, 60_000, 1_000, 100, "magenta_stained_glass", 11.0, 4.0, 140_000, 0, 11.0, 200),
				GSON.fromJson(text, OldMiningStats.class));
		assertFalse(GSON.toJsonTree(stats().boostBlocks(200).build()).getAsJsonObject()
				.has("cold"));
	}

	@Test
	void oldLinesHaveNoTunnelNumbers() throws Exception {
		int lines = 0;
		for (Path dir : OldSaves.withFile("mining.jsonl")) {
			if (dir.endsWith("0.30.0-alpha.175")) continue;
			for (MiningEntry entry : OldSaves.mining(dir)) {
				lines++;
				assertNull(entry.blocks());
				assertNull(entry.spread());
				assertNull(entry.cold());
				assertNull(entry.minedMillis());
				assertNull(entry.boostMillis());
				assertNull(entry.ability());
			}
		}
		int shafts = 0;
		for (Path dir : OldSaves.withFile("journal.jsonl")) {
			// these have cold saved
			if (dir.endsWith("0.30.0-alpha.167") || dir.endsWith("0.30.0-alpha.175")) continue;
			for (JournalEntry entry : OldSaves.lines(dir.resolve("journal.jsonl"), JournalEntry.class, e -> e.shaftId() != null)) {
				if (entry.mining() == null) continue;
				shafts++;
				assertNull(entry.mining().cold());
			}
		}
		assertFalse(lines < 523 || shafts == 0, lines + " lines, " + shafts + " shafts");
	}
}
