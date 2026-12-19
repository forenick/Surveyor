package dev.skysurveyor.calc;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.Patches;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Valuer;
import dev.skysurveyor.settings.CalculatorSettings;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.util.Guard;

public final class LiveGuide {
	private static final long AGE_MILLIS = 3_600_000;

	private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Surveyor guide");
		thread.setDaemon(true);
		return thread;
	});
	private final Executor client;
	private Inputs built;
	private long builtAt;
	private boolean pending;
	private Built last;
	private int version;
	private volatile int asked;
	private Built checking;
	private Unsure unsure = Unsure.NONE;
	private TableChecks checks = TableChecks.NONE;
	private int checksVersion;
	// worker only, money cache isn't
	private boolean failed;
	private final Map<JournalEntry, ShaftValue> values = new IdentityHashMap<>();
	private final Map<MiningEntry, Double> outside = new IdentityHashMap<>();
	private int valuedAt = -1;
	private JournalEntry valuedFirst;
	private MiningEntry valuedFirstMining;

	public LiveGuide(Executor client) {
		this.client = client;
	}

	public static StatsRange range() {
		return Surveyor.SETTINGS.get().calculator().range();
	}

	public static void range(StatsRange value) {
		Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withRange(value)));
	}

	public YourNumbers numbers() {
		refresh();
		return cachedNumbers();
	}

	public ShaftModel.Guide guide() {
		refresh();
		return cachedGuide();
	}

	public YourNumbers cachedNumbers() {
		return last == null ? null : last.numbers;
	}

	public ShaftModel.Guide cachedGuide() {
		return last == null ? null : last.guide;
	}

	public ShaftModel.Guide verdictGuide() {
		return failed ? null : cachedGuide();
	}

	public TunnelNumbers cachedTunnel() {
		return last == null ? TunnelNumbers.NONE : last.tunnel;
	}

	public PastShafts.Check cachedPast() {
		return last == null ? PastShafts.Check.NONE : last.past;
	}

	public Double cachedMade() {
		return last == null ? null : last.made;
	}

	public Set<String> cachedMeasured() {
		return last == null ? Set.of() : last.measured;
	}

	public Double cachedColdPace() {
		return last == null ? null : FreezeClock.guidePrior(last.numbers, last.journalCold);
	}

	public Long freezeIn(Shaft shaft, long now) {
		if (shaft == null) return null;
		Long at = FreezeClock.freezeAt(shaft.coldSteps(), cachedColdPace());
		return at == null ? null : Math.max(0, shaft.enteredAt() + at - now);
	}

	public GuideRun.Setup cachedSetup() {
		return last == null ? null : last.setup;
	}

	public Read cachedRead() {
		return last == null ? null : last.read;
	}

	public GuideProgress cachedProgress() {
		return last == null ? GuideProgress.DONE : last.progress;
	}

	public Unsure unsure() {
		check();
		return failed || checking != last ? Unsure.NONE : unsure;
	}

	public TableChecks checks() {
		check();
		return failed || checking != last ? TableChecks.NONE : checks;
	}

	private void check() {
		Built of = last;
		if (failed || of == null || of.redraw == null || checking == of || pending) return;
		checking = of;
		unsure = Unsure.NONE;
		checks = TableChecks.NONE;
		int at = asked;
		try {
			CompletableFuture.supplyAsync(() -> Guard.get("calculator checks", () -> checked(of, () -> asked != at), () -> null), worker)
					.whenComplete((found, error) -> client.execute(() -> Guard.run("calculator checks landed", () -> landChecks(of, found, asked != at))));
		} catch (RejectedExecutionException e) {
			checks = TableChecks.NONE;
		}
	}

	private static Checked checked(Built of, BooleanSupplier stop) {
		Unsure unsure = Unsure.find(of.redraw, of.table, stop);
		TableChecks checks = unsure == null ? null : TableChecks.find(of.redraw, of.table, of.before, stop);
		return checks == null ? null : new Checked(unsure, checks);
	}

	private void landChecks(Built of, Checked found, boolean stopped) {
		if (checking != of || stopped) return;
		unsure = found == null ? Unsure.NONE : found.unsure();
		checks = found == null ? TableChecks.NONE : found.checks();
		if (!unsure.cells().isEmpty() || checks != TableChecks.NONE) checksVersion++;
	}

	public int checksVersion() {
		return checksVersion;
	}

	public int version() {
		return version;
	}

	public boolean failed() {
		return failed;
	}

	record Inputs(int entries, JournalEntry firstEntry, int mining, MiningEntry firstMining, int breaks, BreakEntry firstBreak,
			int changes, int views, Map<String, Double> typed, KeyLoot keyLoot, StatsRange range, Fiesta.State fiesta, int minedShafts, String spawnGem,
			AverageSpawn averageSpawn, int moneyChanges, long breakAfter, LeftOut leftOut, Map<Long, Long> ends) {
	}

	record Snapshot(Inputs inputs, long millis, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks,
			PriceRules rules, GuideRun.Setup setup, SessionBook ends) {
	}

	record Built(YourNumbers numbers, ShaftModel.Guide guide, PastShafts.Check past, Set<String> measured, GuideProgress progress,
			Double journalCold, GuideRun.Setup setup, Read read, TunnelNumbers tunnel, Double made, Redraw redraw, Redraw.Table table, Supplier<Redraw.Table> before) {
	}

	private record Checked(Unsure unsure, TableChecks checks) {
	}

	public record Read(int entries, int mining, int breaks) {
	}

	public void refresh() {
		if (pending) return;
		JournalRun journal = Surveyor.JOURNAL;
		CalculatorSettings settings = Surveyor.SETTINGS.get().calculator();
		SessionBook ends = journal.sessionBook();
		Inputs now = new Inputs(journal.entryCount(), journal.firstEntry(), journal.miningCount(), journal.firstMining(), journal.breakCount(),
				journal.firstBreak(), Surveyor.MONEY.priceChanges(), journal.views(), settings.typed(), settings.keyLoot(), settings.range(), Surveyor.fiestaState(),
				settings.minedShafts().count(), settings.spawnGem(), settings.averageSpawn(), Surveyor.MONEY.changes(),
				Surveyor.SETTINGS.get().journal().tracking().breakMillis(), settings.leftOutOrNone(), ends.ends());
		long millis = System.currentTimeMillis();
		boolean aged = settings.range() == StatsRange.LAST_7_DAYS && millis - builtAt >= AGE_MILLIS;
		if (!aged && now.equals(built)) return;
		Patches.Patch patch = Patches.defaults().newest();
		GuideRun.Setup setup = new GuideRun.Setup(now.typed(), now.keyLoot(), now.range(), now.minedShafts(), now.spawnGem(), now.fiesta(), millis,
				patch == null ? 0 : patch.startMillis(), now.averageSpawn(), now.leftOut());
		Snapshot snapshot = new Snapshot(now, millis, journal.entries(), journal.mining(0), journal.breaks(), Surveyor.MONEY.rules(), setup, ends);
		LiveMoney money = Surveyor.MONEY;
		pending = true;
		asked++;
		try {
			CompletableFuture.supplyAsync(() -> Guard.get("guide build", () -> build(snapshot, money), () -> null), worker)
					.whenComplete((result, error) -> client.execute(() -> Guard.run("guide landed", () -> land(snapshot, result))));
		} catch (RejectedExecutionException e) {
			pending = false;
		}
	}

	void land(Snapshot snapshot, Built result) {
		pending = false;
		built = snapshot.inputs();
		builtAt = snapshot.millis();
		failed = result == null;
		if (result != null) last = result;
		version++;
	}

	Built build(Snapshot s, LiveMoney money) {
		Inputs in = s.inputs();
		JournalEntry first = s.entries().isEmpty() ? null : s.entries().getFirst();
		MiningEntry firstMining = s.mining().isEmpty() ? null : s.mining().getFirst();
		if (in.changes() != valuedAt || first != valuedFirst || firstMining != valuedFirstMining) {
			values.clear();
			outside.clear();
			valuedAt = in.changes();
			valuedFirst = first;
			valuedFirstMining = firstMining;
		}
		PriceRules rules = s.rules();
		Valuer fresh = money.freshValuer();
		// null values are cached too
		Function<JournalEntry, ShaftValue> value = entry -> {
			if (values.containsKey(entry)) return values.get(entry);
			ShaftValue worth = fresh.value(entry);
			values.put(entry, worth);
			return worth;
		};
		Set<MiningEntry> saved = Collections.newSetFromMap(new IdentityHashMap<>());
		saved.addAll(s.mining());
		Function<MiningEntry, Double> total = entry -> {
			if (outside.containsKey(entry)) return outside.get(entry);
			Double worth = fresh.total(entry);
			if (saved.contains(entry)) outside.put(entry, worth);
			return worth;
		};
		GuideRun.Result run = GuideRun.run(s.entries(), s.mining(), s.breaks(), s.setup(), value, total, rules);
		YourNumbers numbers = run.numbers();
		GuideProgress progress = GuideProgress.of(run.input(), run.learned(), GameData.defaults());
		ShaftModel.Guide guide = run.guide();
		List<JournalEntry> teaching = in.leftOut().teaching(s.entries());
		Set<String> measured = teaching.stream().filter(e -> Learner.mined(e, GameData.defaults())).map(JournalEntry::shaftType)
				.collect(Collectors.toUnmodifiableSet());
		return new Built(numbers, guide, PastShafts.check(s.entries(), money.todayValuer()::value, guide, numbers,
				GameData.defaults()), measured, progress, FreezeClock.prior(teaching), s.setup(),
				new Read(s.entries().size(), s.mining().size(), s.breaks().size()), run.tunnel(),
				made(s.entries(), s.mining(), s.breaks(), in.breakAfter(), s.ends(), in.range(), s.millis(), money.sessionMoney(valuer(value, total))),
				new Redraw(run.input(), s.setup().keyLoot(), rules), run.table(),
				() -> GuideRun.beforeNewest(s.entries(), s.mining(), s.breaks(), s.setup(), value, total, rules));
	}

	static Double made(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, long breakAfter, SessionBook ends, StatsRange range,
			long millis, SessionMoney money) {
		return money.of(range.sessions(JournalStats.sessions(entries, mining, breaks, breakAfter, ends), millis)).perHour();
	}

	static Valuer valuer(Function<JournalEntry, ShaftValue> value, Function<MiningEntry, Double> total) {
		return Valuer.ofNets(entry -> MoneyStats.net(value.apply(entry)), entry -> {
			ShaftValue worth = value.apply(entry);
			return worth == null ? null : worth.rare();
		}, total);
	}

	static ShaftModel.Guide run(YourNumbers numbers, PriceRules rules) {
		if (rules == null) return null;
		Map<String, Double> prices = new HashMap<>();
		for (GameData.Gem gem : GameData.defaults().gems()) {
			Double perFine = rules.gemPerFine(ShaftValue.Part.MINED, gem.name());
			if (perFine != null) prices.put(gem.code(), perFine);
		}
		if (prices.isEmpty()) return null;
		Map<String, Double> keys = new HashMap<>();
		for (CorpseType type : CorpseType.KEY_LOOT) {
			Double key = rules.key(CorpseType.key(type.label()));
			if (key != null) keys.put(type.label(), key);
		}
		return ShaftModel.run(numbers, prices, rules.campfireCost(), keys, GameData.defaults());
	}

	static YourNumbers withKeyLoot(YourNumbers numbers, PriceRules rules, KeyLoot choice) {
		YourNumbers.Num own = numbers.num(NumberId.KEY_LOOT);
		if (own.source() == YourNumbers.Source.SET) return numbers;
		if (choice == KeyLoot.OWN && own.source() == YourNumbers.Source.TRACKED) return numbers;
		double value = choice == KeyLoot.PRISTINE_ONLY ? 0 : wiki(rules, numbers.get(NumberId.EXTRA_ROLL), choice == KeyLoot.COMMON);
		return numbers.withNum(NumberId.KEY_LOOT, new YourNumbers.Num(value, YourNumbers.Source.CALCULATED, own.tracked(), own.basis(), own.basisText(), null,
				choice == KeyLoot.OWN ? own.rejected() : null));
	}

	public static double wiki(PriceRules rules, double extraRoll, boolean common) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(CorpseType.UMBER.label());
		return CorpseLootTable.value(table, row -> {
			if (common && table.rare(row)) return 0.0;
			Double each = rules.each(ShaftValue.Part.CORPSES, row.name());
			return each != null ? each : rules.sell(ShaftValue.Part.CORPSES, row.id());
		}, extraRoll).worth();
	}

	public void close() {
		worker.shutdownNow();
	}
}
