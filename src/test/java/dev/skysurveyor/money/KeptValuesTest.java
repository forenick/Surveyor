package dev.skysurveyor.money;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.Crystals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class KeptValuesTest {
	private static final MoneySettings TAXED = PricedShafts.INSTA_SELL.withCrystals(Crystals.ZERO).withBazaarTax(1.25);

	private final Queue<Runnable> worker = new ArrayDeque<>();
	private final JournalEntry shaft = EntryBuilder.entry().sacksAdded(Map.of("Glacite", 1_000L)).build();
	private final MiningEntry mined = new MiningEntry(MiningEntry.VERSION, 1, 1, Map.of("Glacite", 1_000L), false, null);
	private double price = 10;
	private int changed;
	private final KeptValues kept = new KeptValues(() -> at(price), worker::add, Runnable::run, () -> changed++);

	KeptValuesTest() {
		kept.source(() -> List.of(shaft), () -> List.of(mined));
	}

	private static Valuation at(double price) {
		return new Valuation(id -> new ItemPrice(price, price, null), TAXED, ItemIds.bundled(Map.of("Glacite", "GLACITE")));
	}

	private double mining() {
		return kept.valuer().total(mined);
	}

	@Test
	void oldPricesStayUntilTheNewOnesAreIn() {
		double before = mining();
		price = 20;
		kept.refresh();
		assertEquals(before, mining());
		assertEquals(0, changed);
		worker.remove().run();
		assertEquals(before * 2, mining());
		assertEquals(1, changed);
	}

	@Test
	void aChangeWhileValuingIsNotLost() {
		double before = mining();
		price = 20;
		kept.refresh();
		price = 30;
		kept.refresh();
		assertEquals(1, worker.size());
		worker.remove().run();
		worker.remove().run();
		assertEquals(before * 3, mining());
		assertEquals(2, changed);
	}

	@Test
	void aJournalReadLaterIsNoChange() {
		double before = mining();
		kept.fill();
		worker.remove().run();
		assertEquals(before, mining());
		assertEquals(0, changed);
	}

	@Test
	void theValuesAreTheOnesTheWorkerMade() {
		kept.refresh();
		worker.remove().run();
		ShaftValue value = kept.valuer().value(shaft);
		assertNotNull(value);
		assertSame(value, kept.valuer().value(shaft));
		assertEquals(at(price).untaxed().total(mined), kept.valuer().untaxed().total(mined));
	}
}
