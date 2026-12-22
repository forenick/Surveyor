package dev.skysurveyor.calc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftId;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TableChecksTest {
	private static final Path SAVE = Path.of("src/test/resources/old-saves/0.30.0-alpha.38");
	private static final long DAY = 86_400_000L;
	private static final long CALM = 400;
	private static final long LUCKY = 4_000;

	private record Played(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks) {
		Played with(JournalEntry entry, MiningEntry tunnel) {
			List<JournalEntry> more = new ArrayList<>(entries);
			more.add(entry);
			List<MiningEntry> mined = new ArrayList<>(mining);
			mined.add(tunnel);
			return new Played(more, mined, breaks);
		}

		GuideRun.Setup setup(LeftOut leftOut) {
			return new GuideRun.Setup(Map.of(), KeyLoot.WIKI, StatsRange.LAST_5_SESSIONS, 5, null, null, entries.getLast().endedAt(), 0, AverageSpawn.AVERAGE, leftOut);
		}

		GuideRun.Result run(LeftOut leftOut) throws IOException {
			return GuideRun.run(entries, mining, breaks, setup(leftOut), values()::value, values()::value, rules());
		}

		TableChecks checks(LeftOut leftOut) throws IOException {
			return TableChecks.of(entries, mining, breaks, setup(leftOut), values()::value, values()::value, rules());
		}
	}

	private static PriceBook prices() throws IOException {
		return PriceBook.fromJson(JsonParser.parseString(Files.readString(Path.of("src/gametest/resources/seed/prices.json"))).getAsJsonObject());
	}

	private static Valuation values() throws IOException {
		return new Valuation(prices()::get, Settings.DEFAULTS.money(), ItemIds.bundled(Map.of()));
	}

	private static PriceRules rules() throws IOException {
		return new PriceRules(prices()::get, Settings.DEFAULTS.money(), ItemIds.bundled(Map.of()), TextPatterns.defaults());
	}

	private static JournalEntry shaft(long session, long at, long gems) {
		EntryBuilder entry = EntryBuilder.entry().sessionId(session).enteredAt(at).searchMillis(100_000L).shaftId("JASP_1")
				.corpses(List.of(new Corpse("Lapis", false), new Corpse("Umber", false))).durationMillis(gems > 0 ? 760_000 : 10_000);
		if (gems > 0) entry.gems(new GemYield("Jasper", gems * 1_100, 0, 0, 0, 0))
				.mining(new MiningStats(700_000, 60_000, 1_000, 100, "magenta_stained_glass", 11.0, 4.0, 140_000, 0, 11.0));
		return entry.build();
	}

	private static MiningEntry tunnel(long session, long at, long flawed) {
		return new MiningEntry(1, session, at, Map.of("Flawed Peridot Gemstone", flawed), false, Map.of());
	}

	private static Played played(long[] tunnels, long[] gems) {
		List<JournalEntry> entries = new ArrayList<>();
		List<MiningEntry> mining = new ArrayList<>();
		for (int s = 0; s < tunnels.length; s++) {
			long session = (s + 1) * DAY;
			for (int i = 1; i <= 8; i++) {
				long at = session + i * 120_000;
				mining.add(tunnel(session, at - 1_000, tunnels[s]));
				entries.add(shaft(session, at, i == 8 ? gems[s] : 0));
			}
		}
		return new Played(entries, mining, List.of());
	}

	private static Played luckySession() {
		return played(new long[] {CALM, CALM, LUCKY}, new long[] {220, 220, 220});
	}

	private static Played saved() {
		return new Played(new JournalFile(SAVE.resolve("journal.jsonl"), Runnable::run).load().join(),
				new JsonLinesFile<>(SAVE.resolve("mining.jsonl"), MiningEntry.class, e -> e.items() != null, Runnable::run).load().join(),
				new JsonLinesFile<>(SAVE.resolve("breaks.jsonl"), BreakEntry.class, e -> true, Runnable::run).load().join());
	}

	private static void sameTable(Redraw.Table expected, GuideRun.Result found) {
		assertEquals(expected.numbers().numbers(), found.numbers().numbers());
		assertEquals(expected.numbers().layouts(), found.numbers().layouts());
		assertEquals(expected.guide().rows(), found.guide().rows());
		assertEquals(expected.guide().layouts(), found.guide().layouts());
		assertEquals(expected.guide().greenOnly(), found.guide().greenOnly());
	}

	@Test
	void aSessionThatDecidesTheTableGetsARow() throws IOException {
		Played played = luckySession();
		TableChecks checks = played.checks(LeftOut.NONE);
		TableChecks.Without row = checks.rows().getFirst();
		assertEquals(1, checks.rows().size());
		assertEquals(3 * DAY, row.session());
		assertNull(row.shaft());
		assertTrue(row.cells() >= TableChecks.ROW_CELLS);
		assertEquals("Coins per spawn", row.moved().getFirst().name());
		GuideRun.Result real = played.run(LeftOut.NONE);
		int differ = 0;
		for (ShaftModel.Row gem : real.guide().rows()) {
			for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) if (TableChecks.differs(real.guide(), row.table().guide(), gem.gem().code(), k)) differ++;
		}
		assertEquals(row.cells(), differ);
		LeftOut leftOut = row.leaveOut(LeftOut.NONE);
		assertEquals(new LeftOut(List.of(3 * DAY), List.of()), leftOut);
		sameTable(row.table(), played.run(leftOut));
	}

	@Test
	void aShaftThatDecidesTheTableGetsTheRowOfItsSession() throws IOException {
		Played played = played(new long[] {CALM, CALM}, new long[] {100, 300});
		TableChecks.Without row = played.checks(LeftOut.NONE).rows().getFirst();
		assertNotNull(row.shaft());
		assertTrue(played.checks(LeftOut.NONE).rows().stream().noneMatch(other -> other.shaft() == null && other.session() == row.shaft().sessionId()));
		assertEquals(new LeftOut(List.of(), List.of(row.shaft().enteredAt())), row.leaveOut(LeftOut.NONE));
		sameTable(row.table(), played.run(row.leaveOut(LeftOut.NONE)));
	}

	@Test
	void everyWithoutTableOfTheSaveIsTheLeftOutTable() throws IOException {
		Played saved = saved();
		GuideRun.Result run = saved.run(LeftOut.NONE);
		Redraw redraw = new Redraw(run.input(), KeyLoot.WIKI, rules());
		for (SessionSummary session : redraw.sessions()) sameTable(redraw.without(session), saved.run(LeftOut.NONE.withSession(session.id())));
		for (JournalEntry shaft : redraw.mined()) sameTable(redraw.without(shaft), saved.run(LeftOut.NONE.withShaft(shaft.enteredAt())));
		LeftOut two = LeftOut.NONE.withSession(redraw.sessions().getFirst().id()).withShaft(redraw.mined().getLast().enteredAt());
		Redraw further = new Redraw(saved.run(LeftOut.NONE.withSession(redraw.sessions().getFirst().id())).input(), KeyLoot.WIKI, rules());
		sameTable(further.without(redraw.mined().getLast()), saved.run(two));
	}

	@Test
	void aCalmJournalSaysNothing() throws IOException {
		Played calm = played(new long[] {CALM, CALM, CALM, CALM}, new long[] {220, 220, 220, 220});
		assertTrue(calm.run(LeftOut.NONE).table().coloured());
		assertSame(TableChecks.NONE, calm.checks(LeftOut.NONE));
	}

	@Test
	void aGreyTableSaysNothing() throws IOException {
		Played grey = played(new long[] {CALM, LUCKY}, new long[] {0, 0});
		assertFalse(grey.run(LeftOut.NONE).table().coloured());
		assertNull(grey.checks(LeftOut.NONE));
	}

	@Test
	void theLastShaftIsComparedWithTheJournalBeforeIt() throws IOException {
		Played calm = played(new long[] {CALM, CALM}, new long[] {220, 220});
		long session = 3 * DAY;
		Played more = calm.with(shaft(session, session + 120_000, 0), tunnel(session, session + 119_000, 40_000));
		TableChecks.Changed changed = more.checks(LeftOut.NONE).changed();
		assertTrue(changed.cells() >= TableChecks.CHANGED_CELLS);
		YourNumbers before = calm.run(LeftOut.NONE).numbers();
		YourNumbers now = more.run(LeftOut.NONE).numbers();
		NumberId id = NumberId.COINS_PER_SPAWN;
		assertEquals("Coins per spawn " + id.format(before.get(id)) + " to " + id.format(now.get(id)), changed.most().text());
		assertNull(more.checks(LeftOut.NONE.withShaft(session + 120_000)).changed(), "left out = nothing changed");
		Played next = more.with(shaft(session, session + 240_000, 0), tunnel(session, session + 239_000, CALM));
		TableChecks.Changed after = next.checks(LeftOut.NONE).changed();
		assertTrue(after == null || !after.most().from().equals(changed.most().from()), "the next shaft compares anew");
	}

	@Test
	void aLeftOutSessionPullsNoOtherIn() throws IOException {
		Played six = played(new long[] {CALM, CALM, CALM, CALM, CALM, LUCKY}, new long[] {110, 110, 110, 110, 110, 110});
		List<Long> ids = six.run(LeftOut.NONE.withSession(6 * DAY)).input().sessions().stream().map(SessionSummary::id).toList();
		assertEquals(List.of(5 * DAY, 4 * DAY, 3 * DAY, 2 * DAY), ids);
	}

	@Test
	void leftOutTeachesNothing() throws IOException {
		Played played = luckySession();
		JournalEntry mined = played.entries().getLast();
		YourNumbers all = played.run(LeftOut.NONE).numbers();
		YourNumbers shaft = played.run(LeftOut.NONE.withShaft(mined.enteredAt())).numbers();
		YourNumbers session = played.run(LeftOut.NONE.withSession(mined.sessionId())).numbers();
		for (NumberId id : List.of(NumberId.SPAWN, NumberId.COINS_PER_SPAWN, NumberId.EXTRA_CORPSE, NumberId.GEMS_PER_BLOCK)) {
			int count = id == NumberId.GEMS_PER_BLOCK ? 1 : 8;
			assertEquals(all.num(id).basis() - 1, shaft.num(id).basis(), id.name());
			assertEquals(all.num(id).basis() - count, session.num(id).basis(), id.name());
		}
		assertEquals(23, shaft.layouts().get("JASP_1").seen());
		assertEquals(16, session.layouts().get("JASP_1").seen());
	}

	@Test
	void theVerdictFollows() throws IOException {
		Played played = luckySession();
		TableChecks.Without row = played.checks(LeftOut.NONE).rows().getFirst();
		GuideRun.Result real = played.run(LeftOut.NONE);
		GuideRun.Result left = played.run(row.leaveOut(LeftOut.NONE));
		int turned = 0;
		for (GameData.Layout layout : GameData.defaults().layouts()) {
			ShaftId id = new ShaftId(layout.id(), layout.gem(), layout.variant());
			List<Corpse> corpses = List.of(new Corpse("Lapis", false), new Corpse("Lapis", false));
			Verdict before = Verdict.of(real.guide(), real.numbers(), id, corpses);
			Verdict after = Verdict.of(left.guide(), left.numbers(), id, corpses);
			assertEquals(left.guide().row(layout.gem(), layout.variant()).lapis().get(2).gain(), after.gain());
			if (before.state() == Verdict.State.SKIP && after.state() == Verdict.State.MINE) turned++;
		}
		assertTrue(turned > 0);
	}

	@Test
	void youMadeAndTheJournalKeepIt() throws IOException {
		Played saved = saved();
		List<SessionSummary> sessions = JournalStats.sessions(saved.entries(), saved.mining(), saved.breaks());
		LiveMoney money = new LiveMoney(new LiveSettings(), Runnable::run);
		LiveGuide live = new LiveGuide(Runnable::run, null, null, money, () -> null);
		try {
			LiveGuide.Built all = live.build(snapshot(saved, LeftOut.NONE));
			LiveGuide.Built left = live.build(snapshot(saved, LeftOut.NONE.withSession(sessions.getFirst().id())));
			assertNotNull(all.made());
			assertEquals(all.made(), left.made());
			assertEquals(all.read(), left.read());
			assertNotEquals(all.numbers().num(NumberId.SPAWN).basis(), left.numbers().num(NumberId.SPAWN).basis());
		} finally {
			live.close();
		}
	}

	private static LiveGuide.Snapshot snapshot(Played p, LeftOut leftOut) throws IOException {
		GuideRun.Setup setup = p.setup(leftOut);
		LiveGuide.Inputs inputs = new LiveGuide.Inputs(0, null, 0, null, 0, null, 0, 0, Map.of(), setup.keyLoot(), setup.range(), null, 5, null,
				setup.averageSpawn(), 0, 120_000, leftOut, Map.of());
		return new LiveGuide.Snapshot(inputs, setup.millis(), p.entries(), p.mining(), p.breaks(), rules(), setup, SessionBook.NONE);
	}

	@Test
	void unknownIdsAreDropped() {
		Played played = luckySession();
		LeftOut had = new LeftOut(List.of(3 * DAY, 99 * DAY), List.of(5L, played.entries().getLast().enteredAt()));
		assertEquals(new LeftOut(List.of(3 * DAY), List.of(played.entries().getLast().enteredAt())), had.known(played.entries()));
		assertEquals("2 sessions, 2 shafts left out", had.text());
		assertEquals("1 session, 1 shaft left out", had.known(played.entries()).text());
		assertEquals("1 shaft left out", LeftOut.NONE.withShaft(5).text());
	}

	@Test
	void namesAreTheJournals() {
		ZoneId zone = ZoneId.of("UTC");
		long noon = 20_000 * DAY + DAY / 2;
		JournalEntry shaft = shaft(noon, noon, 110);
		CheckText text = new CheckText(new DayText.Sessions(List.of(noon, noon - DAY, noon - 5 * DAY, noon - 5 * DAY - 3_600_000), zone, noon + 3_600_000));
		assertEquals("Without today", text.row(without(noon, null)));
		assertEquals("Without today's session", text.line(without(noon, null)));
		assertEquals("Without yesterday's session", text.line(without(noon - DAY, null)));
		assertEquals("Without Sep 29 12:00", text.row(without(noon - 5 * DAY, null)));
		assertEquals("Without your Sep 29 11:00 session", text.line(without(noon - 5 * DAY - 3_600_000, null)));
		assertEquals("Without Jasper, 1h ago", text.row(without(null, shaft)));
		assertEquals("Without your Jasper shaft, 1h ago", text.line(without(null, shaft)));
	}

	private static TableChecks.Without without(Long session, JournalEntry shaft) {
		return new TableChecks.Without(session, shaft, 25, List.of(), null);
	}

	private static LiveGuide.Built priced(Played played, LeftOut leftOut) throws IOException {
		GuideRun.Result run = played.run(leftOut);
		return new LiveGuide.Built(run.numbers(), run.guide(), null, null, null, null, played.setup(leftOut), null, null, null,
				new Redraw(run.input(), KeyLoot.WIKI, rules()), run.table(), () -> null);
	}

	@Test
	void checksBelongToTheTableTheyWereMadeFor() throws Exception {
		Played played = luckySession();
		LeftOut later = LeftOut.NONE.withShaft(played.entries().getFirst().enteredAt());
		BlockingQueue<Runnable> client = new LinkedBlockingQueue<>();
		LiveGuide live = new LiveGuide(client::add, null, null, null, () -> null);
		try {
			live.land(snapshot(played, LeftOut.NONE), priced(played, LeftOut.NONE));
			assertSame(TableChecks.NONE, live.checks());
			client.poll(60, TimeUnit.SECONDS).run();
			TableChecks found = live.checks();
			assertEquals(1, found.rows().size());
			int version = live.checksVersion();

			live.land(snapshot(played, later), priced(played, later));
			assertSame(TableChecks.NONE, live.checks());
			client.poll(60, TimeUnit.SECONDS).run();
			assertEquals(version + 1, live.checksVersion());
			assertEquals(1, live.checks().rows().size());
			assertNotSame(found, live.checks());
		} finally {
			live.close();
		}
	}
}
