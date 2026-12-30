package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.ShaftValue;

public record TableChecks(Changed changed, List<Without> rows) {
	public static final TableChecks NONE = new TableChecks(null, List.of());

	// display choices. ROW_CELLS isn't 10 because half of all tables would get a row then
	static final int CHANGED_CELLS = 10;
	static final int ROW_CELLS = 20;
	static final int MOST_ROWS = 2;
	static final double SAME_CAUSE = 0.8;

	public record Changed(int cells, Moved most) {
	}

	public record Without(Long session, JournalEntry shaft, int cells, List<Moved> moved, Redraw.Table table) {
		public boolean same(Without other) {
			return other != null && (shaft == null ? other.shaft == null && session.equals(other.session)
					: other.shaft != null && shaft.enteredAt() == other.shaft.enteredAt());
		}

		public LeftOut leaveOut(LeftOut had) {
			return shaft == null ? had.withSession(session) : had.withShaft(shaft.enteredAt());
		}
	}

	private record Found(Long session, JournalEntry shaft, int cells, Redraw.Table table) {
	}

	public static TableChecks of(List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks, GuideRun.Setup setup,
			Function<JournalEntry, ShaftValue> values, Function<MiningEntry, Double> outside, PriceRules rules) {
		Map<JournalEntry, ShaftValue> shafts = new IdentityHashMap<>();
		Map<MiningEntry, Double> tunnels = new IdentityHashMap<>();
		entries.forEach(entry -> shafts.put(entry, values.apply(entry)));
		mining.forEach(entry -> tunnels.put(entry, outside.apply(entry)));
		Function<MiningEntry, Double> tunnel = entry -> tunnels.containsKey(entry) ? tunnels.get(entry) : outside.apply(entry);
		GuideRun.Result run = GuideRun.run(entries, mining, breaks, setup, shafts::get, tunnel, rules);
		if (!run.table().coloured()) return null;
		return find(new Redraw(run.input(), setup.keyLoot(), setup.openMetal(), rules), run.table(),
				() -> GuideRun.beforeNewest(entries, mining, breaks, setup, shafts::get, tunnel, rules), () -> false);
	}

	public static TableChecks find(Redraw redraw, Redraw.Table real, Supplier<Redraw.Table> before, BooleanSupplier stop) {
		if (!real.coloured()) return NONE;
		if (stop.getAsBoolean()) return null;
		Redraw.Table then = before.get();
		int cells = then == null || !then.coloured() ? 0 : cells(then.guide(), real.guide());
		Changed changed = cells < CHANGED_CELLS ? null : new Changed(cells, Moved.between(redraw, then, real).stream().findFirst().filter(m -> 2 * m.cells() >= cells).orElse(null));
		List<Found> found = new ArrayList<>();
		if (redraw.sessions().size() >= 2) {
			for (SessionSummary session : redraw.sessions()) {
				if (stop.getAsBoolean()) return null;
				add(found, session.id(), null, real, redraw.without(session));
			}
		}
		for (JournalEntry shaft : redraw.mined().stream().limit(Unsure.MOST_SHAFTS).toList()) {
			if (stop.getAsBoolean()) return null;
			add(found, null, shaft, real, redraw.without(shaft));
		}
		onePerCause(found);
		found.sort(Comparator.comparingInt(Found::cells).reversed());
		if (changed == null && found.isEmpty()) return NONE;
		return new TableChecks(changed, found.stream().limit(MOST_ROWS)
				.map(f -> new Without(f.session(), f.shaft(), f.cells(), moved(redraw, real, f.table()), f.table())).toList());
	}

	private static List<Moved> moved(Redraw redraw, Redraw.Table real, Redraw.Table without) {
		List<Moved> all = Moved.between(redraw, real, without);
		return all.stream().limit(2).filter(m -> 2 * m.cells() >= all.getFirst().cells()).toList();
	}

	private static void onePerCause(List<Found> found) {
		for (Found session : found.stream().filter(f -> f.shaft() == null).toList()) {
			List<Found> shafts = found.stream().filter(f -> f.shaft() != null && f.shaft().sessionId() == session.session()).toList();
			if (shafts.stream().anyMatch(f -> f.cells() >= SAME_CAUSE * session.cells())) found.remove(session);
			else found.removeAll(shafts);
		}
	}

	private static void add(List<Found> found, Long session, JournalEntry shaft, Redraw.Table real, Redraw.Table without) {
		if (without == null || !without.coloured()) return;
		int cells = cells(real.guide(), without.guide());
		if (cells >= ROW_CELLS) found.add(new Found(session, shaft, cells, without));
	}

	public static boolean differs(ShaftModel.Guide a, ShaftModel.Guide b, String code, int lapis) {
		ShaftModel.Row one = a.row(code);
		ShaftModel.Row other = b.row(code);
		if (one == null || other == null || one.perFine() == null || other.perFine() == null) return false;
		return state(a, one.lapis().get(lapis)) != state(b, other.lapis().get(lapis));
	}

	private static Verdict.State state(ShaftModel.Guide guide, ShaftModel.Shaft shaft) {
		return Verdict.State.of(shaft.gain(), guide.band(shaft));
	}

	static int cells(ShaftModel.Guide a, ShaftModel.Guide b) {
		int count = 0;
		for (ShaftModel.Row row : a.rows()) {
			for (int k = a.metal().least(); k < row.lapis().size(); k++) if (differs(a, b, row.gem().code(), k)) count++;
		}
		return count;
	}
}
