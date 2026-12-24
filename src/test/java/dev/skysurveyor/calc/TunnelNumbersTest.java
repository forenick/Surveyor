package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.mining.MiningMeter;

import static dev.skysurveyor.calc.LearnerInputBuilder.input;
import static dev.skysurveyor.journal.SessionBuilder.session;
import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TunnelNumbersTest {
	private static final GameData DATA = GameData.defaults();

	private static TunnelNumbers of(List<SessionSummary> sessions, State state) {
		return TunnelNumbers.of(input(sessions).outside(0.0).state(state).build(), DATA);
	}

	private static List<JournalEntry> skips(long session, int count, Boolean fiesta) {
		List<JournalEntry> out = new ArrayList<>();
		for (int i = 1; i <= count; i++) {
			out.add(EntryBuilder.entry().sessionId(session).enteredAt(session + i * 100_000L).durationMillis(10_000).fiesta(fiesta, fiesta == null ? null : 0L)
					.build());
		}
		return out;
	}

	private static List<MiningEntry> lines(long session, int count, double cold, long rough) {
		List<MiningEntry> out = new ArrayList<>();
		for (int i = 1; i <= count; i++) {
			out.add(line(session, session + i * 100_000L - 5_000, cold, rough, false, MiningMeter.BOOST));
		}
		return out;
	}

	private static MiningEntry line(long session, long at, double cold, long rough, boolean estimated, String ability) {
		return new MiningEntry(MiningEntry.VERSION, session, at, Map.of("Rough Jade Gemstone", rough), estimated, null, 100, 10, cold, 60_000L, 15_000L,
				ability, null, null);
	}

	private static JournalEntry mined(long session, long at, int blocks, Double cold) {
		return EntryBuilder.mined(at).sessionId(session)
				.gems(new GemYield("Jasper", 1_000_000, 150_000, 0, 0, 0))
				.mining(stats().blocks(blocks).boostBlocks(200).cold(cold).build()).build();
	}

	@Test
	void nothingTrackedIsNone() {
		assertEquals(TunnelNumbers.NONE, of(List.of(), State.NONE));
		long s = 1_000_000_000L;
		List<MiningEntry> old = List.of(new MiningEntry(1, s, s + 95_000, Map.of("Rough Jade Gemstone", 9_000L), false, Map.of()));
		assertEquals(TunnelNumbers.NONE, of(List.of(session(s, skips(s, 6, false)).mining(old).build()), State.NONE));
	}

	@Test
	void fourSpawnsAreTooFewFiveAreEnough() {
		long s = 1_000_000_000L;
		TunnelNumbers four = of(List.of(session(s, skips(s, 4, false)).mining(lines(s, 4, 5.0, 11_000)).build()), State.NONE);
		assertNull(four.coldTunnel());
		assertNull(four.gemsPerBlock());
		assertNull(four.boost());
		assertNull(four.ability());
		assertEquals(4, four.spawns());

		TunnelNumbers five = of(List.of(session(s, skips(s, 5, false)).mining(lines(s, 5, 5.0, 11_000)).build()), State.NONE);
		assertEquals(5.0, five.coldTunnel());
		assertEquals(100.0, five.gemsPerBlock(), 1e-9);
		assertEquals(0.25, five.boost());
		assertEquals(MiningMeter.BOOST, five.ability());
		assertEquals(5, five.spawns());
		assertEquals(500, five.blocks());
		assertNull(five.coldShaft());
	}

	@Test
	void linesAfterTheLastShaftDontCount() {
		long s = 1_000_000_000L;
		List<MiningEntry> mining = new ArrayList<>(lines(s, 5, 4.0, 11_000));
		mining.add(line(s, s + 600_000, 40.0, 99_000, false, MiningMeter.BOOST));
		TunnelNumbers t = of(List.of(session(s, skips(s, 5, false)).mining(mining).build()), State.NONE);
		assertEquals(4.0, t.coldTunnel());
		assertEquals(100.0, t.gemsPerBlock(), 1e-9);
		assertEquals(500, t.blocks());
	}

	@Test
	void aTailSavedJustAfterTheEntryIsThatShafts() {
		JournalEntry shaft = EntryBuilder.entry().enteredAt(10_000).build();
		assertTrue(line(0, 10_001, 4.0, 11_000, true, MiningMeter.BOOST).before(shaft));
		assertFalse(line(0, 10_001, 4.0, 11_000, false, MiningMeter.BOOST).before(shaft));
		assertFalse(line(0, 10_100, 4.0, 11_000, true, MiningMeter.BOOST).before(shaft));
		assertTrue(line(0, 10_000, 4.0, 11_000, false, MiningMeter.BOOST).before(shaft));
	}

	@Test
	void coldIsPerBlockNotPerLine() {
		long s = 1_000_000_000L;
		List<MiningEntry> mining = new ArrayList<>(lines(s, 5, 4.0, 11_000));
		mining.add(new MiningEntry(1, s, s + 50_000, Map.of("Rough Jade Gemstone", 33_000L), false, null, 300, 30, 8.0, 60_000L, 45_000L, MiningMeter.BOOST,
				null, null));
		TunnelNumbers t = of(List.of(session(s, skips(s, 5, false)).mining(mining).build()), State.NONE);
		assertEquals((500 * 4.0 + 300 * 8.0) / 800, t.coldTunnel(), 1e-12);
		assertEquals((5 * 15_000 + 45_000) / (6 * 60_000.0), t.boost(), 1e-12);
	}

	@Test
	void guessedTailsAndThrowsStayOutOfGemsPerBlock() {
		long s = 1_000_000_000L;
		List<MiningEntry> mining = new ArrayList<>(lines(s, 5, 4.0, 11_000));
		mining.add(line(s, s + 40_000, 4.0, 55_000, true, MiningMeter.BOOST));
		mining.add(line(s, s + 50_000, 4.0, 77_000, false, "Pickobulus"));
		TunnelNumbers t = of(List.of(session(s, skips(s, 5, false)).mining(mining).build()), State.NONE);
		assertEquals(100.0, t.gemsPerBlock(), 1e-9);
		assertEquals(700, t.blocks());
		assertEquals(MiningMeter.BOOST, t.ability());
	}

	@Test
	void theNewestAbilityIsTheOneHeSpawnsWith() {
		long s = 1_000_000_000L;
		List<MiningEntry> mining = new ArrayList<>(lines(s, 4, 4.0, 11_000));
		mining.add(line(s, s + 495_000, 4.0, 11_000, false, "Pickobulus"));
		TunnelNumbers t = of(List.of(session(s, skips(s, 5, false)).mining(mining).build()), State.NONE);
		assertEquals("Pickobulus", t.ability());
		assertNull(t.gemsPerBlock());
		assertEquals(4.0, t.coldTunnel());
	}

	@Test
	void gemsPerBlockIsPerFiestaState() {
		long a = 1_000_000_000L;
		long b = 2_000_000_000L;
		List<SessionSummary> sessions = List.of(session(b, skips(b, 3, true)).mining(lines(b, 3, 4.0, 16_500)).build(),
				session(a, skips(a, 6, false)).mining(lines(a, 6, 4.0, 11_000)).build());
		assertEquals(100.0, of(sessions, State.NONE).gemsPerBlock(), 1e-9);
		assertEquals(FiestaScale.byFortune(100.0, State.NONE, State.COLE, DATA), of(sessions, State.COLE).gemsPerBlock(), 1e-9);
		assertEquals(FiestaScale.byFortune(100.0, State.NONE, State.FLASK, DATA), of(sessions, State.FLASK).gemsPerBlock(), 1e-9);
		assertEquals((6 * 11_000 + 3 * 16_500) / (9 * 110.0), of(sessions, null).gemsPerBlock(), 1e-9);
		assertEquals(9, of(sessions, State.COLE).spawns());
		assertEquals(4.0, of(sessions, State.COLE).coldTunnel());
	}

	@Test
	void roughTheSacksCompactedUsesTheShaftsPristine() {
		long s = 1_000_000_000L;
		List<MiningEntry> mining = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			mining.add(new MiningEntry(MiningEntry.VERSION, s, s + i * 100_000L - 5_000, Map.of("Flawed Jade Gemstone", 20L, "Fine Jade Gemstone", 16L), false,
					null, 100, 10, 5.0, 60_000L, 15_000L, MiningMeter.BOOST, null, null));
		}
		List<JournalEntry> entries = new ArrayList<>(skips(s, 5, false));
		assertNull(of(List.of(session(s, entries).mining(mining).build()), State.NONE).gemsPerBlock());
		entries.add(mined(s, s + 2_000_000, 1_000, 5.0));
		assertEquals(9_200 / 110.0, of(List.of(session(s, entries).mining(mining).build()), State.NONE).gemsPerBlock(), 1e-9);
	}

	@Test
	void shaftColdIsPerBlockOverTheMinedShafts() {
		long s = 1_000_000_000L;
		List<JournalEntry> entries = List.of(mined(s, s + 1_000_000, 1_000, 40.0), mined(s, s + 2_000_000, 3_000, 44.0),
				mined(s, s + 3_000_000, 2_000, null));
		TunnelNumbers t = of(List.of(new SessionSummary(s, entries)), State.NONE);
		assertEquals((1_000 * 40.0 + 3_000 * 44.0) / 4_000, t.coldShaft(), 1e-12);
		assertEquals(2, t.shafts());
		assertNull(t.coldTunnel());
		assertNull(of(List.of(new SessionSummary(s, skips(s, 6, false))), State.NONE).coldShaft());
	}

	@Test
	void fullSackSpawnsTeachNoGemsPerBlock() {
		long s = 1_000_000_000L;
		List<MiningEntry> mining = new ArrayList<>(lines(s, 5, 5.0, 11_000));
		for (int i = 6; i <= 10; i++) {
			mining.add(new MiningEntry(MiningEntry.VERSION, s, s + i * 100_000L - 5_000, Map.of("Hard Stone", 500L), false, null, 100, 10, 5.0, 60_000L,
					15_000L, MiningMeter.BOOST, null, null));
		}
		TunnelNumbers t = of(List.of(session(s, skips(s, 10, false)).mining(mining).build()), State.NONE);
		assertEquals(100.0, t.gemsPerBlock(), 1e-9);
		assertEquals(10, t.spawns(), "their cold and boost still count");
	}
}
