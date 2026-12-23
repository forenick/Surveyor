package dev.skysurveyor.debug;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.debug.Checks.Check;
import dev.skysurveyor.debug.Checks.Input;
import dev.skysurveyor.debug.Checks.Status;

import static dev.skysurveyor.debug.ChecksInputBuilder.fine;
import static dev.skysurveyor.debug.ChecksInputBuilder.justStarted;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChecksTest {
	private static final Input FINE = fine().build();

	@Test
	void allFine() {
		List<Check> checks = Checks.run(FINE);
		assertEquals(List.of(), checks.stream().filter(c -> c.status() != Status.OK).toList());
		assertNull(Checks.worst(checks));
		assertEquals(List.of("ok Prices, Calculator, SkyBlock seen, Corpse list in the tab list, Area in the tab list, Sacks messages, Game text, "
				+ "Data files, Errors, Game log"), Checks.lines(checks));
	}

	@Test
	void saysWhichLogIsWritten() {
		Input full = fine().logs(true, true).build();
		assertEquals("Auto-log is on, Developer log", line(Checks.run(full), "recording"));
		assertEquals("Auto-log is on", line(Checks.run(FINE), "recording"));
	}

	@Test
	void aNumberLeftOutWarns() {
		Input in = fine().calculatorLeftOut("Pristine: Tracked 83% from 1 shaft, left out").build();
		List<Check> checks = Checks.run(in);
		assertEquals(Status.WARN, status(checks, "calculator"));
		assertEquals("!  Calculator: Pristine: Tracked 83% from 1 shaft, left out", Checks.lines(checks).getFirst());
	}

	@Test
	void justStartedIsWaitingNotBroken() {
		Input fresh = justStarted().build();
		List<Check> checks = Checks.run(fresh);
		assertNull(Checks.worst(checks));
		assertEquals(Status.WAIT, status(checks, "prices"));
		assertEquals(Status.WAIT, status(checks, "skyblock"));
		assertEquals(Status.WAIT, status(checks, "corpses"));
		assertEquals(Status.WAIT, status(checks, "sacks"));
		assertEquals(Status.WAIT, status(checks, "calculator"));
	}

	@Test
	void setupProblemsAreBad() {
		Input broken = fine().seen(true, false).shafts(3, 0).blocks(400, 10 * 60_000L).sacksMessages(0).text(0, 0).build();
		List<Check> checks = Checks.run(broken);
		assertEquals(Status.BAD, status(checks, "corpses"));
		assertEquals("No Frozen Corpses lines in 3 shafts", line(checks, "corpses"));
		assertEquals(Status.BAD, status(checks, "area"));
		assertEquals(Status.BAD, status(checks, "sacks"));
		assertEquals("None after 400 blocks", line(checks, "sacks"));
		assertEquals(Status.BAD, Checks.worst(checks));
	}

	@Test
	void oldPricesThenWarningsSortedFirst() {
		Input in = fine().sinceStart(3 * 60 * 60_000L).text(12, 1).priceAges(3 * 60 * 60_000L, 750_000L)
				.priceFailure("Bazaar prices failed: ConnectException").unpriced(3).skippedLines(2).errors(5, 2).logs(false, false)
				.calculatorMissing("Starting values until yours are in: 1 of 5 mined shafts").build();
		List<Check> checks = Checks.run(in);
		assertEquals("Bazaar not fetched for 3h 00m, Bazaar prices failed: ConnectException", line(checks, "prices"));
		assertEquals("12 lines not understood, 1 overrides", line(checks, "text"));
		assertEquals(Status.WARN, status(checks, "recording"));
		List<String> lines = Checks.lines(checks);
		assertEquals("!! Prices: Bazaar not fetched for 3h 00m, Bazaar prices failed: ConnectException", lines.getFirst());
		assertEquals("!  Calculator: Starting values until yours are in: 1 of 5 mined shafts", lines.get(1));
		assertEquals("ok SkyBlock seen, Corpse list in the tab list, Area in the tab list, Sacks messages", lines.getLast());
	}

	static Status status(List<Check> checks, String id) {
		return checks.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().status();
	}

	static String line(List<Check> checks, String id) {
		return checks.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().line();
	}

	@Test
	void countsWhatIsFineAndWhatCantTell() {
		Check fine = new Check("a", Status.OK, "A", "", null, null);
		Check waiting = new Check("b", Status.WAIT, "B", "", null, null);
		assertEquals("2 fine, 1 can't tell yet", Checks.count(List.of(fine, waiting, fine)));
		assertEquals("1 can't tell yet", Checks.count(List.of(waiting)));
		assertEquals("1 fine", Checks.count(List.of(fine)));
	}

	@Test
	void journalFilesThatFailAreShown() {
		List<Check> waiting = Checks.run(fine().files(1).build());
		assertEquals(Status.BAD, status(waiting, "files"));
		assertEquals("1 journal line not saved yet", line(waiting, "files"));
		assertEquals("journal.jsonl couldn't be read", line(Checks.run(fine().files(0, "journal.jsonl").build()), "files"));
	}
}
