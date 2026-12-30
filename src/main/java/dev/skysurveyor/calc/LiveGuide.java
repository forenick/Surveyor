package dev.skysurveyor.calc;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import dev.skysurveyor.data.Patches;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.Valuer;
import dev.skysurveyor.settings.CalculatorSettings;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Threads;

public final class LiveGuide {
	private static final long AGE_MILLIS = 3_600_000;

	private final ExecutorService worker = Threads.single("Surveyor guide");
	private final Executor client;
	private final JournalRun journal;
	private final LiveSettings config;
	private final LiveMoney money;
	private final Supplier<Fiesta.State> fiesta;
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
	private boolean failed;
	// these are only for the worker, LiveMoney's own cache belongs to the client thread
	private final Map<JournalEntry, ShaftValue> values = new IdentityHashMap<>();
	private final Map<MiningEntry, Double> outside = new IdentityHashMap<>();
	private int valuedAt = -1;
	private JournalEntry valuedFirst;
	private MiningEntry valuedFirstMining;

	public LiveGuide(Executor client, JournalRun journal, LiveSettings config, LiveMoney money, Supplier<Fiesta.State> fiesta) {
		this.client = client;
		this.journal = journal;
		this.config = config;
		this.money = money;
		this.fiesta = fiesta;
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

	public boolean pending() {
		return pending;
	}

	public boolean failed() {
		return failed;
	}

	record Inputs(int entries, JournalEntry firstEntry, int mining, MiningEntry firstMining, int breaks, BreakEntry firstBreak,
			int changes, int views, Map<String, Double> typed, KeyLoot keyLoot, StatsRange range, Fiesta.State fiesta, int minedShafts, String spawnGem,
			AverageSpawn averageSpawn, int moneyChanges, long breakAfter, LeftOut leftOut, Map<Long, Long> ends, boolean fractionalTicks, boolean openMetal) {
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
		CalculatorSettings settings = config.get().calculator();
		SessionBook ends = journal.sessionBook();
		Inputs now = new Inputs(journal.entryCount(), journal.firstEntry(), journal.miningCount(), journal.firstMining(), journal.breakCount(),
				journal.firstBreak(), money.priceChanges(), journal.views(), settings.typed(), settings.keyLoot(), settings.range(), fiesta.get(),
				settings.minedShafts().count(), settings.spawnGem(), settings.averageSpawn(), money.changes(),
				config.get().journal().tracking().breakMillis(), settings.leftOutOrNone(), ends.ends(), settings.countsFractionalTicks(), settings.opensMetal());
		long millis = System.currentTimeMillis();
		boolean aged = settings.range() == StatsRange.LAST_7_DAYS && millis - builtAt >= AGE_MILLIS;
		if (!aged && now.equals(built)) return;
		Patches.Patch patch = Patches.defaults().newest();
		GuideRun.Setup setup = new GuideRun.Setup(now.typed(), now.keyLoot(), now.range(), now.minedShafts(), now.spawnGem(), now.fiesta(), millis,
				patch == null ? 0 : patch.startMillis(), now.averageSpawn(), now.leftOut(), now.fractionalTicks(), now.openMetal());
		Snapshot snapshot = new Snapshot(now, millis, journal.entries(), journal.mining(0), journal.breaks(), money.rules(), setup, ends);
		pending = true;
		asked++;
		try {
			CompletableFuture.supplyAsync(() -> Guard.get("guide build", () -> build(snapshot), () -> null), worker)
					.whenComplete((result, error) -> client.execute(() -> Guard.run("guide landed", () -> land(snapshot, result))));
		} catch (RejectedExecutionException e) {
			pending = false;
		}
	}

	void land(Snapshot snapshot, Built result) {
		pending = false;
		// also after a failed build, or it would run again every tick
		built = snapshot.inputs();
		builtAt = snapshot.millis();
		failed = result == null;
		if (result != null) last = result;
		version++;
	}

	Built build(Snapshot s) {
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
		// null = no price, that's kept too, so computeIfAbsent won't do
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
			// the learner also prices one-item entries it makes itself, those would only pile up in here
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
				GuideRun.made(s.entries(), s.mining(), s.breaks(), in.breakAfter(), s.ends(), in.range(), s.millis(), money.sessionMoney(GuideRun.valuer(value, total))),
				new Redraw(run.input(), s.setup().keyLoot(), s.setup().openMetal(), rules), run.table(),
				() -> GuideRun.beforeNewest(s.entries(), s.mining(), s.breaks(), s.setup(), value, total, rules));
	}

	public void close() {
		worker.shutdownNow();
	}
}
