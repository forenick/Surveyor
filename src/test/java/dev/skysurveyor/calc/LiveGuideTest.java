package dev.skysurveyor.calc;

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

import dev.skysurveyor.detection.RecordingReplay.Feed;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.settings.LiveSettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveGuideTest {
	private final BlockingQueue<Runnable> client = new LinkedBlockingQueue<>();
	private final LiveSettings settings = new LiveSettings();
	private final LiveMoney money = new LiveMoney(settings, Runnable::run);
	private Fiesta.State fiesta;
	private final LiveGuide guide = new LiveGuide(client::add, new Feed(TextPatterns.defaults()).run(), settings, money, () -> fiesta);

	@BeforeEach
	void start(@TempDir Path folder) throws IOException {
		Files.copy(Path.of("src/gametest/resources/seed/prices.json"), folder.resolve("prices.json"));
		settings.start(folder, Runnable::run);
		money.start(folder, "test", Set::of);
	}

	@AfterEach
	void close() {
		guide.close();
		money.close();
	}

	private void land() throws InterruptedException {
		Runnable landed = client.poll(60, TimeUnit.SECONDS);
		assertNotNull(landed);
		landed.run();
	}

	private void range(StatsRange value) {
		settings.change(s -> s.withCalculator(s.calculator().withRange(value)));
	}

	@Test
	void landsThroughTheClient() throws InterruptedException {
		guide.refresh();
		Runnable landed = client.poll(60, TimeUnit.SECONDS);
		assertNull(guide.cachedNumbers());
		assertEquals(0, guide.version());
		landed.run();
		assertNotNull(guide.cachedGuide());
		assertEquals(1, guide.version());
		assertFalse(guide.failed());
	}

	@Test
	void sameInputsBuildOnce() throws InterruptedException {
		range(StatsRange.ALL_TIME);
		guide.refresh();
		land();
		guide.refresh();
		range(StatsRange.LAST_5_SESSIONS);
		guide.refresh();
		land();
		assertEquals(StatsRange.LAST_5_SESSIONS, guide.cachedSetup().range());
		assertEquals(2, guide.version());
		assertTrue(client.isEmpty());
	}

	@Test
	void buildsAgainAfterAPriceOrFiestaChange() throws InterruptedException {
		guide.refresh();
		land();
		settings.change(s -> s.withMoney(s.money().withBazaarTax(s.money().bazaarTax() + 1)));
		guide.refresh();
		land();
		assertEquals(2, guide.version());
		fiesta = Fiesta.State.COLE;
		guide.refresh();
		land();
		assertEquals(fiesta, guide.cachedSetup().fiesta());
	}

	@Test
	void aThrowingBuildFails() throws InterruptedException {
		guide.refresh();
		land();
		ShaftModel.Guide good = guide.cachedGuide();
		settings.change(s -> s.withCalculator(s.calculator().withTyped("ticks_3000", 0.0)));
		guide.refresh();
		land();
		assertTrue(guide.failed());
		assertNull(guide.verdictGuide());
		assertEquals(good, guide.cachedGuide());
		assertEquals(2, guide.version());
	}
}
