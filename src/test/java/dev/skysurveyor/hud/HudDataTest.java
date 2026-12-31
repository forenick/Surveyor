package dev.skysurveyor.hud;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.RecordingReplay;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.HudData.SessionTotals;
import dev.skysurveyor.hud.HudData.Totals;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudValue.Kind;
import dev.skysurveyor.hud.HudValue.Range;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Valuer;
import dev.skysurveyor.money.Worth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class HudDataTest {
	private static final long MINUTE = 60_000;

	@Test
	void liveShaftCountsALootBeforeTheTabListFlips() throws Exception {
		Path recording = RecordingReplay.RECORDINGS.resolve("2026-11-17_19-16-17.jsonl");
		assumeTrue(Files.exists(recording), "Recording not available: " + recording);
		TextPatterns patterns = TextPatterns.defaults();
		List<HudData> seen = new ArrayList<>();
		List<List<Corpse>> tab = new ArrayList<>();
		ShaftTracker[] tracker = new ShaftTracker[1];
		tracker[0] = new ShaftTracker(patterns, event -> {
			Shaft shaft = tracker[0].current();
			if (shaft == null || shaft.id() == null || !shaft.id().id().equals("AQUA_2")) return;
			if (event instanceof ShaftEvent.CorpseLooted || event instanceof ShaftEvent.CorpsesChanged) {
				tab.add(shaft.corpses());
				seen.add(HudFixtures.live(SessionTotals.NONE, Totals.NONE, Totals.of(shaft, patterns), null, shaft, 0, ShaftNames.defaults()));
			}
		});
		RecordingReplay.replay(recording, tracker[0], t -> {
		}, t -> {
		});
		assertEquals(2, seen.size());
		assertEquals(List.of(), tab.get(0), "no widget yet at the loot msg");
		assertEquals(1L, seen.get(0).get(HudValue.CORPSES_LOOTED, Range.SHAFT, "lapis"));
		assertEquals(HudData.paint('9', "1/1 L"), seen.get(0).get(HudValue.SHAFT_CORPSES, HudValue.SHAFT_CORPSES.defaultRange()));
		assertEquals(new Corpse("Lapis", false), tab.get(1).getFirst());
		assertEquals(1L, seen.get(1).get(HudValue.CORPSES_LOOTED, Range.SHAFT, "lapis"));
		assertEquals(HudData.paint('9', "1/1 L") + " " + HudData.paint('8', "0/1 U") + " " + HudData.paint('8', "0/2 T"),
				seen.get(1).get(HudValue.SHAFT_CORPSES, HudValue.SHAFT_CORPSES.defaultRange()));
	}

	@Test
	void corpseSummary() {
		assertNull(HudData.corpses(CorpseCounts.of(List.of(), List.of())));
		assertEquals(HudData.paint('9', "2/2 L") + " " + HudData.paint('8', "0/2 U"), HudData.corpses(CorpseCounts.of(List.of(
				new Corpse("Umber", false), new Corpse("Lapis", true), new Corpse("Lapis", true), new Corpse("Umber", false)), List.of())));
		assertEquals(HudData.paint('9', "1/1 L") + " " + HudData.paint('6', "1/1 U") + " " + HudData.paint('7', "1/2 T") + " "
				+ HudData.paint('8', "0/1 V"), HudData.corpses(CorpseCounts.of(List.of(new Corpse("Vanguard", false), new Corpse("Tungsten", true),
						new Corpse("Tungsten", false), new Corpse("Lapis", false)), List.of(new CorpseLoot("Lapis", false, List.of(), 0),
								new CorpseLoot("Umber", false, List.of(), 0)))));
	}

	@Test
	void sessionValuesFromTheRealJournal() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		HudData data = live(entries, 0);
		assertEquals(6L, data.get(HudValue.SESSION_SHAFTS, HudValue.SESSION_SHAFTS.defaultRange()));
		assertEquals(43_436L, data.get(HudValue.SESSION_POWDER, HudValue.SESSION_POWDER.defaultRange()));
		assertEquals("19.4", HudFormat.format(Kind.DECIMAL, 0, data.get(HudValue.SHAFTS_PER_HOUR, HudValue.SHAFTS_PER_HOUR.defaultRange())));
		assertEquals("2:07", HudFormat.format(Kind.TIME, 0, data.get(HudValue.AVERAGE_SPAWN, HudValue.AVERAGE_SPAWN.defaultRange())));
		assertNull(data.get(HudValue.SHAFT_TIME, HudValue.SHAFT_TIME.defaultRange()));
		long start = entries.getFirst().sessionId();
		long length = new JournalStats.SessionSummary(start, entries).lengthMillis();
		HudData later = live(entries, start + 2 * length);
		assertEquals("9.7", HudFormat.format(Kind.DECIMAL, 0, later.get(HudValue.SHAFTS_PER_HOUR, HudValue.SHAFTS_PER_HOUR.defaultRange())));
	}

	@Test
	void timeRanges() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		long start = entries.getFirst().sessionId();
		long end = new JournalStats.SessionSummary(start, entries).end();
		HudData data = live(entries, end);
		assertEquals(6L, data.get(HudValue.SESSION_SHAFTS, Range.ALL_TIME));
		assertEquals(43_436L, data.get(HudValue.SESSION_POWDER, Range.ALL_TIME));
		JournalEntry last = entries.getLast();
		assertEquals(JournalStats.powder(last), data.get(HudValue.SESSION_POWDER, Range.SHAFT), "the last shaft outside one");
		double hours = 6 / (Double) data.get(HudValue.SHAFTS_PER_HOUR, HudValue.SHAFTS_PER_HOUR.defaultRange());
		assertEquals(Math.round(43_436 / hours), data.get(HudValue.SESSION_POWDER, Range.PER_HOUR));
		assertEquals((Double) data.get(HudValue.SESSION_CORPSE_FINE, HudValue.SESSION_CORPSE_FINE.defaultRange()) / hours,
				(Double) data.get(HudValue.SESSION_CORPSE_FINE, Range.PER_HOUR), 1e-9);
		assertEquals(data.get(HudValue.SESSION_SHAFTS, HudValue.SESSION_SHAFTS.defaultRange()), data.get(HudValue.SESSION_SHAFTS, Range.PER_HOUR),
				"shafts have no per hour range (shafts per hour is its own value), so the default shows");

		Box box = new Box();
		Line perHour = new Line(HudValue.SESSION_POWDER);
		perHour.range = Range.PER_HOUR;
		perHour.format = 1;
		box.lines.add(perHour);
		Line campfires = new Line(HudValue.SHAFT_CAMPFIRES);
		box.lines.add(campfires);
		perHour.valueColor = null;
		campfires.valueColor = null;
		assertNull(campfires.range, "values that aren't counted over shafts have no range");
		assertEquals(List.of("§7Shaft powder: §f137.2k/h", "§7Campfires: §f1"), HudFixtures.lines(box, HudData.EXAMPLE, false));
		HudData empty = HudFixtures.empty();
		assertEquals(List.of("§7Shaft powder: §f.§\uE000..§\uE001", "§7Campfires: §f-"), HudFixtures.lines(box, empty, false),
				"a rate thats not ready yet shows waiting dots, no /h");
		HudData later = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 1_200, ShaftNames.defaults());
		assertEquals("§7Shaft powder: §f...", HudFixtures.lines(box, later, false).getFirst(), "the dots count up over time");
		assertEquals(List.of(".§\uE000..§\uE001", "..§\uE000.§\uE001", "...", ".§\uE000..§\uE001"),
				List.of(HudBoxText.waiting(0), HudBoxText.waiting(600), HudBoxText.waiting(1_200), HudBoxText.waiting(1_800)));
		assertEquals("§7Shaft powder: §f.", HudBoxText.line(box, perHour, empty, false), "labels get no hidden dots");
		assertEquals(List.of("§7Shaft powder: §f§l.", "§f§l..", "§f§l gems"),
				HudBoxText.pieces("§7Shaft powder: §f§l." + HudBoxText.HIDE_START + ".." + HudBoxText.HIDE_END + " gems"),
				"hidden dots keep the colour + bold, so they measure the same as drawn");
		perHour.range = Range.ALL_TIME;
		assertEquals("§7Shaft powder: §f0", HudFixtures.lines(box, empty, false).getFirst(), "the HUD shows the real zero");
		assertEquals("§7Shaft powder: §f1.2M", HudFixtures.lines(box, empty, true).getFirst(), "the editor shows the example");
	}

	@Test
	void typedValues() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		long end = new JournalStats.SessionSummary(entries.getFirst().sessionId(), entries).end();
		HudData data = live(entries, end);
		long lapis = new JournalStats.SessionSummary(entries.getFirst().sessionId(), entries).looted("Lapis");
		assertEquals(lapis, data.get(HudValue.CORPSES_LOOTED, Range.SESSION, "lapis"));
		assertEquals(lapis, data.get(HudValue.CORPSES_LOOTED, Range.ALL_TIME, "lapis"));
		assertEquals(lapis, data.get(HudValue.CORPSES_LOOTED, Range.SESSION), "lapis is the default");
		long lastUmber = CorpseCounts.looted(entries.getLast(), "Umber");
		assertEquals(lastUmber, data.get(HudValue.CORPSES_LOOTED, Range.SHAFT, "umber"), "the last shaft outside one");

		data.extra(new HudData.Extra(Map.of("jasper", 3L, "umber", 0L), 5_000L, 4L, Map.of()));
		Box box = new Box();
		Line dry = new Line(HudValue.DRYSTREAK);
		box.lines.add(dry);
		assertEquals("§7Jasper drystreak: §d3", HudFixtures.lines(box, data, false).getFirst(), "jasper in its own colour");
		dry.setTarget("umber");
		assertEquals("§7Umber drystreak: §60", HudFixtures.lines(box, data, false).getFirst(), "label + colour follow the type");
		dry.prefix = "Umb: ";
		dry.setTarget("jade");
		assertEquals("§7Umb: §a-", HudFixtures.lines(box, data, false).getFirst(), "typed label stays, no number = -");
		assertEquals("Umb: &a{dry:jade}", HudBoxText.basicText(box, dry), "advanced starts w/ the type");
		dry.setTarget("jasper");
		assertNull(dry.target, "the default type isnt saved");
		assertEquals(5_000L, data.get(HudValue.SINCE_LAST_SHAFT, null));
		assertEquals(4L, data.get(HudValue.SHAFTS_TODAY, null));
	}

	private static HudData live(List<JournalEntry> entries, long now) {
		TextPatterns patterns = TextPatterns.defaults();
		return HudFixtures.live(SessionTotals.of(entries, patterns), Totals.of(entries, patterns),
				Totals.of(List.of(entries.getLast()), patterns), null, null, now, ShaftNames.defaults());
	}

	private static Worth session(List<JournalEntry> entries, Double shafts, Double outside, long start, List<BreakEntry> breaks, long now,
			Double inside, Excluded excluded) {
		JournalEntry first = entries.stream().filter(e -> !excluded.has(e)).findFirst().orElse(null);
		List<MiningEntry> mining = outside == null ? List.of() : List.of(new MiningEntry(MiningEntry.VERSION, start, start, Map.of(), false, Map.of()));
		Valuer nets = Valuer.ofNets(e -> shafts == null ? null : e == first ? shafts : 0.0, m -> outside);
		return new SessionMoney(nets, excluded).live(start, entries, mining, breaks, Breaks.BREAK_MILLIS, now, inside);
	}

	private static Worth allTime(Double shafts, Double outside, int counted) {
		return new Worth(shafts, outside, null, counted, counted, 0, 0, 0, null, null);
	}

	@Test
	void liveRatesLeaveBreaksOut() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		long end = entries.getLast().enteredAt() + entries.getLast().durationMillis();
		long start = entries.getFirst().sessionId();
		long now = end + 20 * 60_000;
		List<BreakEntry> breaks = List.of(new BreakEntry(BreakEntry.VERSION, start, end, now));
		long breakMillis = Breaks.counted(breaks, start, now, Breaks.BREAK_MILLIS);
		assertEquals(18 * 60_000, breakMillis);
		TextPatterns patterns = TextPatterns.defaults();
		HudData data = HudFixtures.live(SessionTotals.of(entries, patterns).withBreaks(breaks, Breaks.BREAK_MILLIS), Totals.of(entries, patterns), null, null, null, now,
				ShaftNames.defaults()).money(new HudData.Money(null, session(entries, 12_000_000.0, 3_000_000.0, start, breaks, now, null, Excluded.NONE),
						Worth.NONE, null));
		long counted = now - start - breakMillis;
		assertEquals(15_000_000.0 * 3_600_000 / counted, (double) data.get(HudValue.COINS, Range.PER_HOUR), 1e-6);
		assertEquals(entries.size() * 3_600_000.0 / counted, (double) data.get(HudValue.SHAFTS_PER_HOUR, null), 1e-9);

		List<BreakEntry> pause = List.of(new BreakEntry(BreakEntry.VERSION, start, start + 10 * 60_000, start + 20 * 60_000, "manual"));
		HudData noShafts = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, start + 30 * 60_000, ShaftNames.defaults())
				.money(new HudData.Money(null, session(List.of(), null, 3_000_000.0, start, pause, start + 30 * 60_000, null, Excluded.NONE),
						allTime(null, 3_000_000.0, 0), null));
		assertEquals(9_000_000.0, (double) noShafts.get(HudValue.COINS, Range.PER_HOUR), 1e-6);
	}

	@Test
	void timeAddsUpWithABreakInAPause() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		JournalEntry last = entries.getLast();
		long start = entries.getFirst().sessionId();
		long end = last.endedAt();
		long now = end + 40 * MINUTE;
		// 10 min of doing nothing, then 20 min paused. the break runs on through half of the pause
		List<BreakEntry> breaks = List.of(new BreakEntry(BreakEntry.VERSION, start, end, end + 20 * MINUTE),
				new BreakEntry(BreakEntry.VERSION, start, end + 10 * MINUTE, end + 30 * MINUTE, "manual"));
		Excluded without = Excluded.of(Set.of(entries.getFirst().enteredAt()));
		HudData data = live(entries, now).money(HudData.Money.live(new SessionMoney(Valuer.ofNets(e -> 1_000_000.0, m -> null), without), start, entries,
				List.of(), breaks, Breaks.BREAK_MILLIS, now, null, null, null, Worth.NONE, Set.of()));
		long time = (long) data.get(HudValue.SESSION_TIME, null);
		assertEquals(now - start - 28 * MINUTE - entries.getFirst().durationMillis(), time);
		assertEquals((double) data.get(HudValue.COINS, Range.SESSION) * 3_600_000 / time, (double) data.get(HudValue.COINS, Range.PER_HOUR), 1e-6);
	}

	@Test
	void excludedShaftTimeOffCoinRate() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		long end = entries.getLast().enteredAt() + entries.getLast().durationMillis();
		long start = entries.getFirst().sessionId();
		long inside = entries.getFirst().durationMillis();
		TextPatterns patterns = TextPatterns.defaults();
		HudData data = HudFixtures.live(SessionTotals.of(entries, patterns), Totals.of(entries, patterns), null, null, null, end, ShaftNames.defaults())
				.money(new HudData.Money(null, session(entries, 12_000_000.0, 3_000_000.0, start, List.of(), end, null,
						Excluded.of(Set.of(entries.getFirst().enteredAt()))), Worth.NONE, null));
		long rate = end - start;
		assertEquals(15_000_000.0 * 3_600_000 / (rate - inside), (double) data.get(HudValue.COINS, Range.PER_HOUR), 1e-6);
		assertEquals(3_000_000.0 * 3_600_000 / rate, (double) data.get(HudValue.OUTSIDE_COINS, Range.PER_HOUR), 1e-6);
		assertEquals(entries.size() * 3_600_000.0 / rate, (double) data.get(HudValue.SHAFTS_PER_HOUR, null), 1e-9);
		assertEquals(12_000_000.0 / (entries.size() - 1), (double) data.get(HudValue.COINS_PER_SHAFT, Range.SESSION), 1e-6);
	}

	private static JournalEntry timed(String id, Long search) {
		return EntryBuilder.entry().shaftId(id).searchMillis(search).build();
	}

	@Test
	void lastSpawnsSkipUntimedAndKeepTheNewest12() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 1; i <= 14; i++) entries.add(timed("JADE_1", i * 1_000L));
		entries.add(timed("JASP_1", null));
		List<HudData.Spawn> spawns = HudData.lastSpawns(entries);
		assertEquals(12, spawns.size());
		assertEquals(new HudData.Spawn(3_000, "JADE"), spawns.getFirst(), "oldest left, 2 oldest dropped");
		assertEquals(new HudData.Spawn(14_000, "JADE"), spawns.getLast(), "untimed one skipped");
		assertEquals(List.of(new HudData.Spawn(5_000, "TOPA")), HudData.lastSpawns(List.of(timed("TOPA_1", 5_000L))));
		assertEquals(List.of(), HudData.lastSpawns(List.of(timed("TOPA_1", null))));
	}

	@Test
	void coldIsANumber() {
		HudData data = HudFixtures.empty().cold(-12);
		assertEquals("-12❄", HudBoxText.text(HudValue.SHAFT_COLD, null, null, 0, data, false));
		assertEquals(-12.0, data.number(HudValue.SHAFT_COLD, null, false));
		assertNull(data.number(HudValue.SHAFT_TYPE, null, true), "text has no number");
	}

	@Test
	void outsideCoinsAddToSessionHourAndAllTime() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		long end = entries.getLast().enteredAt() + entries.getLast().durationMillis();
		long start = entries.getFirst().sessionId();
		HudData data = live(entries, end).money(new HudData.Money(-250_000.0,
				session(entries, 12_000_000.0, 3_000_000.0, start, List.of(), end, null, Excluded.NONE), allTime(40_000_000.0, 9_000_000.0, 20), null));
		SessionSummary session = new SessionSummary(start, entries);
		assertEquals(-250_000.0, data.get(HudValue.COINS, Range.SHAFT));
		assertEquals(15_000_000.0, data.get(HudValue.COINS, Range.SESSION));
		assertEquals(49_000_000.0, data.get(HudValue.COINS, Range.ALL_TIME));
		assertEquals(session.perHour(15_000_000, end), data.get(HudValue.COINS, Range.PER_HOUR));
		assertEquals(3_000_000.0, data.get(HudValue.OUTSIDE_COINS, Range.SESSION));
		assertEquals(session.perHour(3_000_000, end), data.get(HudValue.OUTSIDE_COINS, Range.PER_HOUR));
		assertEquals(9_000_000.0, data.get(HudValue.OUTSIDE_COINS, Range.ALL_TIME));
		assertEquals(12_000_000.0 / entries.size(), data.get(HudValue.COINS_PER_SHAFT, Range.SESSION));
		assertEquals(2_000_000.0, data.get(HudValue.COINS_PER_SHAFT, Range.ALL_TIME));

		HudData inside = live(entries, end).money(HudData.Money.live(new SessionMoney(Valuer.ofNets(e -> e == entries.getFirst() ? 12_000_000.0 : 0.0,
				m -> 3_000_000.0), Excluded.NONE), start, entries, List.of(new MiningEntry(MiningEntry.VERSION, start, start, Map.of(), false, Map.of())),
				List.of(), Breaks.BREAK_MILLIS, end, 2_000_000.0, null, 2_000_000.0, allTime(40_000_000.0, 9_000_000.0, 20), Set.of()));
		assertEquals(17_000_000.0, inside.get(HudValue.COINS, Range.SESSION));
		assertEquals(session.perHour(17_000_000, end), inside.get(HudValue.COINS, Range.PER_HOUR));
		assertEquals(51_000_000.0, inside.get(HudValue.COINS, Range.ALL_TIME));
		assertEquals(12_000_000.0 / entries.size(), inside.get(HudValue.COINS_PER_SHAFT, Range.SESSION));
		assertEquals(2_000_000.0, inside.get(HudValue.COINS_PER_SHAFT, Range.ALL_TIME));

		HudData noShafts = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, start + 30 * 60_000, ShaftNames.defaults())
				.money(new HudData.Money(null, session(List.of(), null, 3_000_000.0, start, List.of(), start + 30 * 60_000, null, Excluded.NONE),
						allTime(null, 3_000_000.0, 0), null));
		assertEquals(3_000_000.0, noShafts.get(HudValue.COINS, Range.SESSION));
		assertEquals(6_000_000.0, noShafts.get(HudValue.COINS, Range.PER_HOUR));
		assertEquals(3_000_000.0, noShafts.getOrExample(HudValue.COINS, Range.SESSION, null), "real value, not the editor example");
		Box box = new Box();
		box.lines.add(new Line(HudValue.OUTSIDE_COINS));
		assertEquals("§7Outside coins: §63.0M", HudFixtures.lines(box, noShafts, false).getFirst());
	}

	@Test
	void coinValues() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		long end = entries.getLast().enteredAt() + entries.getLast().durationMillis();
		long start = entries.getFirst().sessionId();
		HudData data = live(entries, end).money(new HudData.Money(-250_000.0,
				session(entries, 12_000_000.0, null, start, List.of(), end, null, Excluded.NONE), allTime(40_000_000.0, null, 20), null));
		SessionSummary session = new SessionSummary(entries.getFirst().sessionId(), entries);
		assertEquals(-250_000.0, data.get(HudValue.COINS, Range.SHAFT));
		assertEquals(12_000_000.0, data.get(HudValue.COINS, HudValue.COINS.defaultRange()));
		assertEquals(session.perHour(12_000_000, end), data.get(HudValue.COINS, Range.PER_HOUR));
		assertEquals(12_000_000.0 / entries.size(), data.get(HudValue.COINS_PER_SHAFT, HudValue.COINS_PER_SHAFT.defaultRange()));
		assertEquals(2_000_000.0, data.get(HudValue.COINS_PER_SHAFT, Range.ALL_TIME));

		HudData noPrices = live(entries, end).money(new HudData.Money(null,
				session(entries, null, null, start, List.of(), end, null, Excluded.NONE), allTime(null, null, 20), null));
		assertNull(noPrices.get(HudValue.COINS, HudValue.COINS.defaultRange()));
		assertNull(noPrices.get(HudValue.COINS_PER_SHAFT, HudValue.COINS_PER_SHAFT.defaultRange()));
		Box box = new Box();
		box.lines.add(new Line(HudValue.COINS));
		assertEquals("§7Coins: §6-", HudFixtures.lines(box, noPrices, false).getFirst(), "no prices yet");
		assertEquals("§7Coins: §612.0M", HudFixtures.lines(box, data, false).getFirst());
		box.lines.getFirst().format = 1;
		assertEquals("§7Coins: §612,000,000", HudFixtures.lines(box, data, false).getFirst());
		box.lines.getFirst().range = Range.SHAFT;
		box.lines.getFirst().format = 0;
		assertEquals("§7Coins: §6-250.0k", HudFixtures.lines(box, data, false).getFirst());
		assertEquals("12.0M", HudBoxText.tags("{coins}", data, false));
		assertEquals("12000000", HudBoxText.tags("{coins:plain}", data, false));
	}

	@Test
	void totalsAddUp() {
		assertEquals(new Totals(3, 30, 1.5, 0, 0, 480, Map.of(), 0),
				new Totals(1, 10, 0.5, 0, 0, 160, Map.of(), 0).plus(new Totals(2, 20, 1, 0, 0, 320, Map.of(), 0)));
	}

	@Test
	void minedMetalInTheTierSetting() {
		List<JournalEntry> entries = List.of(
				EntryBuilder.entry().shaftId("TUNG_1").metal(new MetalYield("Tungsten", 48_211, 2, 0)).build(),
				EntryBuilder.entry().enteredAt(600_000).build(),
				EntryBuilder.entry().shaftId("UMBE_1").enteredAt(1_200_000).metal(new MetalYield("Umber", 1_000, 0, 0)).build());
		TextPatterns patterns = TextPatterns.defaults();
		SessionTotals session = SessionTotals.of(entries, patterns);
		Totals all = Totals.of(entries, patterns);
		Totals last = Totals.of(List.of(entries.getLast()), patterns);
		HudData enchanted = HudData.live(session, all, last, null, null, 1_260_000, ShaftNames.defaults(), MetalYield.ENCHANTED);
		assertEquals(49_531 / 160.0, (Double) enchanted.get(HudValue.MINED_METAL, Range.SESSION), 1e-9, "both metals, gem shaft adds 0");
		assertEquals(49_531 / 160.0, (Double) enchanted.get(HudValue.MINED_METAL, Range.ALL_TIME), 1e-9);
		assertEquals(1_000 / 160.0, (Double) enchanted.get(HudValue.MINED_METAL, Range.SHAFT), 1e-9, "the last shaft outside one");
		HudData raw = HudData.live(session, all, last, null, null, 1_260_000, ShaftNames.defaults(), MetalYield.RAW);
		assertEquals(49_531.0, (Double) raw.get(HudValue.MINED_METAL, Range.SESSION), 1e-9);
		assertEquals(49_531 / 25_600.0, (Double) HudData.live(session, all, last, null, null, 1_260_000, ShaftNames.defaults(),
				MetalYield.REFINED).get(HudValue.MINED_METAL, Range.ALL_TIME), 1e-9);
		assertEquals("mined_metal", HudValue.MINED_METAL.tag());
		assertNotNull(HudData.EXAMPLE.get(HudValue.MINED_METAL, Range.PER_HOUR));

		HudLayout layout = HudLayout.defaults();
		for (Range range : HudValue.MINED_METAL.ranges()) {
			Line line = new Line(HudValue.MINED_METAL);
			line.range = range;
			layout.boxes.getFirst().lines.add(line);
		}
		String json = layout.toJson();
		assertEquals(json, HudLayout.fromJson(json).toJson());
	}

	@Test
	void shaftTotalsMatchTheSavedEntry() throws Exception {
		Path recording = RecordingReplay.RECORDINGS.resolve("2026-11-11_14-13-53.jsonl");
		assumeTrue(Files.exists(recording), "Recording not available: " + recording);
		TextPatterns patterns = TextPatterns.defaults();
		List<Totals> inside = new ArrayList<>();
		for (ShaftEvent event : RecordingReplay.replay(recording)) {
			if (!(event instanceof ShaftEvent.ShaftLeft left)) continue;
			JournalEntry entry = JournalEntry.of(left.shaft(), 0, null, patterns);
			inside.add(Totals.of(left.shaft(), patterns));
			assertEquals(Totals.of(List.of(entry), patterns), inside.getLast());
		}
		assertEquals(2, inside.size());
		assertEquals(5759 + 4791 + 1510, inside.getFirst().powder(), "the Aquamarine shaft: corpses plus the exit bonus");
	}

	@Test
	void shaftTypesHaveAHudColour() {
		ShaftNames names = ShaftNames.defaults();
		assertEquals('a', names.hudColor("JADE"));
		assertEquals(0x4CC552, names.rgb("JADE"), "the stats colour still reads");
		assertNull(names.hudColor("NOPE"));
	}

	private static List<HudValue> followsShaftValues() {
		return Arrays.stream(HudValue.values()).filter(v -> v.followsShaft(null)).toList();
	}

	@Test
	void shaftValuesShowTheLastShaftOutside() throws Exception {
		List<JournalEntry> entries = OldSaves.sampleJournal();
		JournalEntry last = entries.getLast();
		HudData data = live(entries, last.enteredAt() + last.durationMillis()).lastShaft(last, ShaftNames.defaults());
		assertEquals(last.durationMillis(), data.get(HudValue.SHAFT_TIME, null));
		assertEquals((long) last.campfiresAt().size(), data.get(HudValue.SHAFT_CAMPFIRES, null));
		assertEquals(last.searchMillis(), data.get(HudValue.AVERAGE_SPAWN, Range.SHAFT));
		assertNotNull(data.get(HudValue.AVERAGE_SPAWN, Range.ALL_TIME));
		String name = ShaftNames.defaults().shaftName(last.shaftType(), last.variant());
		assertTrue(String.valueOf(data.get(HudValue.SHAFT_NAME, null)).contains(name), "name w/ layout: " + name);
		assertTrue(followsShaftValues().contains(HudValue.SHAFT_NAME));

		Box box = new Box();
		Line time = new Line(HudValue.SHAFT_TIME);
		box.lines.add(time);
		assertNotEquals("§7Time inside: §f-", HudFixtures.lines(box, data, false).getFirst());
		time.dashOutside = true;
		assertEquals("§7Time inside: §f-", HudFixtures.lines(box, data, false).getFirst(), "the line asked for -");
		assertEquals("§7Time inside: §f2:14", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(), "inside, - never shows");
		assertTrue(HudValue.COINS.followsShaft(Range.SHAFT));
		assertFalse(HudValue.COINS.followsShaft(Range.SESSION));
	}
}
