package dev.skysurveyor.progression;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.ability.AbilityTimer;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionRowsTest {
	private final BlockingQueue<Runnable> client = new LinkedBlockingQueue<>();
	private final LiveSettings settings = new LiveSettings();
	private final LiveMoney money = new LiveMoney(settings, Runnable::run);
	private final LiveGuide guide = new LiveGuide(client::add, new Feed(TextPatterns.defaults()).run(), settings, money, () -> null);
	private Gear gear = new Gear();
	private int gearReads;
	private int gearChanges;
	private Goal goal;
	private AbilityTimer.View ability;
	private Set<String> running = Set.of();
	private final ProgressionRows rows = new ProgressionRows(client::add, settings, guide, money, () -> {
		gearReads++;
		return gear;
	}, () -> gearChanges, () -> goal, () -> ability, () -> running);

	@BeforeEach
	void start(@TempDir Path folder) throws IOException {
		Files.copy(Path.of("src/gametest/resources/seed/prices.json"), folder.resolve("prices.json"));
		settings.start(folder, Runnable::run);
		money.start(folder, "test", Set::of);
	}

	@AfterEach
	void close() {
		rows.close();
		guide.close();
		money.close();
	}

	private void land() throws InterruptedException {
		Runnable landed = client.poll(60, TimeUnit.SECONDS);
		assertNotNull(landed);
		landed.run();
	}

	private void ready() throws InterruptedException {
		guide.refresh();
		land();
		rows.refresh();
		land();
		assertEquals(ProgressionRows.State.READY, rows.state());
	}

	@Test
	void asksTheGuideWhileNumbersAreMissing() throws InterruptedException {
		rows.refresh();
		assertEquals(ProgressionRows.State.LOADING, rows.state());
		land();
		assertNotNull(guide.cachedNumbers());
		rows.refresh();
		land();
		assertEquals(ProgressionRows.State.READY, rows.state());
	}

	@Test
	void waitsForGear() throws InterruptedException {
		gear = null;
		guide.refresh();
		land();
		rows.refresh();
		assertEquals(ProgressionRows.State.LOADING, rows.state());
		gear = new Gear();
		gearChanges++;
		rows.refresh();
		land();
		assertEquals(ProgressionRows.State.READY, rows.state());
	}

	@Test
	void sameInputsBuildOnce() throws InterruptedException {
		ready();
		int version = rows.version();
		int reads = gearReads;
		rows.refresh();
		rows.refresh();
		assertEquals(reads, gearReads);
		assertEquals(version, rows.version());
	}

	@Test
	void buildsAgainWhenAnInputChanges() throws InterruptedException {
		ready();
		int version = rows.version();
		goal = new Goal("mammoth_pet", 0, 1, 0, false);
		rebuilt(++version);
		settings.change(s -> s.withMoney(s.money().withUpgradePrices(MoneySettings.UpgradePrice.BUY_ORDER)));
		guide.refresh();
		land();
		rebuilt(++version);
		running = Set.of("Mining Fiesta");
		rebuilt(++version);
		ability = new AbilityTimer.View("Pickobulus", AbilityTimer.Phase.COOLDOWN, 1000L);
		rebuilt(++version);
		gearChanges++;
		rebuilt(++version);
	}

	private void rebuilt(int version) throws InterruptedException {
		rows.refresh();
		land();
		rows.refresh();
		assertEquals(version, rows.version());
		assertEquals(ProgressionRows.State.READY, rows.state());
	}

	@Test
	void theChartIsOnlyBuiltForThePage() throws InterruptedException {
		ready();
		assertFalse(rows.charted());
		rows.chart(true);
		rows.refresh();
		land();
		assertTrue(rows.charted());
		int version = rows.version();
		rows.chart(false);
		rows.refresh();
		assertEquals(version, rows.version(), "a closed page builds nothing by itself");
		gearChanges++;
		rebuilt(version + 1);
		assertFalse(rows.charted());
	}

	@Test
	void waitsForAGuideThatIsBeingWorkedOut() throws InterruptedException {
		ready();
		int reads = gearReads;
		settings.change(s -> s.withMoney(s.money().withBazaarTax(0)));
		guide.refresh();
		rows.refresh();
		assertEquals(reads, gearReads);
		land();
		rows.refresh();
		land();
		assertTrue(gearReads > reads);
	}
}
