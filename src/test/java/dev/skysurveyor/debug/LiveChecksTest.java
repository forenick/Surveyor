package dev.skysurveyor.debug;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.debug.Checks.Check;
import dev.skysurveyor.debug.Checks.Status;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TestShafts;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.settings.LiveSettings;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LiveChecksTest {
	private static final List<String> MINES_TAB = List.of("§b§lArea: §7Dwarven Mines", "§r Server: §8mini107F", "§e§lPet:");
	private static final ShaftEvent SACKS = new ShaftEvent.SacksChanged(17, List.of(), List.of(), 100, 0);

	private final LiveSettings settings = new LiveSettings();
	private final LiveMoney money = new LiveMoney(settings, Runnable::run);
	private final LiveGuide guide = new LiveGuide(Runnable::run, new Feed(TextPatterns.defaults()).run(), settings, money, () -> null);
	private boolean onSkyblock;
	private Map<String, Integer> skipped = Map.of();
	private CrashPickup.Crash crash;
	private final LiveChecks checks = new LiveChecks(() -> onSkyblock, money, guide, new EventLog(), new Feed(TextPatterns.defaults()).run(),
			() -> skipped, settings, () -> crash);

	@AfterEach
	void close() {
		guide.close();
		money.close();
	}

	@Test
	void aFreshStartWaits() {
		List<Check> run = checks.run();
		assertEquals(Status.WAIT, status(run, "skyblock"));
		assertEquals("No shaft since the game started", line(run, "corpses"));
		assertEquals("Not enough mined yet to tell", line(run, "sacks"));
	}

	@Test
	void theAreaWaitsForSkyblock() {
		checks.onTabList(MINES_TAB);
		assertEquals(Status.WAIT, status(checks.run(), "skyblock"));
		onSkyblock = true;
		checks.onTabList(MINES_TAB);
		assertEquals(List.of(Status.OK, Status.OK), List.of(status(checks.run(), "skyblock"), status(checks.run(), "area")));
	}

	@Test
	void countsShaftsWithCorpses() {
		checks.onEvent(new ShaftEvent.ShaftEntered(TestShafts.entered(0)));
		assertEquals("No Frozen Corpses lines in 1 shaft", line(checks.run(), "corpses"));
		checks.onEvent(new ShaftEvent.CorpsesChanged(List.of(new Corpse("Lapis", false))));
		checks.onEvent(new ShaftEvent.CorpsesChanged(List.of(new Corpse("Lapis", true))));
		checks.onEvent(new ShaftEvent.ShaftEntered(TestShafts.entered(0)));
		assertEquals("Seen in 1 of 2 shafts", line(checks.run(), "corpses"));
	}

	@Test
	void countsSacksMessages() {
		checks.onEvent(SACKS);
		checks.onEvent(SACKS);
		assertEquals("2 since the game started", line(checks.run(), "sacks"));
	}

	@Test
	void skippedJournalLinesWarn() {
		Status before = status(checks.run(), "files");
		skipped = Map.of("journal.jsonl", 2);
		assertEquals(Status.OK, before);
		assertEquals(Status.WARN, status(checks.run(), "files"));
	}

	@Test
	void aCrashComesFirst() {
		crash = new CrashPickup.Crash(Path.of("crash-reports", "crash-client.txt"), true, "Rendering screen", List.of());
		assertEquals("crash", checks.run().getFirst().id());
	}

	private static Status status(List<Check> checks, String id) {
		return checks.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().status();
	}

	private static String line(List<Check> checks, String id) {
		return checks.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().line();
	}
}
