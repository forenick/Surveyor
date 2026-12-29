package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.LongPredicate;
import java.util.function.ToDoubleFunction;

import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.ShaftLoops.Loop;

public final class SessionMoney {
	private final Valuer valuer;
	private final Excluded excluded;
	private final Spend spend;
	// an excluded shaft still shows its own sale, only the sums leave it out
	private final Sales everySale;

	public SessionMoney(Valuer valuer, Excluded excluded) {
		this(valuer, excluded, Spend.NONE);
	}

	public SessionMoney(Valuer valuer, Excluded excluded, Spend spend) {
		this.valuer = valuer;
		this.excluded = excluded;
		this.spend = spend.withSales(spend.sales().without(excluded));
		this.everySale = spend.sales();
	}

	public Double shaft(JournalEntry entry) {
		return excluded.has(entry) ? null : valuer.net(entry);
	}

	public Double withSales(JournalEntry entry) {
		return MoneyStats.plus(valuer.net(entry), sold(entry));
	}

	public Double sold(JournalEntry entry) {
		return Sales.coins(everySale.sales(entry.sessionId()).stream().filter(sale -> sale.shaft() == entry.enteredAt()).toList());
	}

	public Worth of(SessionSummary session) {
		return span(session.start(), session.entries(), session.entries(), session.mining(), session.breaks(), session.breakAfter(), session.end(),
				null).plusSpent(spend.coins(session.id())).plusSold(spend.sales().coins(session.id()));
	}

	public Worth of(SessionSummary session, String shaftType) {
		if (shaftType == null) return of(session);
		List<JournalEntry> typed = session.entries().stream().filter(entry -> shaftType.equals(entry.shaftType())).toList();
		return span(session.start(), typed, session.entries(), List.of(), session.breaks(), session.breakAfter(), session.end(), null);
	}

	public Worth between(SessionSummary session, long from, long to) {
		return between(session, List.of(new Loop(null, from, to))).getFirst();
	}

	public double paidAfter(long session, long at) {
		return paid(session, when -> when > at);
	}

	public double paidUntil(SessionSummary session, long at) {
		return paid(session.id(), when -> when <= at);
	}

	private double paid(long session, LongPredicate when) {
		Double spent = Spend.coins(spend.uses(session).stream().filter(use -> when.test(use.at())).toList());
		Double sold = Sales.coins(spend.sales().sales(session).stream().filter(sale -> when.test(sale.at())).toList());
		return (spent == null ? 0 : spent) + (sold == null ? 0 : sold);
	}

	public List<Worth> between(SessionSummary session, List<Loop> loops) {
		long start = session.start();
		long until = session.end();
		List<List<JournalEntry>> shafts = new ArrayList<>();
		List<List<MiningEntry>> mining = new ArrayList<>();
		for (int i = 0; i < loops.size(); i++) {
			shafts.add(new ArrayList<>());
			mining.add(new ArrayList<>());
		}
		for (JournalEntry entry : session.entries()) {
			for (int i = 0; i < loops.size(); i++) if (in(entry.endedAt(), start, loops.get(i))) shafts.get(i).add(entry);
		}
		for (MiningEntry entry : session.mining()) {
			for (int i = 0; i < loops.size(); i++) if (in(entry.at(), start, loops.get(i))) mining.get(i).add(entry);
		}
		List<List<Spend.Use>> used = new ArrayList<>();
		for (int i = 0; i < loops.size(); i++) used.add(new ArrayList<>());
		for (Spend.Use use : spend.uses(session.id())) {
			long at = Math.clamp(use.at(), start, Math.max(start, until));
			for (int i = 0; i < loops.size(); i++) if (in(at, start, loops.get(i))) used.get(i).add(use);
		}
		List<List<Sale>> sold = new ArrayList<>();
		for (int i = 0; i < loops.size(); i++) sold.add(new ArrayList<>());
		for (Sale sale : spend.sales().sales(session.id())) {
			long at = Math.clamp(sale.at(), start, Math.max(start, until));
			for (int i = 0; i < loops.size(); i++) if (in(at, start, loops.get(i))) sold.get(i).add(sale);
		}
		Spans spans = spans(session.entries(), session.breaks(), session.breakAfter(), start, until);
		List<Worth> worths = new ArrayList<>(loops.size());
		for (int i = 0; i < loops.size(); i++) {
			long a = Math.max(loops.get(i).from(), start);
			long b = Math.min(loops.get(i).to(), until);
			Double spent = Spend.coins(used.get(i));
			Double sales = Sales.coins(sold.get(i));
			if (b <= a) {
				worths.add(coins(shafts.get(i), mining.get(i), null, 0, 0).plusSpent(spent).plusSold(sales));
				continue;
			}
			long rate = spans.rate(a, b);
			worths.add(coins(shafts.get(i), mining.get(i), null, rate, Math.max(0, rate - spans.off(a, b))).plusSpent(spent).plusSold(sales));
		}
		return worths;
	}

	private static boolean in(long at, long start, Loop loop) {
		return at <= loop.to() && (at > loop.from() || loop.from() <= start);
	}

	public Worth of(List<SessionSummary> sessions) {
		Worth total = Worth.NONE;
		for (SessionSummary session : sessions) total = total.plus(of(session));
		return total;
	}

	public Worth live(long start, List<JournalEntry> saved, List<MiningEntry> mining, List<BreakEntry> breaks, long breakAfter, long now,
			Double inside) {
		return live(start, saved, mining, breaks, breakAfter, now, inside, null);
	}

	public Worth live(long start, List<JournalEntry> saved, List<MiningEntry> mining, List<BreakEntry> breaks, long breakAfter, long now,
			Double inside, RareDrops insideRare) {
		Worth worth = span(start, saved, saved, mining, breaks, breakAfter, now, inside).plusSpent(spend.coins(start))
				.plusSold(spend.sales().coins(start));
		return insideRare == null || inside == null ? worth : worth.withRare(insideRare);
	}

	public List<JournalEntry> inMoney(List<JournalEntry> entries) {
		if (excluded.isEmpty()) return entries;
		return entries.stream().filter(entry -> !excluded.has(entry)).toList();
	}

	public Worth allTime(List<JournalEntry> shafts, List<MiningEntry> mining, Set<Long> withShaft) {
		return coins(shafts, allTimeMining(mining, withShaft), null, 0, 0);
	}

	public Worth allTime(Worth saved, List<JournalEntry> running, List<MiningEntry> runningMining, Double inside) {
		return saved.plus(coins(List.of(), runningMining(running, runningMining), inside, 0, 0));
	}

	public Worth allTime(Worth saved, Collection<Long> withShaft, Long runningId, List<JournalEntry> running, List<MiningEntry> runningMining,
			Double inside) {
		Set<Long> sessions = new HashSet<>(withShaft);
		if (runningId != null) sessions.add(runningId);
		return allTime(saved, running, runningMining, inside).plusSpent(spend.coins(sessions)).plusSold(spend.sales().coins(sessions));
	}

	public List<Spend.Line> spentLines(Collection<Long> sessions) {
		return spend.lines(sessions);
	}

	public Double sold(Collection<Long> sessions) {
		return spend.sales().coins(sessions);
	}

	public static Set<Long> withShaft(List<JournalEntry> shafts) {
		Set<Long> sessions = new HashSet<>();
		for (JournalEntry entry : shafts) sessions.add(entry.sessionId());
		return sessions;
	}

	public static List<MiningEntry> allTimeMining(List<MiningEntry> mining, Set<Long> withShaft) {
		return mining.stream().filter(entry -> withShaft.contains(entry.sessionId())).toList();
	}

	// the saved total skips a session's mining until it has a saved shaft, so until then it's added here
	public static List<MiningEntry> runningMining(List<JournalEntry> running, List<MiningEntry> mining) {
		return running.isEmpty() ? mining : List.of();
	}

	public MoneyStats breakdown(List<JournalEntry> entries, List<MiningEntry> mining) {
		return MoneyStats.of(entries, this::counted, mining, valuer::lines, valuer.ironman());
	}

	public MoneyStats breakdown(SessionSummary session) {
		return breakdown(session.entries(), session.mining()).withSpent(Spend.lines(spend.uses(session.id())))
				.withSold(spend.sales().coins(session.id()));
	}

	public MoneyStats breakdown(List<SessionSummary> sessions, List<JournalEntry> entries, List<MiningEntry> mining) {
		List<Long> ids = sessions.stream().map(SessionSummary::id).toList();
		return breakdown(entries, mining).withSpent(spend.lines(ids)).withSold(spend.sales().coins(ids));
	}

	public Double perHour(List<SessionSummary> sessions, List<JournalEntry> entries, List<MiningEntry> mining) {
		Worth range = of(sessions);
		return perHour(breakdown(sessions, entries, mining), range.rare(), range.moneyMillis());
	}

	public static Double perHour(MoneyStats money, RareDrops rare, long moneyMillis) {
		Double total = money.total();
		if (total == null) return null;
		return JournalStats.perHour(rare == null ? total : total + rare.shift(), moneyMillis);
	}

	public PristineCoins pristine(List<JournalEntry> mined, ToDoubleFunction<JournalEntry> perCorpse) {
		return PristineCoins.of(mined, this::counted, perCorpse);
	}

	public double tax(List<JournalEntry> entries, List<MiningEntry> mining, MoneyStats taxed) {
		Valuer untaxed = valuer.untaxed();
		if (untaxed == null) return 0;
		return MoneyStats.tax(taxed, new SessionMoney(untaxed, excluded).breakdown(entries, mining));
	}

	private ShaftValue counted(JournalEntry entry) {
		return excluded.has(entry) ? null : valuer.value(entry);
	}

	private Worth span(long start, List<JournalEntry> shafts, List<JournalEntry> all, List<MiningEntry> mining, List<BreakEntry> breaks,
			long breakAfter, long now, Double inside) {
		long until = Math.max(end(start, all, mining), now);
		Spans spans = spans(all, breaks, breakAfter, start, until);
		long rate = spans.rate(start, until);
		return coins(shafts, mining, inside, rate, Math.max(0, rate - spans.off(start, until)));
	}

	private Worth coins(List<JournalEntry> shafts, List<MiningEntry> mining, Double inside, long rate, long money) {
		Double coins = null;
		RareDrops rare = null;
		int counted = 0;
		int valued = 0;
		int out = 0;
		for (JournalEntry entry : shafts) {
			if (excluded.has(entry)) {
				out++;
				continue;
			}
			counted++;
			Double net = valuer.net(entry);
			if (net == null) continue;
			valued++;
			coins = MoneyStats.plus(coins, net);
			RareDrops one = valuer.rare(entry);
			if (one != null) rare = one.plus(rare);
		}
		return new Worth(coins, outside(mining), inside, counted, valued, out, rate, money, null, rare);
	}

	public Double outside(List<MiningEntry> mining) {
		Double outside = null;
		for (MiningEntry entry : mining) outside = MoneyStats.plus(outside, valuer.total(entry));
		return outside;
	}

	private static long end(long start, List<JournalEntry> entries, List<MiningEntry> mining) {
		long end = entries.isEmpty() ? start : Math.max(start, entries.getLast().endedAt());
		return mining.isEmpty() ? end : Math.max(end, mining.getLast().at());
	}

	private record Spans(List<long[]> breaks, List<long[]> withExcluded) {
		long rate(long a, long b) {
			return b - a - Breaks.within(breaks, a, b);
		}

		// excluded time that is already a break or pause must not come off twice
		long off(long a, long b) {
			return withExcluded == null ? 0 : Breaks.within(withExcluded, a, b) - Breaks.within(breaks, a, b);
		}
	}

	// the time Coins / h leaves out: breaks, pauses and excluded shafts
	public List<long[]> off(SessionSummary session) {
		Spans spans = spans(session.entries(), session.breaks(), session.breakAfter(), session.start(), session.end());
		return spans.withExcluded() == null ? spans.breaks() : spans.withExcluded();
	}

	private Spans spans(List<JournalEntry> entries, List<BreakEntry> breaks, long breakAfter, long start, long until) {
		return new Spans(Breaks.spans(breaks, start, until, breakAfter),
				excluded.isEmpty() ? null : Breaks.spans(withExcluded(entries, breaks), start, until, breakAfter));
	}

	private List<BreakEntry> withExcluded(List<JournalEntry> entries, List<BreakEntry> breaks) {
		List<BreakEntry> all = new ArrayList<>(breaks);
		for (JournalEntry entry : entries) {
			if (excluded.has(entry)) all.add(new BreakEntry(BreakEntry.VERSION, entry.sessionId(), entry.enteredAt(), entry.endedAt(), "excluded"));
		}
		return all;
	}
}
