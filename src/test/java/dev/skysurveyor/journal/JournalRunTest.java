package dev.skysurveyor.journal;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalRunTest {
	private static final String MINES = "§b§lArea: §7Dwarven Mines";
	private static final String MINESHAFT = "§b§lArea: §7Mineshaft";
	private static final String FOUND = "§5§lWOW! §aYou found a §bGlacite Mineshaft §aportal!";
	private static final String SCOREBOARD = "§8§712/07/26 §8m20§8§v§8§8DN JASP_1";
	private static final String PRIVATE_ISLAND = "§b§lArea: §7Private Island";
	private static final String SACKS = "§6[Sacks] §a+4,401§e items§e.§8 (Last 30s.)";
	private static final String GLOSSY = "§aAdded items:\n§a  +4,400 §eGlacite§8 (Mining Sack)§a\n"
			+ "§a  +1 §eGlossy Gemstone§8 (Mining Sack, Events Sack)§a\n\n§8This message can be disabled in the settings.";
	private static final String TRANSFERRED = "§aYou have successfully transferred your items from this stash to your sacks!";
	private static final String ONYX = "black_stained_glass";
	private static final String JASPER = "magenta_stained_glass";
	private static final long LEFT = 90_000;

	private final List<JsonObject> lines = new ArrayList<>();
	private final List<String> outputs = new ArrayList<>();

	private List<JsonObject> shaft() {
		line(0, "world_change");
		tab(500, MINES);
		for (int i = 0; i < 5; i++) mine(1_000 + i * 1_000, ONYX);
		chat(6_500, FOUND);
		line(25_000, "world_change");
		JsonObject board = line(25_500, "scoreboard");
		board.add("lines", array("§e§lSKYBLOCK", SCOREBOARD));
		tab(25_500, MINESHAFT);
		for (int i = 0; i < 10; i++) mine(30_000 + i * 1_000, JASPER, i == 4 ? List.of(JASPER + "_pane", "stone") : List.of());
		line(LEFT, "world_change");
		lines.sort(Comparator.comparingLong(line -> line.get("t").getAsLong()));
		return lines;
	}

	@Test
	void finishedEntryGetsItsSteps() {
		long errors = Guard.errorCount();
		Feed feed = new Feed(TextPatterns.defaults()).all(shaft());
		assertEquals(errors, Guard.errorCount());
		assertEquals(1, feed.entries().size());
		JournalEntry entry = feed.entries().getFirst();
		assertEquals("JASP_1", entry.shaftId());
		assertNotNull(entry.searchMillis());
		assertEquals(ONYX, entry.spawnBlock());
		assertNotNull(entry.mining());
		assertEquals(JASPER, entry.mining().block());
		assertEquals(10, entry.mining().blocks());
		assertEquals(1, entry.mining().spread());
		assertNull(entry.prices());
	}

	@Test
	void worldChangeAfterTheTracker() {
		List<JsonObject> all = shaft();
		Feed feed = new Feed(TextPatterns.defaults()).all(all.subList(0, all.size() - 1));
		feed.run().onWorldChange(LEFT);
		feed.tracker().onWorldChange(LEFT);
		assertNull(feed.entries().getFirst().mining());
	}

	@Test
	void pricesGoOnBeforeTheOutput() {
		Feed feed = new Feed(TextPatterns.defaults(), pricer(entry -> {
		}), event -> {
		}, null);
		feed.all(shaft());
		assertEquals(Map.of(), feed.entries().getFirst().prices());
	}

	@Test
	void aThrowingStepKeepsTheEntry() {
		Feed feed = new Feed(TextPatterns.defaults(), pricer(entry -> {
			throw new IllegalStateException("no prices");
		}), event -> {
		}, null);
		long errors = Guard.errorCount();
		feed.all(shaft());
		assertEquals(errors + 1, Guard.errorCount());
		JournalEntry entry = feed.entries().getFirst();
		assertEquals(Map.of(), entry.prices());
		assertEquals(10, entry.mining().blocks());
	}

	@Test
	void fiestaFromADropInTheMines() {
		sacks(3_000);
		Feed feed = new Feed(TextPatterns.defaults()).all(shaft());
		JournalEntry entry = feed.entries().getFirst();
		assertEquals(true, entry.fiesta());
		assertEquals(0L, entry.flaskMillis());
	}

	@Test
	void aMinedDropBeatsAnElectionOff() {
		sacks(39_500);
		assertEquals(true, fiestaAfterElectionOff());
	}

	@Test
	void stashItemsNeverBeatAnElectionOff() {
		chat(39_000, TRANSFERRED);
		sacks(39_500);
		assertEquals(false, fiestaAfterElectionOff());
	}

	@Test
	void itemsWithoutMiningNeverBeatAnElectionOff() {
		sacks(80_000);
		assertEquals(false, fiestaAfterElectionOff());
	}

	@Test
	void aMinedDropStillCountsWithStashItemsAfterIt() {
		sacks(39_500);
		chat(80_000, TRANSFERRED);
		sacks(80_500);
		assertEquals(true, fiestaAfterElectionOff());
	}

	@Test
	void stashItemsProveNothingWithoutMayorData() {
		chat(39_000, TRANSFERRED);
		sacks(39_500);
		assertNull(new Feed(TextPatterns.defaults()).all(shaft()).entries().getFirst().fiesta());
	}

	@Test
	void itemsWithoutMiningProveNothingWithoutMayorData() {
		sacks(80_000);
		assertNull(new Feed(TextPatterns.defaults()).all(shaft()).entries().getFirst().fiesta());
	}

	@Test
	void oldLogsWithoutBlockHitsStillCountADrop() {
		sacks(39_500);
		List<JsonObject> old = shaft();
		old.removeIf(line -> line.get("type").getAsString().equals("block_hit"));
		Feed feed = new Feed(TextPatterns.defaults()).all(old);
		assertEquals(true, feed.run().fiesta(LEFT).on());
	}

	private Boolean fiestaAfterElectionOff() {
		Feed feed = new Feed(TextPatterns.defaults());
		feed.run().onElection(JsonParser.parseString("{\"mayor\":{\"perks\":[]}}").getAsJsonObject(), 1);
		return feed.all(shaft()).entries().getFirst().fiesta();
	}

	@Test
	void dropsOutsideTheMinesDontCount() {
		tab(100, PRIVATE_ISLAND);
		sacks(200);
		Feed feed = new Feed(TextPatterns.defaults()).all(shaft());
		assertNull(feed.entries().getFirst().fiesta());
	}

	@Test
	void flaskTimeCountsInTheShaft() {
		Feed feed = new Feed(TextPatterns.defaults()).flask(() -> true).all(shaft());
		long flask = feed.entries().getFirst().flaskMillis();
		assertTrue(flask > 0 && flask <= LEFT - 25_500, "flask " + flask);
	}

	@Test
	void loadedLinesGoInFront() {
		JournalEntry old = new Feed(TextPatterns.defaults()).all(shaft()).entries().getFirst().withSpawnBlock("old");
		JournalRun run = new Feed(TextPatterns.defaults()).all(lines).run();
		JournalEntry live = run.entries().getFirst();
		run.loadedShafts(List.of(old));
		assertEquals(List.of(old, live), run.entries());
		assertEquals(old, run.firstEntry());
		assertEquals(2, run.entryCount());
	}

	@Test
	void archivedSessionsLeaveTheListsAndComeBack() {
		JournalRun run = new Feed(TextPatterns.defaults()).all(shaft()).run();
		JournalEntry live = run.entries().getFirst();
		JournalEntry old = inSession(live, live.sessionId() - 86_400_000L);
		run.loadedShafts(List.of(old));
		List<JournalEntry> before = run.entries();
		int views = run.views();
		run.archive(Archived.NONE.with(List.of(old.sessionId())));
		assertEquals(List.of(live), run.entries());
		assertEquals(1, run.entryCount());
		assertEquals(live, run.firstEntry());
		assertEquals(List.of(old, live), run.allEntries());
		assertTrue(run.views() > views);
		run.archive(Archived.NONE);
		assertEquals(before, run.entries());
		assertEquals(List.of(old, live), run.allEntries());
	}

	@Test
	void resumeSeesAnArchivedNewestSession() {
		JournalEntry old = new Feed(TextPatterns.defaults()).all(shaft()).entries().getFirst();
		JournalRun run = new Feed(TextPatterns.defaults()).run();
		run.archive(Archived.NONE.with(List.of(old.sessionId())));
		run.loadedShafts(List.of(old));
		assertTrue(run.entries().isEmpty());
		assertEquals(old.sessionId(), run.activeSession(old.endedAt() + 60_000).id());
	}

	@Test
	void resumedArchivedSessionShowsNewLinesOnce() {
		JournalEntry old = new Feed(TextPatterns.defaults()).all(shaft()).entries().getFirst();
		List<JsonObject> later = new ArrayList<>();
		for (JsonObject line : lines) {
			JsonObject copy = line.deepCopy();
			copy.addProperty("t", line.get("t").getAsLong() + LEFT + 10_000);
			later.add(copy);
		}
		Feed feed = new Feed(TextPatterns.defaults());
		JournalRun run = feed.run();
		run.archive(Archived.NONE.with(List.of(old.sessionId())));
		run.loadedShafts(List.of(old));
		feed.all(later);
		JournalEntry live = feed.entries().getFirst();
		assertEquals(old.sessionId(), live.sessionId());
		assertTrue(run.archived().isEmpty());
		assertEquals(List.of(old, live), run.entries());
		assertEquals(2, run.entryCount());
		assertEquals(run.allMining(), run.mining(0));
		assertEquals(run.allBreaks(), run.breaks());
	}

	private static JournalEntry inSession(JournalEntry entry, long sessionId) {
		com.google.gson.Gson gson = new com.google.gson.Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.addProperty("sessionId", sessionId);
		json.addProperty("enteredAt", entry.enteredAt() - 86_400_000L);
		return gson.fromJson(json, JournalEntry.class);
	}

	@Test
	void loadingResumesTheSession() {
		JournalEntry old = new Feed(TextPatterns.defaults()).all(shaft()).entries().getFirst();
		JournalRun run = new Feed(TextPatterns.defaults()).run();
		run.loadedShafts(List.of(old));
		assertEquals(old.sessionId(), run.activeSession(old.endedAt() + 60_000).id());
		assertEquals(List.of(old), run.sessionEntries(run.activeSession(old.endedAt() + 60_000)));
	}

	@Test
	void endedSessionIsntResumedAfterARestart(@TempDir Path dir) {
		Feed before = new Feed(TextPatterns.defaults(), event -> {
		}, new JournalRun.Output() {
			@Override
			public void onShaft(JournalEntry entry) {
			}

			@Override
			public void onMining(MiningEntry entry) {
			}

			@Override
			public void onStash(StashEntry entry) {
			}

			@Override
			public void onBreak(BreakEntry entry) {
			}

			@Override
			public void onPauseEnded(boolean shaft, boolean stillPaused) {
			}

			@Override
			public void onSessionBook(SessionBook book) {
				SmallFile.write(dir.resolve(SessionBook.FILE), book.toJson());
			}
		});
		JournalEntry old = before.all(shaft()).entries().getFirst();
		assertNotNull(before.run().endSession(old.endedAt() + 1_000));

		JournalRun same = new Feed(TextPatterns.defaults()).run();
		same.loadedShafts(List.of(old));
		assertEquals(old.sessionId(), same.activeSession(old.endedAt() + 60_000).id(), "without the file it would go on");

		JournalRun run = new Feed(TextPatterns.defaults()).run();
		run.sessionBook(SmallFile.read(dir.resolve(SessionBook.FILE), SessionBook::fromJson, SessionBook.NONE, "session names"));
		run.loadedShafts(List.of(old));
		run.loadedMining(List.of(new MiningEntry(MiningEntry.VERSION, old.sessionId(), old.endedAt() + 500, Map.of("Glacite", 5L), false, null)));
		run.loadedBreaks(List.of());
		assertNull(run.session());
		assertNull(run.activeSession(old.endedAt() + 60_000));
		assertEquals(List.of(old), run.entries());
	}

	@Test
	void endingASessionSavesTheEndAndTheNextHitStartsANewOne() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		feed.all(shaft());
		JournalRun run = feed.run();
		Journal.Session session = run.activeSession(LEFT + 1_000);
		assertNotNull(session);
		assertEquals(session, run.endSession(LEFT + 1_000));
		assertNull(run.activeSession(LEFT + 1_000));
		assertEquals(LEFT + 1_000, run.sessionBook().endedAt(session.id()));
		assertEquals("session book " + run.sessionBook().toJson(), outputs.getLast());
		assertEquals(feed.entries(), run.sessionEntries(session), "the ended session still adds up");

		int said = outputs.size();
		assertNull(run.endSession(LEFT + 2_000), "nothing running");
		assertEquals(said, outputs.size());

		lines.clear();
		tab(LEFT + 4_000, MINES);
		feed.all(lines);
		feed.accept(hit(LEFT + 5_000));
		assertEquals(LEFT + 5_000, run.activeSession(LEFT + 5_000).id());
		assertFalse(run.sessionBook().ended(LEFT + 5_000));
	}

	@Test
	void endingASessionWritesItsPause() {
		Feed feed = new Feed(TextPatterns.defaults());
		line(0, "world_change");
		tab(500, MINES);
		mine(1_000, ONYX);
		feed.all(lines);
		assertEquals(true, feed.run().togglePause(2_000));
		assertNotNull(feed.run().endSession(9_000));
		assertEquals(List.of(new BreakEntry(BreakEntry.VERSION, 1_000, 2_000, 9_000, Pauses.MANUAL)), feed.breaks());
		assertFalse(feed.run().paused(10_000));
	}

	@Test
	void pauseEndsOnTheNextHit() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		line(0, "world_change");
		tab(500, MINES);
		mine(1_000, ONYX);
		feed.all(lines);
		assertEquals(true, feed.run().togglePause(2_000));
		assertTrue(feed.run().paused(3_000));
		feed.accept(hit(5_000));
		assertEquals(List.of("pause ended, shaft false, still false"), outputs);
		assertEquals(1, feed.breaks().size());
		assertTrue(feed.breaks().getFirst().paused());
	}

	private JournalRun.Pricer pricer(Consumer<Object> before) {
		return new JournalRun.Pricer() {
			@Override
			public JournalEntry withPrices(JournalEntry entry) {
				before.accept(entry);
				return entry.withPrices(Map.of());
			}

			@Override
			public MiningEntry withPrices(MiningEntry entry) {
				before.accept(entry);
				return entry.withPrices(Map.of());
			}
		};
	}

	private JournalRun.Output output() {
		return new JournalRun.Output() {
			@Override
			public void onShaft(JournalEntry entry) {
				outputs.add("shaft " + entry.shaftId());
			}

			@Override
			public void onMining(MiningEntry entry) {
				outputs.add("mining");
			}

			@Override
			public void onStash(StashEntry entry) {
				outputs.add("stash");
			}

			@Override
			public void onBreak(BreakEntry entry) {
			}

			@Override
			public void onPauseEnded(boolean shaft, boolean stillPaused) {
				outputs.add("pause ended, shaft " + shaft + ", still " + stillPaused);
			}

			@Override
			public void onSessionBook(SessionBook book) {
				outputs.add("session book " + book.toJson());
			}
		};
	}

	private void mine(long t, String block) {
		mine(t, block, List.of());
	}

	private void mine(long t, String block, List<String> gone) {
		lines.add(hit(t));
		JsonObject broke = line(t + 550, "block_break");
		broke.addProperty("block", block);
		broke.addProperty("ticks", 11);
		broke.addProperty("clean", false);
		broke.addProperty("boost", false);
		if (!gone.isEmpty()) broke.add("gone", array(gone.toArray(String[]::new)));
	}

	private static JsonObject hit(long t) {
		JsonObject hit = new JsonObject();
		hit.addProperty("t", t);
		hit.addProperty("type", "block_hit");
		return hit;
	}

	private void sacks(long t) {
		JsonObject chat = line(t, "chat");
		chat.addProperty("legacy", SACKS);
		chat.add("hover", array(GLOSSY));
	}

	private void tab(long t, String area) {
		line(t, "tablist").add("lines", array(area));
	}

	private void chat(long t, String legacy) {
		JsonObject chat = line(t, "chat");
		chat.addProperty("legacy", legacy);
		chat.add("hover", new JsonArray());
	}

	private JsonObject line(long t, String type) {
		JsonObject line = new JsonObject();
		line.addProperty("t", t);
		line.addProperty("type", type);
		lines.add(line);
		return line;
	}

	private static JsonArray array(String... strings) {
		JsonArray array = new JsonArray();
		for (String s : strings) array.add(s);
		return array;
	}

	@Test
	void coldResistanceFromTheStatsWidget() {
		assertEquals(128, JournalRun.coldResistance(List.of("§e§lStats:", "§r Mining Speed: §6\uE01510069", "§r Cold Resistance: §b\uE006128")));
		assertEquals(-1, JournalRun.coldResistance(List.of("§r Cold Resistance IV: §r§f13m")));
		assertEquals(-1, JournalRun.coldResistance(List.of("§r Mining Fortune: §6\uE0532,340")));
	}
}
