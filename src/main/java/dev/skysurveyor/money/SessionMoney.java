package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;

// what a session, day, range or all time is worth (Docs/session-money-design.md)
// the journal screen, hud, report + pbs ask here. own values in, excluded shafts taken out here only
// immutable, the valuer decides the thread
public final class SessionMoney {
	private final Valuer valuer;
	private final Excluded excluded;

	public SessionMoney(Valuer valuer, Excluded excluded) {
		this.valuer = valuer;
		this.excluded = excluded;
	}

	// in the money. null = excluded or no price
	public Double shaft(JournalEntry entry) {
		return excluded.has(entry) ? null : valuer.net(entry);
	}

	// saved session, ends at its last activity
	public Worth of(SessionSummary session) {
		return span(session.start(), session.entries(), session.entries(), session.mining(), session.breaks(), session.end(), null);
	}

	// type null = all. else only those shafts, no outside coins, the sessions whole time
	public Worth of(SessionSummary session, String shaftType) {
		if (shaftType == null) return of(session);
		List<JournalEntry> typed = session.entries().stream().filter(entry -> shaftType.equals(entry.shaftType())).toList();
		return span(session.start(), typed, session.entries(), List.of(), session.breaks(), session.end(), null);
	}

	// part of a saved session, after from up to to (the 1st part from its start)
	// shafts that left in it, mining saved in it, breaks clipped to it. parts cut at any times add up to of(session)
	public Worth between(SessionSummary session, long from, long to) {
		long start = session.start();
		long until = session.end();
		List<JournalEntry> shafts = session.entries().stream().filter(entry -> in(entry.endedAt(), start, from, to)).toList();
		List<MiningEntry> mining = session.mining().stream().filter(entry -> in(entry.at(), start, from, to)).toList();
		long a = Math.max(from, start);
		long b = Math.min(to, until);
		if (b <= a) return coins(shafts, mining, null, 0, 0);
		List<long[]> breaks = Breaks.spans(session.breaks(), start, until);
		long rate = b - a - Breaks.within(breaks, a, b);
		long off = excluded.isEmpty() ? 0 : Breaks.within(Breaks.spans(withExcluded(session.entries(), session.breaks()), start, until), a, b)
				- Breaks.within(breaks, a, b);
		return coins(shafts, mining, null, rate, Math.max(0, rate - off));
	}

	private static boolean in(long at, long start, long from, long to) {
		return at <= to && (at > from || from <= start);
	}

	// day, range, all time
	public Worth of(List<SessionSummary> sessions) {
		Worth total = Worth.NONE;
		for (SessionSummary session : sessions) total = total.plus(of(session));
		return total;
	}

	// running session up to now, w/ or w/o a shaft yet
	// breaks incl the one going on. inside = net of the shaft ur in, null = none
	public Worth live(long start, List<JournalEntry> saved, List<MiningEntry> mining, List<BreakEntry> breaks, long now, Double inside) {
		return span(start, saved, saved, mining, breaks, now, inside);
	}

	// shafts in the money, f.e. whose lines a drops line shows
	public List<JournalEntry> inMoney(List<JournalEntry> entries) {
		if (excluded.isEmpty()) return entries;
		return entries.stream().filter(entry -> !excluded.has(entry)).toList();
	}

	// hud all time = what stats shows + the running session (live below)
	// saved: shafts in the money + mining of sessions w/ a shaft. no times
	public Worth allTime(List<JournalEntry> shafts, List<MiningEntry> mining) {
		return allTime(shafts, mining, withShaft(shafts));
	}

	// withShaft = sessions w/ a saved shaft, shafts may be only the new ones
	public Worth allTime(List<JournalEntry> shafts, List<MiningEntry> mining, Set<Long> withShaft) {
		return coins(shafts, allTimeMining(mining, withShaft), null, 0, 0);
	}

	// + the running session. saved = allTime of the saved entries, running = its saved shafts + mining
	// its mining isnt in saved till it has a saved shaft, so it counts here
	public Worth allTime(Worth saved, List<JournalEntry> running, List<MiningEntry> runningMining, Double inside) {
		return saved.plus(coins(List.of(), runningMining(running, runningMining), inside, 0, 0));
	}

	public static Set<Long> withShaft(List<JournalEntry> shafts) {
		Set<Long> sessions = new HashSet<>();
		for (JournalEntry entry : shafts) sessions.add(entry.sessionId());
		return sessions;
	}

	// the mining all time counts, the drops line takes the same
	public static List<MiningEntry> allTimeMining(List<MiningEntry> mining, Set<Long> withShaft) {
		return mining.stream().filter(entry -> withShaft.contains(entry.sessionId())).toList();
	}

	// the running sessions mining all time adds live
	public static List<MiningEntry> runningMining(List<JournalEntry> running, List<MiningEntry> mining) {
		return running.isEmpty() ? mining : List.of();
	}

	// by part, item, corpse + shaft type. lists in the callers order
	public MoneyStats breakdown(List<JournalEntry> entries, List<MiningEntry> mining) {
		return MoneyStats.of(entries, this::counted, mining, valuer::lines, valuer.ironman());
	}

	public MoneyStats breakdown(SessionSummary session) {
		return breakdown(session.entries(), session.mining());
	}

	// frozen perfection coins in mined gems. mined = mined shafts, excluded + unpriced left out
	public PristineCoins pristine(List<JournalEntry> mined, double perCorpse) {
		return PristineCoins.of(mined, this::counted, perCorpse);
	}

	// bazaar tax taken off what came in, taxed = breakdown of the same lists. 0 = no tax line
	public double tax(List<JournalEntry> entries, List<MiningEntry> mining, MoneyStats taxed) {
		Valuer untaxed = valuer.untaxed();
		if (untaxed == null) return 0;
		return MoneyStats.tax(taxed, new SessionMoney(untaxed, excluded).breakdown(entries, mining));
	}

	private ShaftValue counted(JournalEntry entry) {
		return excluded.has(entry) ? null : valuer.value(entry);
	}

	// shafts = the ones summed, all = every shaft of the span (time)
	private Worth span(long start, List<JournalEntry> shafts, List<JournalEntry> all, List<MiningEntry> mining, List<BreakEntry> breaks,
			long now, Double inside) {
		long until = Math.max(end(start, all, mining), now);
		long rate = until - start - Breaks.counted(breaks, start, until);
		long money = Math.max(0, rate - offMillis(excluded, start, all, breaks, until));
		return coins(shafts, mining, inside, rate, money);
	}

	private Worth coins(List<JournalEntry> shafts, List<MiningEntry> mining, Double inside, long rate, long money) {
		Double coins = null;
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
		}
		Double outside = null;
		for (MiningEntry entry : mining) outside = MoneyStats.plus(outside, valuer.total(entry));
		return new Worth(coins, outside, inside, counted, valued, out, rate, money);
	}

	// last activity, mining after the last shaft counts
	private static long end(long start, List<JournalEntry> entries, List<MiningEntry> mining) {
		long end = entries.isEmpty() ? start : Math.max(start, entries.getLast().endedAt());
		return mining.isEmpty() ? end : Math.max(end, mining.getLast().at());
	}

	// excluded time inside not already a break or pause, else a pause in one counts twice
	private static long offMillis(Excluded excluded, long start, List<JournalEntry> entries, List<BreakEntry> breaks, long until) {
		if (excluded.isEmpty()) return 0;
		return Breaks.counted(withExcluded(excluded, entries, breaks), start, until) - Breaks.counted(breaks, start, until);
	}

	private List<BreakEntry> withExcluded(List<JournalEntry> entries, List<BreakEntry> breaks) {
		return withExcluded(excluded, entries, breaks);
	}

	private static List<BreakEntry> withExcluded(Excluded excluded, List<JournalEntry> entries, List<BreakEntry> breaks) {
		List<BreakEntry> all = new ArrayList<>(breaks);
		for (JournalEntry entry : entries) {
			// as a pause = counts whole
			if (excluded.has(entry)) all.add(new BreakEntry(BreakEntry.VERSION, entry.sessionId(), entry.enteredAt(), entry.endedAt(), "excluded"));
		}
		return all;
	}
}
