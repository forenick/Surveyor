package dev.skysurveyor.calc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.settings.Settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnsureTest {
	private static final Path SAVE = Path.of("src/test/resources/old-saves/0.30.0-alpha.38");
	private static final long DAY = 86_400_000L;

	private record Run(GuideRun.Result result, Redraw redraw) {
		Unsure unsure() {
			return Unsure.find(redraw, result.table(), () -> false);
		}

		double gain(String code, int lapis) {
			return result.guide().row(code).lapis().get(lapis).gain();
		}
	}

	private static PriceBook prices() throws IOException {
		return PriceBook.fromJson(JsonParser.parseString(Files.readString(Path.of("src/gametest/resources/seed/prices.json"))).getAsJsonObject());
	}

	private static Run run(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, Map<String, Double> typed, Fiesta.State state)
			throws IOException {
		PriceBook book = prices();
		ItemIds ids = ItemIds.bundled(Map.of());
		Valuation values = new Valuation(book::get, Settings.DEFAULTS.money(), ids);
		PriceRules rules = new PriceRules(book::get, Settings.DEFAULTS.money(), ids, TextPatterns.defaults());
		GuideRun.Setup setup = new GuideRun.Setup(typed, KeyLoot.WIKI, StatsRange.LAST_5_SESSIONS, 5, null, state, entries.getLast().endedAt(), 0,
				AverageSpawn.AVERAGE);
		GuideRun.Result result = GuideRun.run(entries, mining, breaks, setup, values::value, values::value, rules);
		return new Run(result, new Redraw(result.input(), setup.keyLoot(), rules));
	}

	private static Run saved(Map<String, Double> typed) throws IOException {
		List<JournalEntry> entries = new JournalFile(SAVE.resolve("journal.jsonl"), Runnable::run).load().join();
		List<MiningEntry> mining = new JsonLinesFile<>(SAVE.resolve("mining.jsonl"), MiningEntry.class, e -> e.items() != null, Runnable::run).load().join();
		List<BreakEntry> breaks = new JsonLinesFile<>(SAVE.resolve("breaks.jsonl"), BreakEntry.class, e -> true, Runnable::run).load().join();
		return run(entries, mining, breaks, typed, Fiesta.State.NONE);
	}

	private static Run played(int sessions, long... gemsOfEach) throws IOException {
		List<JournalEntry> entries = new ArrayList<>();
		List<MiningEntry> mining = new ArrayList<>();
		for (int s = 0; s < sessions; s++) {
			long session = (s + 1) * DAY;
			long at = session;
			for (int i = 0; i < 8; i++) {
				at += 120_000;
				mining.add(new MiningEntry(1, session, at - 1_000, Map.of("Flawed Peridot Gemstone", 400L), false, Map.of()));
				boolean mined = i == 7 && s < gemsOfEach.length;
				EntryBuilder entry = EntryBuilder.entry().sessionId(session).enteredAt(at).searchMillis(100_000L).shaftId("JASP_1")
						.corpses(List.of(new Corpse("Lapis", false), new Corpse("Umber", false))).durationMillis(mined ? 760_000 : 10_000);
				if (mined) {
					entry.gems(new GemYield("Jasper", gemsOfEach[s] * 1_100, 0, 0, 0, 0))
							.mining(new MiningStats(700_000, 60_000, 1_000, 100, "magenta_stained_glass", 11.0, 4.0, 140_000, 0, 11.0));
				}
				entries.add(entry.build());
			}
		}
		return run(entries, mining, List.of(), Map.of(), null);
	}

	@Test
	void theSameSessionsGiveTheSameTable() throws IOException {
		Run run = saved(Map.of());
		Redraw.Table again = run.redraw().of(run.redraw().sessions(), Set.of());
		assertEquals(run.result().learned(), again.learned());
		assertEquals(run.result().guide().rows(), again.guide().rows());
		assertEquals(run.result().guide().leaving(), again.guide().leaving());
	}

	@Test
	void theSameJournalGivesTheSameMarks() throws IOException {
		Unsure first = saved(Map.of()).unsure();
		assertFalse(first.cells().isEmpty());
		assertEquals(first, saved(Map.of()).unsure());
		assertTrue(first.cells().size() < 30, first.cells().size() + " of 60");
	}

	@Test
	void onlyTheOtherSideIsAMark() throws IOException {
		Run run = saved(Map.of());
		run.unsure().cells().forEach((cell, why) -> {
			assertEquals(run.gain(cell.code(), cell.lapis()) >= 0, why.skip(), cell.toString());
			assertTrue(why.shaft() != null || why.draws() >= Unsure.SHARE * why.of(), cell.toString());
		});
	}

	@Test
	void sessionsThatAgreeMarkNothing() throws IOException {
		Run run = played(6, 100, 100, 100, 100, 100, 100);
		assertTrue(run.result().table().coloured());
		assertEquals(Unsure.NONE, run.unsure());
	}

	@Test
	void oneShaftCanHoldACell() throws IOException {
		Run two = played(2, 60, 160);
		Unsure unsure = two.unsure();
		JournalEntry good = two.redraw().mined().getFirst();
		assertEquals(160 * 1_100, good.gems().rough());
		Map.Entry<Unsure.Cell, Unsure.Why> held = unsure.cells().entrySet().stream().filter(e -> e.getValue().skip()).findFirst().orElseThrow();
		assertEquals(good, held.getValue().shaft());
		assertEquals(0, held.getValue().of());
		assertTrue(two.gain(held.getKey().code(), held.getKey().lapis()) >= 0);
		Redraw.Table without = two.redraw().of(two.redraw().sessions(), Set.of(good.enteredAt()));
		assertTrue(without.guide().row(held.getKey().code()).lapis().get(held.getKey().lapis()).gain() < 0);
		assertEquals("Unsure: skip without your Jasper shaft, 2d ago", held.getValue().text(good.enteredAt() + 2 * DAY));
	}

	@Test
	void withoutAShaftItTeachesNothing() throws IOException {
		Run run = played(2, 60, 160);
		JournalEntry good = run.redraw().mined().getFirst();
		YourNumbers without = run.redraw().of(run.redraw().sessions(), Set.of(good.enteredAt())).numbers();
		assertEquals(60, without.get(NumberId.GEMS_PER_BLOCK), 1e-9);
		for (NumberId id : List.of(NumberId.SPAWN, NumberId.COINS_PER_SPAWN, NumberId.EXTRA_CORPSE)) {
			assertEquals(run.result().numbers().num(id).basis() - 1, without.num(id).basis(), id.name());
		}
	}

	@Test
	void fewSessionsAreNeverMixed() throws IOException {
		for (int sessions = 0; sessions < Unsure.MIN_SESSIONS; sessions++) {
			assertEquals(List.of(), Unsure.draws(sessions(sessions), 10));
		}
		List<List<SessionSummary>> draws = Unsure.draws(sessions(4), 10);
		assertEquals(10, draws.size());
		assertTrue(draws.stream().allMatch(d -> d.size() == 4));
		assertEquals(draws, Unsure.draws(sessions(4), 10));
		assertNotEquals(draws.getFirst(), draws.getLast());
		assertTrue(played(3, 60, 160, 160).unsure().cells().values().stream().allMatch(why -> why.of() == 0 && why.shaft() != null));
	}

	private static List<SessionSummary> sessions(int count) {
		List<SessionSummary> out = new ArrayList<>();
		for (int i = count; i > 0; i--) out.add(new SessionSummary(i * DAY, List.of()));
		return out;
	}

	@Test
	void aGreyTableHasNoMarks() throws IOException {
		Run run = played(5);
		assertNotNull(run.result().guide());
		assertFalse(run.result().table().coloured());
		assertEquals(Unsure.NONE, run.unsure());
	}

	@Test
	void typedNumbersAndSettingsStay() throws IOException {
		Map<String, Double> typed = Map.of(NumberId.SPAWN.key(), 77.0, NumberId.SETUP.key(), 33.0, NumberId.CLOSE_CALL.key(), 0.07);
		Run run = saved(typed);
		for (List<SessionSummary> draw : Unsure.draws(run.redraw().sessions(), 10)) {
			YourNumbers numbers = run.redraw().of(draw, Set.of()).numbers();
			for (NumberId id : List.of(NumberId.SPAWN, NumberId.SETUP, NumberId.CLOSE_CALL)) {
				assertEquals(typed.get(id.key()), numbers.get(id), id.name());
				assertEquals(Source.SET, numbers.num(id).source(), id.name());
			}
			assertEquals(Source.CALCULATED, numbers.num(NumberId.KEY_LOOT).source());
			assertEquals(Fiesta.State.NONE, numbers.fiesta().now());
		}
	}

	@Test
	void itStopsWhenAsked() throws IOException {
		Run run = played(6, 60, 160, 60, 160, 60);
		assertNull(Unsure.find(run.redraw(), run.result().table(), () -> true));
	}

	@Test
	void theMathScreenSaysItForThatCell() {
		YourNumbers numbers = ShaftModelTest.numbers(ShaftModelTest.player(), "PERI");
		ShaftModel.Guide guide = ShaftModel.run(numbers, ShaftModelTest.PRICES, 2_810_000.0, GameData.defaults());
		Unsure unsure = new Unsure(Map.of(new Unsure.Cell("PERI", 1), new Unsure.Why(true, 22, 80, null)));
		String line = "Unsure: skip in 22 of 80 mixes of your sessions";
		assertTrue(math(guide, guide, numbers, 1, unsure).contains(line));
		assertFalse(math(guide, guide, numbers, 2, unsure).contains("Unsure"));
		assertFalse(math(guide, null, numbers, 1, unsure).contains("Unsure"));
		assertTrue(math(guide, guide, numbers, 1, new Unsure(Map.of(new Unsure.Cell("PERI", 1), new Unsure.Why(false, 22, 80, null))))
				.contains("Unsure: mine in 22 of 80"));
	}

	private static String math(ShaftModel.Guide guide, ShaftModel.Guide verdicts, YourNumbers numbers, int lapis, Unsure unsure) {
		return MathSheet.build(guide, verdicts, numbers, GameData.defaults(), ShaftNames.defaults(), new MathSheet.Pick("PERI", 0, lapis),
				new MathSheet.Prices("Fine", "sell offer"), null, null, null, unsure, 0).plain();
	}

	private static JournalEntry shaft(int at, long gems, Boolean fiesta, boolean full) {
		return EntryBuilder.entry().sessionId(1).enteredAt(at * 1_000_000L).shaftId("JASP_1").durationMillis(760_000).corpses(List.of())
				.gems(new GemYield("Jasper", gems * 1_100, 0, 0, 0, 0)).pristineItems(full ? Map.of("Flawed Jasper Gemstone", 1_000L) : Map.of())
				.mining(new MiningStats(700_000, 60_000, 1_000, 100, "magenta_stained_glass", 11.0, 4.0, 140_000, 0, 11.0)).fiesta(fiesta, 0L).build();
	}

	private static List<Long> candidates(List<JournalEntry> all, Fiesta.State state) {
		return Learner.sample(new Learner.Input(List.of(new SessionSummary(1, all)), e -> null, e -> null, Map.of(), 0, TextPatterns.defaults(), state, null, all, 5),
				GameData.defaults()).stream().map(e -> e.enteredAt() / 1_000_000).toList();
	}

	@Test
	void candidatesAreTheShaftsTheNumbersRestOn() {
		List<JournalEntry> all = new ArrayList<>();
		for (int i = 0; i < 2; i++) all.add(shaft(i, 100, null, false));
		for (int i = 2; i < 7; i++) all.add(shaft(i, 100, null, true));
		assertTrue(all.get(3).sackFull());
		assertEquals(List.of(6L, 5L, 4L, 3L, 2L, 1L, 0L), candidates(all, null), "both that teach gems per block too");
	}

	@Test
	void candidatesHoldTheDonorsThatWereUsed() {
		List<JournalEntry> all = new ArrayList<>();
		for (int i = 0; i < 3; i++) all.add(shaft(i, 120, true, false));
		for (int i = 3; i < 9; i++) all.add(shaft(i, 100, false, false));
		assertEquals(List.of(8L, 7L, 6L, 5L, 4L, 2L, 1L, 0L), candidates(all, Fiesta.State.COLE));
		assertEquals(List.of(8L, 7L, 6L, 5L, 4L), candidates(all, Fiesta.State.NONE));
	}
}
