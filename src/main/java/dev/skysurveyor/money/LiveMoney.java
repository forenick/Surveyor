package dev.skysurveyor.money;

import java.nio.file.Path;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.google.gson.JsonObject;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.SkyblockItems;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.review.ReviewSource;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;

public final class LiveMoney {
	static final long SNAPSHOT_MAX_AGE = 60 * 60_000L;
	public static final long BAZAAR_MAX_AGE = PriceFeed.BAZAAR_MAX_AGE;
	public static final long BINS_MAX_AGE = PriceFeed.BINS_MAX_AGE;

	private final Executor io;
	private final AtomicBoolean refreshing = new AtomicBoolean();
	private final AtomicInteger changes = new AtomicInteger();
	// apart from changes: leaving a shaft out redraws the screens but keeps the value caches
	private final AtomicInteger excludedChanges = new AtomicInteger();
	private final LiveSettings config;
	private volatile Consumer<JsonObject> election = json -> {
	};
	private volatile Consumer<String> priceStatus = text -> {
	};
	private volatile PriceFeed feed;
	// client thread, saved entries only: these keep every entry until prices or settings change
	private final Map<JournalEntry, ShaftValue> values = new IdentityHashMap<>();
	private final Map<MiningEntry, List<ShaftValue.Line>> miningValues = new IdentityHashMap<>();
	private final Map<JournalEntry, ShaftValue> untaxedValues = new IdentityHashMap<>();
	private final Map<MiningEntry, List<ShaftValue.Line>> untaxedMining = new IdentityHashMap<>();
	private int valuesAt = -1;
	private Shaft liveShaft;
	private int liveVersion;
	private int liveAt = -1;
	private ShaftValue liveValue;
	private volatile Excluded excluded = Excluded.NONE;
	// null = not loaded yet, or broken and couldn't be moved aside, then nothing may overwrite it
	private volatile Path excludedFile;
	private volatile RngMeter meter = RngMeter.NONE;
	private volatile Path meterFile;
	private final AtomicReference<List<ConsumableUse>> uses = new AtomicReference<>(List.of());
	private final AtomicInteger usesChanges = new AtomicInteger();
	private volatile JsonLinesFile<ConsumableUse> usesFile;
	private final ConsumableLog log = new ConsumableLog();
	private final AtomicReference<List<Sale>> sales = new AtomicReference<>(List.of());
	private final AtomicInteger salesChanges = new AtomicInteger();
	private volatile JsonLinesFile<Sale> salesFile;
	private final VanguardSales vanguard = new VanguardSales(TextPatterns.defaults());
	private volatile SpendAt spendAt;

	private record SpendAt(int changes, int uses, int sales, Spend spend) {
	}

	private final Valuer cachedUntaxed = Valuer.of(this::untaxed, this::untaxedLines);
	private final Valuer cached = new Valuer() {
		@Override
		public ShaftValue value(JournalEntry entry) {
			return LiveMoney.this.value(entry);
		}

		@Override
		public List<ShaftValue.Line> lines(MiningEntry entry) {
			return LiveMoney.this.lines(entry);
		}

		@Override
		public Valuer untaxed() {
			return taxed() ? cachedUntaxed : null;
		}

		@Override
		public boolean ironman() {
			return settings().isIronman();
		}
	};

	public LiveMoney(LiveSettings config, Executor io) {
		this.config = config;
		this.io = io;
		config.onChange((before, after) -> {
			if (!after.money().equals(before.money())) changes.incrementAndGet();
		});
	}

	// config.start() goes first, reloadIfChanged() does nothing before it
	public void start(Path folder, String version, Supplier<Set<String>> skinIds) {
		feed = new PriceFeed(folder, version);
		feed.onStatus(text -> priceStatus.accept(text));
		io.execute(() -> {
			feed.skinIds(skinIds.get());
			config.reloadIfChanged();
			feed.loadCache();
			ItemNames.use(itemNames());
			changes.incrementAndGet();
		});
		JsonLinesFile<ConsumableUse> consumables = new JsonLinesFile<>(folder.resolve(ConsumableUse.FILE), ConsumableUse.class,
				ConsumableUse::complete, io);
		usesFile = consumables;
		// queue the load before any append, else a new line is read back and counts twice
		consumables.load().thenAccept(read -> {
			if (read.isEmpty()) return;
			uses.updateAndGet(added -> concat(read, added));
			usesChanges.incrementAndGet();
		});
		JsonLinesFile<Sale> sold = new JsonLinesFile<>(folder.resolve(Sale.FILE), Sale.class, Sale::complete, io);
		salesFile = sold;
		sold.load().thenAccept(read -> {
			if (read.isEmpty()) return;
			sales.updateAndGet(added -> concat(read, added));
			salesChanges.incrementAndGet();
		});
		Path file = folder.resolve(Excluded.FILE);
		io.execute(() -> {
			Excluded read = SmallFile.read(file, Excluded::fromJson, Excluded.NONE, "excluded shafts");
			if (read == null) return;
			excluded = read;
			excludedFile = file;
			excludedChanges.incrementAndGet();
		});
		Path meterPath = folder.resolve(RngMeter.FILE);
		io.execute(() -> {
			RngMeter read = SmallFile.read(meterPath, RngMeter::fromJson, RngMeter::toJson, RngMeter.NONE, "RNG meter");
			if (read == null) return;
			meter = read;
			meterFile = meterPath;
			changes.incrementAndGet();
		});
	}

	// null until the file is read, or a menu read before that would overwrite it
	public RngMeter meter() {
		return meterFile == null ? null : meter;
	}

	void meter(RngMeter read) {
		Path file = meterFile;
		if (file == null || read.equals(meter)) return;
		boolean coins = !read.sameCoins(meter);
		meter = read;
		if (coins) changes.incrementAndGet();
		io.execute(() -> SmallFile.write(file, read.toJson()));
	}

	public Excluded excluded() {
		return excluded;
	}

	public SessionMoney sessionMoney() {
		return sessionMoney(cached);
	}

	public SessionMoney sessionMoney(Valuer valuer) {
		return new SessionMoney(valuer, excluded, spend());
	}

	public Spend spend() {
		int now = changes.get();
		int added = usesChanges.get();
		int sold = salesChanges.get();
		SpendAt at = spendAt;
		if (at != null && at.changes() == now && at.uses() == added && at.sales() == sold) return at.spend();
		PriceBook book = book();
		MoneySettings settings = settings();
		Spend spend = Spend.of(uses.get(), settings, book.isEmpty() ? null : book::get).withSales(Sales.of(sales.get(), settings));
		spendAt = new SpendAt(now, added, sold, spend);
		return spend;
	}

	public List<Sale> sales(long session) {
		return sales.get().stream().filter(sale -> sale.session() == session).toList();
	}

	public void onShaftLeft(JournalEntry entry) {
		vanguard.onShaftLeft(entry);
	}

	public boolean readsTradeMenu(String title) {
		return settings().vanguardSalesOn() && vanguard.isMenu(title);
	}

	public boolean onTradeMenu(String title, List<VanguardSales.Item> items) {
		return vanguard.onMenu(title, items);
	}

	public void onTradeChat(String legacy, long at) {
		MoneySettings settings = settings();
		Sale sale = vanguard.onChat(legacy, at, settings.vanguardSalesOn() ? settings.vanguardMinutes() : 0, item -> {
			PriceRules rules = rules();
			return rules == null ? null : rules.each(item);
		});
		JsonLinesFile<Sale> file = salesFile;
		if (sale == null || file == null) return;
		sales.updateAndGet(had -> concat(had, List.of(sale)));
		salesChanges.incrementAndGet();
		file.append(sale);
	}

	public List<ConsumableUse> uses() {
		return uses.get();
	}

	public List<ConsumableUse> uses(long session) {
		return uses.get().stream().filter(use -> use.session() == session).toList();
	}

	public void used(Consumable consumable, long at, boolean splash, Long session) {
		var book = book();
		save(log.used(consumable, at, splash, PriceRules.saved(consumable, splash, book::get), session));
	}

	public void tickConsumables(Long session, Predicate<Consumable> running) {
		for (ConsumableUse use : log.tick(session, running)) save(use);
	}

	private void save(ConsumableUse use) {
		JsonLinesFile<ConsumableUse> file = usesFile;
		if (use == null || file == null) return;
		uses.updateAndGet(had -> concat(had, List.of(use)));
		usesChanges.incrementAndGet();
		file.append(use);
	}

	private static <T> List<T> concat(List<T> a, List<T> b) {
		List<T> all = new ArrayList<>(a);
		all.addAll(b);
		return List.copyOf(all);
	}

	// for a thread of its own, nothing in it changes. valuer() is for the client thread
	public ReviewSource reviewSource(double yellowUpTo) {
		PriceBook book = book();
		return new ReviewSource(prices(book), settings(), ids(), excluded, uses.get(), sales.get(), yellowUpTo);
	}

	public Valuer valuer() {
		return cached;
	}

	public Valuer freshValuer() {
		return valuation(settings());
	}

	public Valuer todayValuer() {
		return valuation(settings().withOldShafts(MoneySettings.OldShafts.TODAY));
	}

	public boolean canExclude(JournalEntry entry) {
		return excludedFile != null && Excluded.canExclude(entry);
	}

	public void toggleExcluded(JournalEntry entry) {
		if (Excluded.canExclude(entry)) setExcluded(List.of(entry), !excluded.has(entry));
	}

	public void setExcluded(List<JournalEntry> entries, boolean out) {
		Path file = excludedFile;
		if (file == null) return;
		Excluded now = excluded;
		for (JournalEntry entry : entries) {
			if (Excluded.canExclude(entry) && now.has(entry) != out) now = now.toggle(entry);
		}
		if (now == excluded) return;
		Excluded saved = now;
		excluded = saved;
		excludedChanges.incrementAndGet();
		io.execute(() -> SmallFile.write(file, saved.toJson()));
	}

	public void refresh() {
		if (feed == null || !refreshing.compareAndSet(false, true)) return;
		io.execute(() -> {
			try {
				MoneySettings settings = settings();
				PriceBook book = feed.book();
				config.reloadIfChanged();
				long now = System.currentTimeMillis();
				Map<String, String> tiers = feed.tiers();
				if (feed.stale(now)) feed.fetchStale(now);
				if (feed.tiers() != tiers) ItemNames.use(itemNames());
				if (!settings().equals(settings) || feed.book() != book || feed.tiers() != tiers) changes.incrementAndGet();
				JsonObject mayor = feed.fetchElection(now);
				if (mayor != null) Guard.run("election", () -> election.accept(mayor));
			} finally {
				refreshing.set(false);
			}
		});
	}

	public void onPriceStatus(Consumer<String> listener) {
		priceStatus = listener;
	}

	public String lastPriceFailure() {
		PriceFeed now = feed;
		return now == null ? null : now.lastFailure();
	}

	public void onElection(Consumer<JsonObject> listener) {
		election = listener;
	}

	public void onEvent(ShaftEvent event) {
		if (event instanceof ShaftEvent.ShaftEntered) refresh();
	}

	public int changes() {
		return changes.get() + excludedChanges.get() + usesChanges.get() + salesChanges.get();
	}

	public int priceChanges() {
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

	public PriceRules rules() {
		PriceBook book = book();
		return book.isEmpty() ? null : new PriceRules(prices(book), settings(), ids(), TextPatterns.defaults());
	}

	public Map<String, String> allItemIds() {
		Map<String, String> out = new HashMap<>(feed == null ? Map.of() : feed.names());
		out.putAll(SkyblockItems.defaults().ids());
		return out;
	}

	public Map<String, String> tiers() {
		return feed == null ? Map.of() : feed.tiers();
	}

	public Map<String, String> models() {
		return feed == null ? Map.of() : feed.models();
	}

	public Map<String, List<String>> skins() {
		return feed == null ? Map.of() : feed.skins();
	}

	public ItemIds ids() {
		return ItemIds.bundled(feed == null ? Map.of() : feed.names());
	}

	private ItemNames itemNames() {
		ItemIds ids = ids();
		Map<String, String> tiers = feed.tiers();
		return new ItemNames(name -> {
			String id = ids.id(name);
			return id == null ? null : tiers.get(id);
		});
	}

	public JournalEntry withPrices(JournalEntry entry) {
		ShaftValue.Prices prices = forSnapshot(book(), entry.endedAt());
		if (prices == null) return entry.withPrices(Map.of());
		return entry.withPrices(ShaftValue.snapshot(entry, prices, settings(), ids(), TextPatterns.defaults()));
	}

	public MiningEntry withPrices(MiningEntry entry) {
		ShaftValue.Prices prices = forSnapshot(book(), entry.at());
		if (prices == null) return entry.withPrices(Map.of());
		return entry.withPrices(MiningValue.snapshot(entry, prices, settings(), ids(), TextPatterns.defaults()));
	}

	static boolean freshForSnapshot(PriceBook book, long end) {
		return book.hasBazaar() && end - book.bazaarAt() <= SNAPSHOT_MAX_AGE;
	}

	// with old BINs only Bazaar items are saved: book.get() would save an auction item
	// with just its NPC price, and the shaft would keep that
	static ShaftValue.Prices forSnapshot(PriceBook book, long end) {
		if (!freshForSnapshot(book, end)) return null;
		if (end - book.binsAt() <= SNAPSHOT_MAX_AGE) return book::get;
		return id -> {
			ItemPrice price = book.get(id);
			return price == null || !price.onBazaar() ? null : new ItemPrice(price.buyOrder(), price.sellOffer(), null, price.npcSell());
		};
	}

	public ShaftValue value(JournalEntry entry) {
		return cached(values, entry, e -> compute(e, settings()));
	}

	private ShaftValue untaxed(JournalEntry entry) {
		MoneySettings untaxed = untaxedSettings();
		return untaxed == null ? value(entry) : cached(untaxedValues, entry, e -> compute(e, untaxed));
	}

	private List<ShaftValue.Line> untaxedLines(MiningEntry entry) {
		MoneySettings untaxed = untaxedSettings();
		return untaxed == null ? lines(entry) : cached(untaxedMining, entry, e -> computeLines(e, untaxed));
	}

	private boolean taxed() {
		return untaxedSettings() != null;
	}

	private MoneySettings untaxedSettings() {
		return Valuation.untaxedSettings(settings());
	}

	// containsKey, because null (no prices yet) is a cached answer too
	private <K, V> V cached(Map<K, V> map, K key, Function<K, V> compute) {
		clearIfChanged();
		if (map.containsKey(key)) return map.get(key);
		V value = compute.apply(key);
		map.put(key, value);
		return value;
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

	private List<ShaftValue.Line> lines(MiningEntry entry) {
		return cached(miningValues, entry, e -> computeLines(e, settings()));
	}

	private List<ShaftValue.Line> computeLines(MiningEntry entry, MoneySettings settings) {
		return valuation(settings).lines(entry);
	}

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

	private ShaftValue compute(JournalEntry entry) {
		return compute(entry, settings());
	}

	private ShaftValue compute(JournalEntry entry, MoneySettings settings) {
		return valuation(settings).value(entry);
	}

	private Valuation valuation(MoneySettings settings) {
		PriceBook book = book();
		return new Valuation(prices(book), settings, ids());
	}

	private ShaftValue.Prices prices(PriceBook book) {
		if (book.isEmpty()) return null;
		ShaftValue.Prices prices = book::get;
		return prices.withMeter(counted());
	}

	public Valuation recording(Map<String, ItemPrice> prices, Map<String, String> names) {
		PriceBook book = book();
		return new Valuation(book.isEmpty() ? null : recorded(book, prices), settings(), recordedIds(names));
	}

	public PriceRules recordingRules(Map<String, ItemPrice> prices, Map<String, String> names) {
		PriceBook book = book();
		return book.isEmpty() ? null : new PriceRules(recorded(book, prices), settings(), recordedIds(names), TextPatterns.defaults());
	}

	private ShaftValue.Prices recorded(PriceBook book, Map<String, ItemPrice> prices) {
		ShaftValue.Prices noted = id -> {
			ItemPrice price = book.get(id);
			if (price != null) prices.put(id, price);
			return price;
		};
		return noted.withMeter(counted());
	}

	private RngMeter counted() {
		return settings().countsMeter() ? meter : RngMeter.NONE;
	}

	private ItemIds recordedIds(Map<String, String> names) {
		Map<String, String> fetched = feed == null ? Map.of() : feed.names();
		return ItemIds.bundled(new AbstractMap<>() {
			@Override
			public String get(Object name) {
				String id = fetched.get(name);
				if (id != null) names.put((String) name, id);
				return id;
			}

			@Override
			public Set<Map.Entry<String, String>> entrySet() {
				return fetched.entrySet();
			}
		});
	}

	public boolean usesSavedPrices(JournalEntry entry) {
		return Valuation.usesSaved(entry.prices(), settings());
	}

	public SavedPrices savedPrices(SessionSummary session) {
		return SavedPrices.of(session, settings());
	}

	public int unwrittenLines() {
		return (usesFile == null ? 0 : usesFile.unwritten()) + (salesFile == null ? 0 : salesFile.unwritten());
	}

	public void close() {
		if (feed != null) feed.close();
		if (usesFile != null) usesFile.retry();
		if (salesFile != null) salesFile.retry();
	}
}
