package dev.skysurveyor.journal;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.data.MiningPlaces;
import dev.skysurveyor.detection.ShaftEvent.ZoneChanged;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiningZoneSavedTest {
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	private static final MiningEntry ENTRY = new MiningEntry(MiningEntry.VERSION, 1, 2, Map.of("Mithril", 5L), false, Map.of());

	@Test
	void areaAndZoneAreSavedLast() {
		MiningEntry entry = ENTRY.withZone(new ZoneChanged("Dwarven Mines", "Rampart's Quarry"));
		String text = GSON.toJson(entry);
		List<String> keys = new ArrayList<>(GSON.fromJson(text, JsonObject.class).keySet());

		assertEquals(List.of("area", "zone"), keys.subList(keys.size() - 2, keys.size()));
		assertEquals(entry, GSON.fromJson(text, MiningEntry.class));
		assertEquals("Dwarven Mines", entry.place(MiningPlaces.defaults()));
	}

	@Test
	void aLineWithoutAZoneIsWrittenAsBefore() {
		JsonObject json = GSON.toJsonTree(ENTRY.withZone(null)).getAsJsonObject();

		assertFalse(json.has("area"));
		assertFalse(json.has("zone"));
	}

	@Test
	void oldLinesCountAsTheTunnels() {
		int lines = 0;
		for (Path dir : OldSaves.withFile("mining.jsonl")) {
			for (MiningEntry entry : OldSaves.mining(dir)) {
				lines++;
				assertNull(entry.area());
				assertNull(entry.zone());
				assertEquals("Glacite Tunnels", entry.place(MiningPlaces.defaults()));
			}
		}
		assertTrue(lines > 1_000, lines + " lines");
	}
}
