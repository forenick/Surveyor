package dev.skysurveyor.detection;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.ability.AbilityText;
import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.RecordingReplay.LiveCheck;
import dev.skysurveyor.effects.EffectText;
import dev.skysurveyor.recorder.RecordingFiles;
import dev.skysurveyor.recorder.SlimLog;
import dev.skysurveyor.report.Gear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

// full logs cut down to the game log must replay the same. differs = SlimLog drops a line we read, fix that one
class SlimReplayTest {
	@Test
	void slimReplaysLikeTheFullOne() throws IOException {
		int checked = 0;
		for (Path file : files()) {
			List<JsonObject> full = RecordingReplay.read(file);
			List<JsonObject> slim = slim(full);
			String name = file.getFileName().toString();
			assertTrue(slim.size() < full.size(), name);

			LiveCheck a = RecordingReplay.liveCheck(full);
			LiveCheck b = RecordingReplay.liveCheck(slim);
			assertEquals(a.live(), b.live(), name + " live lines");
			assertEquals(a.replayed(), b.replayed(), name + " events");

			Feed fullRun = Feed.of(full).all(full);
			Feed slimRun = Feed.of(slim).all(slim);
			assertEquals(fullRun.entries(), slimRun.entries(), name + " journal entries");
			assertEquals(fullRun.mining(), slimRun.mining(), name + " outside shafts");
			assertEquals(fullRun.stashed(), slimRun.stashed(), name + " stash");
			assertEquals(fullRun.breaks(), slimRun.breaks(), name + " breaks");
			readersSeeTheSame(full, name);
			checked++;
		}
		assumeTrue(checked > 0, "No full logs");
	}

	// the live readers that arent in a replay: hud, effects, pity, ability, deployables, report Gear
	private static void readersSeeTheSame(List<JsonObject> full, String name) {
		TextPatterns patterns = RecordingReplay.patterns(full);
		SlimLog log = new SlimLog(patterns);
		Map<String, JsonObject> kept = new HashMap<>();
		for (JsonObject line : full) {
			String type = RecordingReplay.type(line);
			JsonObject now = log.keep(line.deepCopy());
			if (type.equals("world_change")) kept.clear();
			if (now != null) kept.put(type, now);
			String at = name + " t=" + RecordingReplay.time(line) + " " + type;
			switch (type) {
				case "tablist", "scoreboard" -> {
					assertEquals(read(patterns, type, lines(line)), read(patterns, type, lines(kept.get(type))), at);
					// no blank lines in a slim one, so Gear reads on past the last stat
					assertTrue(Gear.widgets(lines(kept.get(type)), patterns).containsAll(stats(Gear.widgets(lines(line), patterns))), at);
				}
				case "tab_header_footer" -> {
					EffectText text = new EffectText(patterns);
					String slim = kept.containsKey(type) ? kept.get(type).get("footer").getAsString() : "";
					assertEquals(text.footer(line.get("footer").getAsString()), text.footer(slim), at);
				}
				default -> {
				}
			}
		}
	}

	private static List<Object> read(TextPatterns patterns, String type, List<String> lines) {
		EffectText effects = new EffectText(patterns);
		if (type.equals("scoreboard")) {
			ScoreboardParser board = new ScoreboardParser(patterns);
			return Arrays.asList(board.shaftId(lines), board.server(lines), board.cold(lines), !lines.isEmpty() && effects.skyblock(lines.getFirst()));
		}
		TabListParser tab = new TabListParser(patterns);
		return Arrays.asList(tab.inMineshaft(lines), tab.inMiningArea(lines), tab.corpses(lines), tab.pity(lines), effects.hasWidgets(lines),
				effects.widget(lines), new AbilityText(patterns).widget(lines), pet(new PetParser(patterns), lines));
	}

	private static Pet pet(PetParser pets, List<String> lines) {
		String line = pets.tabLine(lines);
		return line == null ? null : pets.tab(line);
	}

	// w/o the pets xp line, only a report copies that one
	private static List<String> stats(List<String> widgets) {
		int at = widgets.indexOf("Stats:");
		return at < 0 ? List.of() : widgets.subList(at, widgets.size());
	}

	private static List<String> lines(JsonObject line) {
		return line == null ? List.of() : RecordingReplay.strings(line.getAsJsonArray("lines"));
	}

	// all 98 logs took 88 s (no difference, 12-17), so the recordings + the newest 3 game logs
	private static List<Path> files() throws IOException {
		List<Path> all = new ArrayList<>(LiveCheckTest.logs());
		all.removeIf(file -> !RecordingFiles.isFull(file));
		List<Path> files = new ArrayList<>(all.stream().filter(file -> file.startsWith(RecordingReplay.RECORDINGS)).toList());
		List<Path> gameLogs = all.stream().filter(file -> !file.startsWith(RecordingReplay.RECORDINGS)).toList();
		files.addAll(gameLogs.subList(Math.max(0, gameLogs.size() - 3), gameLogs.size()));
		return files;
	}

	private static List<JsonObject> slim(List<JsonObject> full) {
		TextPatterns patterns = RecordingReplay.patterns(full);
		SlimLog log = new SlimLog(patterns);
		List<JsonObject> slim = new ArrayList<>();
		for (JsonObject line : full) {
			if (RecordingReplay.type(line).equals("patterns")) {
				patterns.replaceOverrides(RecordingReplay.strings(line.getAsJsonArray("patternOverrides")));
			}
			JsonObject kept = log.keep(line.deepCopy());
			if (kept != null) slim.add(kept);
		}
		return slim;
	}
}
