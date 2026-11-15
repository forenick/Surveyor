package dev.skysurveyor.money;

import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.OldShafts;

// prices refresh on shaft entry + journal open, not on a timer, so no traffic when not shafting
public final class LiveMoney {
	// display choice, older = refresh failed or still running, not that days prices
	static final long SNAPSHOT_MAX_AGE = 60 * 60_000L;
	public static final long BAZAAR_MAX_AGE = PriceFeed.BAZAAR_MAX_AGE;
	public static final long BINS_MAX_AGE = PriceFeed.BINS_MAX_AGE;

	private final ExecutorService io = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Surveyor prices");
		thread.setDaemon(true);
		return thread;
	});
	private final AtomicBoolean refreshing = new AtomicBoolean();
	private final AtomicInteger changes = new AtomicInteger();
	private final LiveSettings config;
	private PriceFeed feed;
	// client thread only, saved entries only (live ones would pile up). cleared when changes() moves
	private final Map<JournalEntry, ShaftValue> values = new IdentityHashMap<>();
	private final Map<MiningEntry, List<ShaftValue.Line>> miningValues = new IdentityHashMap<>();
	private final Map<JournalEntry, ShaftValue> untaxedValues = new IdentityHashMap<>();
	private final Map<MiningEntry, List<ShaftValue.Line>> untaxedMining = new IdentityHashMap<>();
	private int valuesAt = -1;
	// client thread only, live value until the shaft or prices change
	private Shaft liveShaft;
	private int liveVersion;
	private int liveAt = -1;
	private ShaftValue liveValue;

	public LiveMoney(LiveSettings config) {
		this.config = config;
		// page changes, a hand edit is seen by refresh()
		config.onChange((before, after) -> {
			if (!after.money().equals(before.money())) changes.incrementAndGet();
		});
	}

	// after config.start, its file loads on this io thread
	public void start(Path folder, String version) {
		feed = new PriceFeed(folder, version);
		run(() -> {
			config.reloadIfChanged();
			feed.loadCache();
			changes.incrementAndGet();
		});
	}

	public void refresh() {
		if (feed == null || !refreshing.compareAndSet(false, true)) return;
		run(() -> {
			try {
				MoneySettings settings = settings();
				PriceBook book = feed.book();
				config.reloadIfChanged();
				long now = System.currentTimeMillis();
				if (feed.stale(now)) feed.fetchStale(now);
				if (!settings().equals(settings) || feed.book() != book) changes.incrementAndGet();
			} finally {
				refreshing.set(false);
			}
		});
	}

	public void onEvent(ShaftEvent event) {
		if (event instanceof ShaftEvent.ShaftEntered) refresh();
	}

	// goes up when prices or settings change, open screens redraw on it
	public int changes() {
		return changes.get();
	}

	public boolean refreshing() {
		return refreshing.get();
	}

	public MoneySettings settings() {
		return config.get().money();
	}

	public PriceBook book() {
		return feed == null ? PriceBook.EMPTY : feed.book();
	}

	public ItemIds ids() {
		return ItemIds.bundled(feed == null ? Map.of() : feed.names());
	}

	public JournalEntry withPrices(JournalEntry entry) {
		PriceBook book = book();
		if (!freshForSnapshot(book, entry.endedAt())) return entry.withPrices(Map.of());
		return entry.withPrices(ShaftValue.snapshot(entry, book::get, settings(), ids(), TextPatterns.defaults()));
	}

	public MiningEntry withPrices(MiningEntry entry) {
		PriceBook book = book();
		if (!freshForSnapshot(book, entry.at())) return entry.withPrices(Map.of());
		return entry.withPrices(MiningValue.snapshot(entry, book::get, settings(), ids(), TextPatterns.defaults()));
	}

	// no bazaar = npc/bin only, would undercut gems for good
	static boolean freshForSnapshot(PriceBook book, long end) {
		return book.hasBazaar() && end - book.bazaarAt() <= SNAPSHOT_MAX_AGE;
	}

	// null = no prices at all yet. saved entries only, cached
	public ShaftValue value(JournalEntry entry) {
		clearIfChanged();
		if (values.containsKey(entry)) return values.get(entry);
		ShaftValue value = compute(entry);
		values.put(entry, value);
		return value;
	}

	// same w/o bazaar tax, for the tax line. cached
	public ShaftValue untaxed(JournalEntry entry) {
		MoneySettings untaxed = untaxedSettings();
		if (untaxed == null) return value(entry);
		clearIfChanged();
		if (untaxedValues.containsKey(entry)) return untaxedValues.get(entry);
		ShaftValue value = compute(entry, untaxed);
		untaxedValues.put(entry, value);
		return value;
	}

	public List<ShaftValue.Line> untaxedLines(MiningEntry entry) {
		MoneySettings untaxed = untaxedSettings();
		if (untaxed == null) return lines(entry);
		clearIfChanged();
		if (untaxedMining.containsKey(entry)) return untaxedMining.get(entry);
		List<ShaftValue.Line> lines = computeLines(entry, untaxed);
		untaxedMining.put(entry, lines);
		return lines;
	}

	// null = no tax to take off
	private MoneySettings untaxedSettings() {
		MoneySettings settings = settings();
		return settings.isIronman() || settings.bazaarTax() == 0 ? null : settings.withBazaarTax(0);
	}

	private void clearIfChanged() {
		int now = changes.get();
		if (now == valuesAt) return;
		values.clear();
		miningValues.clear();
		untaxedValues.clear();
		untaxedMining.clear();
		valuesAt = now;
	}

	// null = no prices at all yet. saved entries only, cached
	public Double value(MiningEntry entry) {
		List<ShaftValue.Line> lines = lines(entry);
		return lines == null ? null : MiningValue.total(lines);
	}

	// per item, null = no prices at all yet. saved entries only, cached
	public List<ShaftValue.Line> lines(MiningEntry entry) {
		clearIfChanged();
		if (miningValues.containsKey(entry)) return miningValues.get(entry);
		List<ShaftValue.Line> lines = computeLines(entry);
		miningValues.put(entry, lines);
		return lines;
	}

	// uncached, any thread
	public Double compute(MiningEntry entry) {
		List<ShaftValue.Line> lines = computeLines(entry);
		return lines == null ? null : MiningValue.total(lines);
	}

	private List<ShaftValue.Line> computeLines(MiningEntry entry) {
		return computeLines(entry, settings());
	}

	private List<ShaftValue.Line> computeLines(MiningEntry entry, MoneySettings settings) {
		PriceBook book = book();
		boolean saved = settings.oldShafts() == OldShafts.THAT_DAY && entry.prices() != null && !entry.prices().isEmpty();
		if (book.isEmpty() && !saved) return null;
		ShaftValue.Prices prices = saved ? ShaftValue.layered(entry.prices(), book::get) : book::get;
		return MiningValue.lines(entry, prices, settings, ids(), TextPatterns.defaults());
	}

	// shaft still going, todays prices
	public ShaftValue live(Shaft shaft) {
		int now = changes.get();
		if (shaft != liveShaft || shaft.version() != liveVersion || now != liveAt) {
			liveValue = compute(JournalEntry.of(shaft, 0, null, TextPatterns.defaults()));
			liveShaft = shaft;
			liveVersion = shaft.version();
			liveAt = now;
		}
		return liveValue;
	}

	// uncached, any thread
	public ShaftValue compute(JournalEntry entry) {
		return compute(entry, settings());
	}

	private ShaftValue compute(JournalEntry entry, MoneySettings settings) {
		PriceBook book = book();
		boolean saved = usesSavedPrices(entry, settings);
		if (book.isEmpty() && !saved) return null;
		ShaftValue.Prices prices = saved ? ShaftValue.layered(entry.prices(), book::get) : book::get;
		return ShaftValue.of(entry, prices, settings, ids(), TextPatterns.defaults());
	}

	public boolean usesSavedPrices(JournalEntry entry) {
		return usesSavedPrices(entry, settings());
	}

	private static boolean usesSavedPrices(JournalEntry entry, MoneySettings settings) {
		return settings.oldShafts() == OldShafts.THAT_DAY && entry.prices() != null && !entry.prices().isEmpty();
	}

	// shutdown not shutdownNow, queued config saves must still run
	public void close() {
		if (feed != null) feed.close();
		io.shutdown();
		try {
			if (!io.awaitTermination(5, TimeUnit.SECONDS)) io.shutdownNow();
		} catch (InterruptedException e) {
			io.shutdownNow();
			Thread.currentThread().interrupt();
		}
	}

	// config saves queue here too, behind a price fetch
	public void run(Runnable task) {
		try {
			io.execute(task);
		} catch (RejectedExecutionException e) {
			// closing
			refreshing.set(false);
		}
	}
}
