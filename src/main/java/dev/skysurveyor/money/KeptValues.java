package dev.skysurveyor.money;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.util.Guard;

// what every saved shaft and mining line is worth, for the client thread
// new prices are worked out on a worker first and swapped in as a whole, valuing a full journal takes a hitch
final class KeptValues {
	private final Supplier<Valuation> prices;
	private final Executor worker;
	private final Executor client;
	private final Runnable changed;
	private Supplier<List<JournalEntry>> entries = List::of;
	private Supplier<List<MiningEntry>> mining = List::of;
	private Kept values;
	private boolean running;
	private boolean again;
	private boolean tell;

	KeptValues(Supplier<Valuation> prices, Executor worker, Executor client, Runnable changed) {
		this.prices = prices;
		this.worker = worker;
		this.client = client;
		this.changed = changed;
	}

	void source(Supplier<List<JournalEntry>> entries, Supplier<List<MiningEntry>> mining) {
		this.entries = entries;
		this.mining = mining;
	}

	Valuer valuer() {
		if (values == null) values = new Kept(prices.get());
		return values;
	}

	// other prices or settings: the old values stay until the new ones are in, then changed runs
	void refresh() {
		client.execute(() -> Guard.run("coin values", () -> start(true)));
	}

	// the journal is read after the first prices, and those had nothing to value yet
	void fill() {
		start(false);
	}

	private void start(boolean isChange) {
		tell |= isChange;
		if (running) {
			again = true;
			return;
		}
		running = true;
		boolean telling = tell;
		tell = false;
		Kept fresh = new Kept(prices.get());
		List<JournalEntry> shafts = entries.get();
		List<MiningEntry> lines = mining.get();
		try {
			worker.execute(() -> {
				Guard.run("coin values", () -> fresh.fill(shafts, lines));
				client.execute(() -> Guard.run("coin values landed", () -> land(fresh, telling)));
			});
		} catch (RejectedExecutionException e) {
			// the game is closing
			running = false;
		}
	}

	private void land(Kept fresh, boolean telling) {
		running = false;
		values = fresh;
		if (telling) changed.run();
		if (!again) return;
		again = false;
		start(false);
	}

	private static final class Kept implements Valuer {
		private final Valuation prices;
		private final Kept untaxed;
		private final Map<JournalEntry, ShaftValue> shafts = new IdentityHashMap<>();
		private final Map<MiningEntry, List<ShaftValue.Line>> lines = new IdentityHashMap<>();

		Kept(Valuation prices) {
			this.prices = prices;
			Valuation noTax = prices.untaxed();
			untaxed = noTax == null ? null : new Kept(noTax);
		}

		void fill(List<JournalEntry> saved, List<MiningEntry> mined) {
			saved.forEach(this::value);
			mined.forEach(this::lines);
			if (untaxed != null) untaxed.fill(saved, mined);
		}

		@Override
		public ShaftValue value(JournalEntry entry) {
			return kept(shafts, entry, prices::value);
		}

		@Override
		public List<ShaftValue.Line> lines(MiningEntry entry) {
			return kept(lines, entry, prices::lines);
		}

		// containsKey, because null (no prices yet) is a kept answer too
		private static <K, V> V kept(Map<K, V> map, K key, Function<K, V> compute) {
			if (map.containsKey(key)) return map.get(key);
			V value = compute.apply(key);
			map.put(key, value);
			return value;
		}

		@Override
		public Valuer untaxed() {
			return untaxed;
		}

		@Override
		public boolean ironman() {
			return prices.ironman();
		}
	}
}
