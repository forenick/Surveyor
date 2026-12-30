package dev.skysurveyor.progression;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import dev.skysurveyor.ability.AbilityTimer;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Threads;

// gear isn't thread safe, so all the worker needs is copied on the client thread first
public final class ProgressionRows {
	public enum State {
		LOADING,
		NO_PRICES,
		READY,
		FAILED
	}

	private final ExecutorService worker = Threads.single("Surveyor progression");
	private final Executor client;
	private final LiveSettings settings;
	private final LiveGuide guide;
	private final LiveMoney money;
	private final Supplier<Gear> gear;
	private final IntSupplier gearChanges;
	private final Supplier<Goal> goal;
	private final Supplier<AbilityTimer.View> ability;
	private final Supplier<Set<String>> running;
	private Inputs built;
	private boolean pending;
	private boolean chart;
	private boolean charted;
	private State state = State.LOADING;
	private ProgressionList.Result last = ProgressionList.Result.EMPTY;
	private int version;

	public ProgressionRows(Executor client, LiveSettings settings, LiveGuide guide, LiveMoney money, Supplier<Gear> gear, IntSupplier gearChanges,
			Supplier<Goal> goal, Supplier<AbilityTimer.View> ability, Supplier<Set<String>> running) {
		this.client = client;
		this.settings = settings;
		this.guide = guide;
		this.money = money;
		this.gear = gear;
		this.gearChanges = gearChanges;
		this.goal = goal;
		this.ability = ability;
		this.running = running;
	}

	private record Inputs(int guide, int prices, int gear, MoneySettings.UpgradePrice side, String goal, int goalTier, String ability, Set<String> running) {
	}

	public State state() {
		return state;
	}

	public ProgressionList.Result result() {
		return last;
	}

	public int version() {
		return version;
	}

	// on while the Upgrades page is open
	public void chart(boolean on) {
		chart = on;
	}

	public boolean charted() {
		return charted;
	}

	// a guide that is being worked out again brings new numbers, building before that is for nothing
	public void refresh() {
		if (pending || guide.pending()) return;
		MoneySettings.UpgradePrice side = settings.get().money().upgradePrices();
		Goal goal = this.goal.get();
		AbilityTimer.View ability = this.ability.get();
		Inputs now = new Inputs(guide.version(), money.priceChanges(), gearChanges.getAsInt(), side, goal == null ? null : goal.id(),
				goal == null ? -1 : goal.tier(), ability == null ? null : ability.ability(), Set.copyOf(running.get()));
		boolean withChart = chart;
		if (now.equals(built) && (charted || !withChart || state != State.READY)) return;
		Gear gear = this.gear.get();
		YourNumbers numbers = guide.cachedNumbers();
		if (gear == null || numbers == null) {
			guide.refresh();
			set(State.LOADING, now);
			return;
		}
		PriceRules rules = money.rules();
		Map<String, Double> gems = RowsBuild.gemPrices(rules);
		if (gems.isEmpty()) {
			set(State.NO_PRICES, now);
			return;
		}
		RowsBuild.Snapshot s = RowsBuild.snapshot(gear, numbers, guide.cachedTunnel(), now.ability(), gems, side, goal, now.running(), money.book(),
				money.allItemIds(), money.tiers(), money.uses(), System.currentTimeMillis());
		pending = true;
		try {
			CompletableFuture.supplyAsync(() -> Guard.get("progression rows", () -> RowsBuild.build(s, withChart), () -> null), worker)
					.whenComplete((result, error) -> client.execute(() -> Guard.run("progression rows landed", () -> land(now, result, withChart))));
		} catch (RejectedExecutionException e) {
			pending = false;
		}
	}

	private void set(State value, Inputs now) {
		if (state == value && built != null) {
			built = now;
			return;
		}
		state = value;
		built = now;
		last = ProgressionList.Result.EMPTY;
		version++;
	}

	private void land(Inputs now, ProgressionList.Result result, boolean withChart) {
		pending = false;
		charted = withChart;
		built = now;
		state = result == null ? State.FAILED : State.READY;
		if (result != null) last = result;
		version++;
	}

	public void close() {
		worker.shutdownNow();
	}
}
