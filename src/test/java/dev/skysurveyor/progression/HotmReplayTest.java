package dev.skysurveyor.progression;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.progression.HotmPlan.Step;
import dev.skysurveyor.recorder.RecordingFiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class HotmReplayTest {
	private static final String LOG = "2026-12-01_11-42-28.jsonl.gz";
	private static final HotmTree TREE = HotmTree.defaults();

	@Test
	void everyStepOfARebuildCanBeClicked() throws IOException {
		String logs = System.getProperty("skysurveyor.gameLogs");
		assumeTrue(logs != null && Files.isRegularFile(Path.of(logs, LOG)), "No game logs");
		Gear gear = new Gear();
		List<HotmNow> seen = new ArrayList<>();
		List<Map<Integer, String>> screens = new ArrayList<>();
		try (BufferedReader in = RecordingFiles.open(Path.of(logs, LOG))) {
			String line;
			while ((line = in.readLine()) != null) {
				if (!line.contains("Heart of the Mountain")) continue;
				JsonObject e = JsonParser.parseString(line).getAsJsonObject();
				if (!e.get("type").getAsString().equals("screen") || !TextPatterns.clean(e.get("title").getAsString()).equals("Heart of the Mountain")) continue;
				long at = e.get("t").getAsLong();
				OwnedTest.feed(gear, e, at);
				HotmNow now = HotmNow.of(TREE, gear, "crystaline", at);
				if (now == null || !now.whole()) continue;
				seen.add(now);
				screens.add(HotmMenuTest.slots(e));
			}
		}
		assertTrue(seen.size() > 100, "whole readings " + seen.size());
		HotmNow end = seen.getLast();
		int steps = 0;
		int afters = 0;
		for (int i = 0; i < seen.size(); i++) {
			HotmNow now = seen.get(i);
			HotmPlan plan = HotmPlan.of(TREE, now, end.levels());
			Step next = plan.next(plan.changes(s -> 0), null);
			HotmMenu.Shown shown = HotmMenu.of(TextPatterns.defaults(), plan, plan.changes(s -> 0), null, screens.get(i), (slot, perk) -> -1);
			if (next == null) continue;
			steps++;
			boolean outlined = shown != null && shown.next() != null;
			// one slot short = the clicked perk is on the cursor
			if (screens.get(i).size() == 54) assertTrue(outlined, next.toString());
			if (outlined) {
				assertEquals(shown.next().name(), screens.get(i).getOrDefault(shown.next().slot(), shown.next().name()));
				if (shown.then() != null) {
					afters++;
					assertNotEquals(shown.next().slot(), shown.then().slot());
					assertEquals(shown.then().name(), screens.get(i).getOrDefault(shown.then().slot(), shown.then().name()));
				}
			}
			HotmTree.Perk perk = outlined && !shown.next().name().startsWith("Scroll ") ? TREE.perk(shown.next().name()) : next.perk();
			int level = now.level(perk);
			assertTrue(level < end.level(perk));
			Map<String, Integer> open = new LinkedHashMap<>(now.levels());
			// the mark is already past the perk that was just clicked
			if (screens.get(i).size() < 54) open.putIfAbsent(next.perk().name(), 1);
			if (level == 0) assertTrue(TREE.canOpen(open, perk), perk.name());
		}
		assertEquals(end.refund(), TREE.spent(end.levels()));
		assertTrue(steps > 150, "steps " + steps);
		assertTrue(afters > 100, "clicks after the next one " + afters);
	}
}
