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
	private static final String HOLLOWS = "§b§lArea: §7Crystal Hollows";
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
	private final List<JournalStats.SessionSummary> summaries = new ArrayList<>();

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
		run.loadedSessionBook(SessionBook.NONE);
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
		run.loadedSessionBook(SessionBook.NONE);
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
		run.loadedSessionBook(SessionBook.NONE);
		run.loadedShafts(List.of(old));
		assertEquals(old.sessionId(), run.activeSession(old.endedAt() + 60_000).id());
		assertEquals(List.of(old), run.sessionEntries(run.activeSession(old.endedAt() + 60_000)));
	}

	@Test
	void resumeWaitsForBothFiles() {
		JournalEntry old = new Feed(TextPatterns.defaults()).all(shaft()).entries().getFirst();
		SessionBook ended = SessionBook.NONE.withEnded(old.sessionId(), old.endedAt() + 1_000);
		MiningEntry after = new MiningEntry(MiningEntry.VERSION, old.sessionId(), old.endedAt() + 500, Map.of("Glacite", 5L), false, null);

		JournalRun shaftsFirst = new Feed(TextPatterns.defaults()).run();
		shaftsFirst.loadedShafts(List.of(old));
		shaftsFirst.loadedMining(List.of(after));
		assertNull(shaftsFirst.session(), "the book could still say it ended");
		shaftsFirst.loadedSessionBook(ended);
		assertNull(shaftsFirst.session());

		JournalRun bookFirst = new Feed(TextPatterns.defaults()).run();
		bookFirst.loadedSessionBook(ended);
		bookFirst.loadedShafts(List.of(old));
		assertNull(bookFirst.session());

		JournalRun open = new Feed(TextPatterns.defaults()).run();
		open.loadedShafts(List.of(old));
		open.loadedMining(List.of(after));
		assertNull(open.session());
		open.loadedSessionBook(SessionBook.NONE);
		assertEquals(old.sessionId(), open.session().id());
		assertEquals(old.endedAt() + 500, open.lastActivity(), "mining loaded before the book still counts");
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
		assertEquals(JournalRun.End.ENDED, before.run().endSession(old.endedAt() + 1_000));

		JournalRun same = new Feed(TextPatterns.defaults()).run();
		same.loadedSessionBook(SessionBook.NONE);
		same.loadedShafts(List.of(old));
		assertEquals(old.sessionId(), same.activeSession(old.endedAt() + 60_000).id(), "without the file it would go on");

		JournalRun run = new Feed(TextPatterns.defaults()).run();
		run.loadedSessionBook(SmallFile.read(dir.resolve(SessionBook.FILE), SessionBook::fromJson, SessionBook.NONE, "session names"));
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
		assertEquals(JournalRun.End.ENDED, run.endSession(LEFT + 1_000));
		assertNull(run.activeSession(LEFT + 1_000));
		assertEquals(LEFT + 1_000, run.sessionBook().endedAt(session.id()));
		assertEquals(List.of("session book " + run.sessionBook().toJson(), "session ended " + session.id() + " at " + (LEFT + 1_000)),
				outputs.subList(outputs.size() - 2, outputs.size()));
		assertEquals(feed.entries(), run.sessionEntries(session), "the ended session still adds up");
		assertTrue(feed.breaks().isEmpty(), "no break for a second of standing still");

		int said = outputs.size();
		assertEquals(JournalRun.End.NONE, run.endSession(LEFT + 2_000), "nothing running");
		assertEquals(said, outputs.size());

		lines.clear();
		tab(LEFT + 4_000, MINES);
		feed.all(lines);
		feed.accept(hit(LEFT + 5_000));
		assertEquals(LEFT + 5_000, run.activeSession(LEFT + 5_000).id());
		assertFalse(run.sessionBook().ended(LEFT + 5_000));
	}

	@Test
	void anEndBeforeTheBookLoadedIsKept() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		JournalEntry old = feed.all(shaft()).entries().getFirst();
		JournalRun run = feed.run();
		assertEquals(JournalRun.End.ENDED, run.endSession(LEFT + 1_000));
		int said = outputs.size();

		run.loadedSessionBook(SessionBook.NONE.withName(old.sessionId(), "Jade & Amber <3").withEnded(5, 6));
		assertEquals(LEFT + 1_000, run.sessionBook().endedAt(old.sessionId()));
		assertEquals("Jade & Amber <3", run.sessionBook().name(old.sessionId()));
		assertEquals(6L, run.sessionBook().endedAt(5));
		assertEquals(List.of("session book " + run.sessionBook().toJson()), outputs.subList(said, outputs.size()), "saved with the end in it");
		run.loadedShafts(List.of());
		assertNull(run.activeSession(LEFT + 60_000), "not resumed");

		run.loadedSessionBook(run.sessionBook());
		assertEquals(said + 1, outputs.size(), "nothing new to save");
	}

	@Test
	void endingASessionWritesItsPause() {
		Feed feed = new Feed(TextPatterns.defaults());
		line(0, "world_change");
		tab(500, MINES);
		mine(1_000, ONYX);
		feed.all(lines);
		assertEquals(true, feed.run().togglePause(2_000));
		assertEquals(JournalRun.End.SUMMARY_LATER, feed.run().endSession(9_000));
		assertEquals(List.of(new BreakEntry(BreakEntry.VERSION, 1_000, 2_000, 9_000, Pauses.MANUAL)), feed.breaks());
		assertFalse(feed.run().paused(10_000));
	}

	@Test
	void endInsideAShaftWaitsForTheExit() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		List<JsonObject> all = shaft();
		feed.all(all.subList(0, all.size() - 1));
		JournalRun run = feed.run();
		Journal.Session session = run.activeSession(60_000);
		int said = outputs.size();
		assertEquals(JournalRun.End.AFTER_SHAFT, run.endSession(60_000));
		assertEquals(JournalRun.End.AFTER_SHAFT, run.endSession(61_000), "still waiting");
		assertEquals(session.id(), run.activeSession(61_000).id());
		assertFalse(run.sessionBook().ended(session.id()));
		assertEquals(said, outputs.size());

		feed.accept(all.getLast());
		assertEquals(session.id(), feed.entries().getFirst().sessionId(), "the shaft stays in the ending session");
		assertNull(run.activeSession(LEFT));
		assertEquals(LEFT, run.sessionBook().endedAt(session.id()));
		assertEquals(List.of("shaft JASP_1", "session book " + run.sessionBook().toJson(), "session ended " + session.id() + " at " + LEFT),
				outputs.subList(said, outputs.size()));
		assertEquals(1, run.sessionEntries(session).size());

		lines.clear();
		tab(LEFT + 4_000, MINES);
		feed.all(lines);
		feed.accept(hit(LEFT + 5_000));
		assertEquals(LEFT + 5_000, run.activeSession(LEFT + 5_000).id());
	}

	@Test
	void aNewSessionCallsOffTheWaitingEnd() {
		Feed feed = new Feed(TextPatterns.defaults());
		List<JsonObject> all = shaft();
		feed.all(all.subList(0, all.size() - 1));
		JournalRun run = feed.run();
		assertEquals(JournalRun.End.AFTER_SHAFT, run.endSession(60_000));
		run.newSession(61_000);
		feed.accept(all.getLast());
		assertEquals(61_000, feed.entries().getFirst().sessionId());
		assertEquals(61_000, run.activeSession(LEFT).id());
		assertFalse(run.sessionBook().ended(61_000));
	}

	@Test
	void sacksAfterTheEndGoToTheEndedSession() {
		Feed feed = new Feed(TextPatterns.defaults());
		line(0, "world_change");
		tab(500, MINES);
		for (int i = 0; i < 5; i++) mine(1_000 + i * 1_000, ONYX);
		feed.all(lines);
		assertEquals(JournalRun.End.SUMMARY_LATER, feed.run().endSession(7_000));

		lines.clear();
		mine(9_000, ONYX);
		sacks(12_000);
		feed.all(lines);
		assertEquals(9_000, feed.run().activeSession(12_000).id());
		assertEquals(1, feed.mining().size());
		assertEquals(1_000, feed.mining().getFirst().sessionId(), "mined before the end");
		assertEquals(7_000, feed.mining().getFirst().at());

		lines.clear();
		mine(50_000, ONYX);
		sacks(52_000);
		feed.all(lines);
		assertEquals(9_000, feed.mining().getLast().sessionId());
		assertEquals(52_000, feed.mining().getLast().at());
	}

	@Test
	void sacksAfterTheEndCountWithoutANewSession() {
		Feed feed = new Feed(TextPatterns.defaults());
		line(0, "world_change");
		tab(500, MINES);
		for (int i = 0; i < 5; i++) mine(1_000 + i * 1_000, ONYX);
		feed.all(lines);
		JournalRun run = feed.run();
		Journal.Session session = run.activeSession(7_000);
		run.endSession(7_000);
		lines.clear();
		sacks(12_000);
		feed.all(lines);
		assertNull(run.activeSession(12_000));
		assertEquals(1, run.sessionMining(session).size());
		assertEquals(6_000, new JournalStats.SessionSummary(1_000, List.of(), run.sessionMining(session), List.of(), Breaks.BREAK_MILLIS, 7_000).lengthMillis());

		lines.clear();
		sacks(60_000);
		feed.all(lines);
		assertEquals(1, feed.mining().size(), "nothing mined in that window");
	}

	@Test
	void endSummaryWaitsForTheLastSacks() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		line(0, "world_change");
		tab(500, MINES);
		for (int i = 0; i < 5; i++) mine(1_000 + i * 1_000, ONYX);
		feed.all(lines);
		JournalRun run = feed.run();
		assertEquals(JournalRun.End.SUMMARY_LATER, run.endSession(7_000));
		assertEquals(7_000, run.sessionBook().endedAt(1_000), "ended right away");
		assertTrue(summaries.isEmpty(), "the mining isnt in yet");

		lines.clear();
		sacks(12_000);
		feed.all(lines);
		assertEquals(1, summaries.size());
		assertEquals(feed.mining(), summaries.getFirst().mining());
		assertEquals(7_000, summaries.getFirst().endedAt());
		assertEquals(6_000, summaries.getFirst().lengthMillis());

		lines.clear();
		mine(50_000, ONYX);
		sacks(52_000);
		feed.all(lines);
		assertEquals(1, summaries.size(), "said once");
	}

	@Test
	void endSummaryDoesntWaitPastTheLastSacksWindow() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		line(0, "world_change");
		tab(500, MINES);
		for (int i = 0; i < 5; i++) mine(1_000 + i * 1_000, ONYX);
		feed.all(lines);
		JournalRun run = feed.run();
		assertEquals(JournalRun.End.SUMMARY_LATER, run.endSession(7_000));
		run.onTick(false, false, 5_000 + Journal.PAUSE_MILLIS - 1);
		assertTrue(summaries.isEmpty());
		run.onTick(false, false, 5_000 + Journal.PAUSE_MILLIS);
		assertEquals(1, summaries.size());
		assertTrue(summaries.getFirst().mining().isEmpty());
		run.onTick(false, false, 5_000 + Journal.PAUSE_MILLIS + 50);
		assertEquals(1, summaries.size());
	}

	@Test
	void theEndedSessionIsTheOneInTheJournal() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		feed.all(shaft());
		long end = LEFT + 5 * 60_000;
		feed.run().endSession(end);
		feed.run().onTick(false, false, end + Journal.PAUSE_MILLIS);
		assertEquals(summaries, feed.run().sessions(), "else the screen works its review out again");
		assertFalse(summaries.getFirst().breaks().isEmpty());
	}

	@Test
	void endSummaryComesAtOnceWithNothingOwed() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		line(0, "world_change");
		tab(500, MINES);
		for (int i = 0; i < 5; i++) mine(1_000 + i * 1_000, ONYX);
		sacks(6_000);
		feed.all(lines);
		assertEquals(JournalRun.End.ENDED, feed.run().endSession(7_000));
		assertEquals(1, summaries.size());
		assertEquals(feed.mining(), summaries.getFirst().mining());
	}

	@Test
	void endSummaryComesWhenTheOwedMiningIsDropped() {
		Feed feed = new Feed(TextPatterns.defaults(), event -> {
		}, output());
		line(0, "world_change");
		tab(500, MINES);
		for (int i = 0; i < 5; i++) mine(1_000 + i * 1_000, ONYX);
		feed.all(lines);
		assertEquals(JournalRun.End.SUMMARY_LATER, feed.run().endSession(7_000));
		feed.run().onWorldChange(8_000);
		assertEquals(1, summaries.size(), "no Sacks message can come for it now");
		assertTrue(summaries.getFirst().mining().isEmpty());
	}

	@Test
	void standingStillBeforeTheEndIsABreak() {
		Feed feed = new Feed(TextPatterns.defaults());
		line(0, "world_change");
		tab(500, MINES);
		mine(1_000, ONYX);
		feed.all(lines);
		long end = 1_000 + 5 * 60_000;
		assertEquals(JournalRun.End.ENDED, feed.run().endSession(end));
		assertEquals(List.of(new BreakEntry(BreakEntry.VERSION, 1_000, 1_000, end)), feed.breaks());
		JournalStats.SessionSummary session = new JournalStats.SessionSummary(1_000, List.of(), List.of(), feed.breaks(), Breaks.BREAK_MILLIS, end);
		assertEquals(5 * 60_000, session.lengthMillis());
		assertEquals(Breaks.BREAK_MILLIS, session.rateMillis());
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

	@Test
	void oneSacksMessageIsNeverCountedInBothFiles() {
		line(0, "world_change");
		line(500, "tablist").add("lines", array("§b§lArea: §7Crystal Hollows", MINES));
		mine(1_000, ONYX);
		sacks(20_000);
		Feed feed = new Feed(TextPatterns.defaults()).all(lines);

		assertEquals(1, feed.mining().size());
		assertEquals(List.of(), feed.elsewhere());
	}

	@Test
	void miningOnAnIslandWithoutShaftsStartsNoShaftSession() {
		line(0, "world_change");
		tab(500, "§b§lArea: §7Crystal Hollows");
		mine(1_000, ONYX);
		sacks(20_000);
		Feed feed = new Feed(TextPatterns.defaults()).all(lines);

		assertEquals(List.of(), feed.mining());
		assertEquals(List.of(1_000L), feed.elsewhere().stream().map(MiningEntry::sessionId).toList());
		assertNull(feed.run().session());
		assertEquals(JournalRun.End.NONE, feed.run().endSession(25_000));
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

			@Override
			public void onSessionEnded(JournalStats.SessionSummary ended) {
				outputs.add("session ended " + ended.id() + " at " + ended.endedAt());
				summaries.add(ended);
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

	@Test
	void miningInTheMinesInBetweenMakesTwoHollowsSessions() {
		long[] visits = {0, 40_000, 80_000};
		for (long at : visits) {
			line(at, "world_change");
			tab(at + 500, at == 40_000 ? MINES : HOLLOWS);
			mine(at + 1_000, ONYX);
			sacks(at + 20_000);
		}
		Feed feed = new Feed(TextPatterns.defaults()).all(lines);
		assertEquals(List.of(1_000L, 81_000L), feed.elsewhere().stream().map(MiningEntry::sessionId).toList());
	}

	@Test
	void aVisitWithoutMiningKeepsTheHollowsSession() {
		for (long at : new long[] {0, 40_000, 80_000}) {
			line(at, "world_change");
			tab(at + 500, at == 40_000 ? MINES : HOLLOWS);
			if (at == 40_000) continue;
			mine(at + 1_000, ONYX);
			sacks(at + 20_000);
		}
		Feed feed = new Feed(TextPatterns.defaults()).all(lines);
		assertEquals(List.of(1_000L, 1_000L), feed.elsewhere().stream().map(MiningEntry::sessionId).toList());
	}

	private static final String ROUGH = " §fRough Jasper Gemstone§8 (Gemstones Sack)";
	private static final String FLAWED = " §aFlawed Jasper Gemstone§8 (Gemstones Sack)";

	@Test
	void roughYouSoldIsNotCompacted() {
		shaft();
		gemSacks(40_000, "§a+8,210§e items§e, §c-800§e items", "§aAdded items:\n§a  +8,000" + ROUGH + "§a\n§a  +210" + FLAWED, "§cRemoved items:\n§c  -800" + ROUGH);
		gemSacks(60_000, "§c-4,007§e items", "§cRemoved items:\n§c  -4,007" + ROUGH);
		JournalEntry entry = replayed();
		assertEquals(Map.of("Rough Jasper Gemstone", 800L), entry.sacksCombined());
		assertEquals(200.0 / 8_200, entry.flawedShare(), 1e-9);
	}

	@Test
	void flawedYouSupercraftedIsNotPristine() {
		shaft();
		chat(38_000, "§eYou Supercrafted §r§aFlawed Jasper Gemstone §r§8x50§r§e!");
		gemSacks(40_000, "§a+8,160§e items§e, §c-4,800§e items", "§aAdded items:\n§a  +8,000" + ROUGH + "§a\n§a  +160" + FLAWED, "§cRemoved items:\n§c  -4,800" + ROUGH);
		JournalEntry entry = replayed();
		assertEquals(Map.of("Rough Jasper Gemstone", 4_800L), entry.sacksCombined(), "10 by the compactor, 50 by the Supercraft");
		assertEquals(100.0 / 8_100, entry.flawedShare(), 1e-9);
	}

	private JournalEntry replayed() {
		lines.sort(Comparator.comparingLong(line -> line.get("t").getAsLong()));
		return new Feed(TextPatterns.defaults()).all(lines).entries().getFirst();
	}

	private void gemSacks(long t, String changed, String... lists) {
		JsonObject chat = line(t, "chat");
		chat.addProperty("legacy", "§6[Sacks] " + changed + "§e.§8 (Last 30s.)");
		JsonArray hover = new JsonArray();
		for (String list : lists) hover.add(list + "\n\n§8This message can be disabled in the settings.");
		chat.add("hover", hover);
	}

}
