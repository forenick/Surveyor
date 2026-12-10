package dev.skysurveyor.progression;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.FiestaScale;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Guard;

// the tab's rows, redone when the calculator, prices, gear or a mark moves. built on its own thread like LiveGuide
// everything the build reads is taken on the client thread first, gear isnt thread safe
public final class ProgressionRows {
	public enum State {
		// gear file or the calculator not in yet
		LOADING,
		// no gem prices, so no gains
		NO_PRICES,
		READY,
		// the build threw, the log says why
		FAILED
	}

	private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Surveyor progression");
		thread.setDaemon(true);
		return thread;
	});
	private final Executor client;
	// client thread from here
	private Inputs built;
	private boolean pending;
	private State state = State.LOADING;
	private ProgressionList.Result last = ProgressionList.Result.EMPTY;
	private int version;

	public ProgressionRows(Executor client) {
		this.client = client;
	}

	// goal = id + tier only, saved already doesnt move the rows
	private record Inputs(int guide, int prices, int gear, MoneySettings.UpgradePrice side, String goal, int goalTier) {
	}

	public State state() {
		return state;
	}

	// last built, EMPTY until then
	public ProgressionList.Result result() {
		return last;
	}

	// screens redraw when it moves
	public int version() {
		return version;
	}

	// cheap if nothing moved. client thread
	public void refresh() {
		if (pending) return;
		LiveProgression live = Surveyor.PROGRESSION;
		MoneySettings.UpgradePrice side = Surveyor.SETTINGS.get().money().upgradePrices();
		Goal goal = live.goal();
		Inputs now = new Inputs(Surveyor.GUIDE.version(), Surveyor.MONEY.priceChanges(), live.changes(), side, goal == null ? null : goal.id(),
				goal == null ? -1 : goal.tier());
		if (now.equals(built)) return;
		Gear gear = live.gear();
		YourNumbers numbers = Surveyor.GUIDE.cachedNumbers();
		if (gear == null || numbers == null) {
			// guide.version moves when it lands, so this runs again
			Surveyor.GUIDE.refresh();
			set(State.LOADING, now);
			return;
		}
		PriceRules rules = Surveyor.MONEY.rules();
		Map<String, Double> gems = gemPrices(rules);
		if (gems.isEmpty()) {
			set(State.NO_PRICES, now);
			return;
		}
		Snapshot s = snapshot(gear, numbers, gems, side, goal);
		pending = true;
		try {
			CompletableFuture.supplyAsync(() -> Guard.get("progression rows", () -> build(s), () -> null), worker)
					.whenComplete((result, error) -> client.execute(() -> Guard.run("progression rows landed", () -> land(now, result))));
		} catch (RejectedExecutionException e) {
			// closing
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

	private void land(Inputs now, ProgressionList.Result result) {
		pending = false;
		built = now;
		state = result == null ? State.FAILED : State.READY;
		if (result != null) last = result;
		version++;
	}

	private record Snapshot(YourNumbers numbers, Map<String, Double> gems, Upgrades all, Map<String, Owned.Answer> shaft,
			Map<String, Owned.Answer> tunnels, Map<String, Owned.Base> base, Map<String, String> owned, PriceBook book, UpgradePrices.Side side,
			Map<String, String> names, Map<String, String> tiers, Goal goal) {
	}

	private static Snapshot snapshot(Gear gear, YourNumbers numbers, Map<String, Double> gems, MoneySettings.UpgradePrice side, Goal goal) {
		long now = System.currentTimeMillis();
		Upgrades all = Upgrades.defaults();
		Owned owned = Owned.of(all, gear);
		Map<String, Owned.Answer> shaft = owned.all(Owned.Place.SHAFT, now);
		Map<String, Owned.Answer> tunnels = owned.all(Owned.Place.TUNNELS, now);
		Map<String, Owned.Base> base = new HashMap<>();
		Map<String, String> seen = new HashMap<>();
		for (Upgrades.Upgrade u : all.list()) {
			base.put(u.id(), Owned.base(gear, u, Owned.Place.SHAFT, now));
			// ur real item for the icon, when the answer names a slot
			Owned.Answer a = shaft.get(u.id());
			if (a == null || a.state() != Owned.State.HAS || !u.on().item() || a.from() == null) continue;
			Gear.Seen s = gear.slot(a.from(), now);
			if (s != null && s.item() != null) seen.put(u.id(), s.item().id());
		}
		return new Snapshot(numbers, gems, all, shaft, tunnels, base, seen, Surveyor.MONEY.book(),
				side == MoneySettings.UpgradePrice.BUY_ORDER ? UpgradePrices.Side.BUY_ORDER : UpgradePrices.Side.INSTA_BUY,
				Map.copyOf(Surveyor.MONEY.allItemIds()), Surveyor.MONEY.tiers(), goal);
	}

	// worker
	private static ProgressionList.Result build(Snapshot s) {
		GameData data = GameData.defaults();
		Upgrades.Game game = s.all().game();
		Fiesta.State fiesta = s.numbers().fiesta() == null ? null : s.numbers().fiesta().now();
		StatMap.Context start = game.start().withBoost(ProgressionList.boostLevel(s.all(), s.shaft()), game.start().boostGemSpeed());
		StatMap.Context context = start.withFiesta(fiesta == null ? 1 : FiestaScale.fortune(fiesta, data));
		Valued.Player player = new Valued.Player(s.numbers(), context, s.gems(), game, data);
		UpgradePrices prices = UpgradePrices.of(s.all(), s.book()::get, s.side());
		Map<String, String> byId = new HashMap<>();
		// first name wins, bundled ones are in too
		s.names().forEach((name, id) -> byId.putIfAbsent(id, name));
		ProgressionList.Input in = new ProgressionList.Input(player, s.all(), s.shaft(), s.tunnels(), s.base(), prices, byId::get, s.tiers()::get,
				s.owned(), s.goal());
		return ProgressionList.build(in);
	}

	// coins per fine, like the calculator (LiveGuide.run)
	static Map<String, Double> gemPrices(PriceRules rules) {
		Map<String, Double> out = new LinkedHashMap<>();
		if (rules == null) return out;
		for (GameData.Gem gem : GameData.defaults().gems()) {
			Double perFine = rules.gemPerFine(gem.name());
			if (perFine != null) out.put(gem.code(), perFine);
		}
		return out;
	}

	public void close() {
		worker.shutdownNow();
	}
}
