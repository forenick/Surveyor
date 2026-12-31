package dev.skysurveyor.progression;

import java.util.Comparator;
import java.util.List;

import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Worth;

// from = the tier owned when the goal was set, -1 = none. UNKNOWN = saved before that was kept
// gems = the gem rows owned then, only for power accessories, else null
public record Goal(String id, int tier, long setAt, double saved, boolean reached, int from, List<String> gems) {
	public static final long RATE_MILLIS = 5 * 3_600_000L;
	public static final int UNKNOWN = -2;

	public Goal {
		if (!(saved >= 0)) saved = 0;
		if (from < UNKNOWN) from = UNKNOWN;
	}

	public Goal(String id, int tier, long setAt, double saved, boolean reached) {
		this(id, tier, setAt, saved, reached, UNKNOWN, null);
	}

	public Goal withSaved(double value) {
		return new Goal(id, tier, setAt, value, reached, from, gems);
	}

	public Goal withReached() {
		return new Goal(id, tier, setAt, saved, true, from, gems);
	}

	public static double made(SessionMoney money, List<SessionSummary> sessions, long setAt) {
		double made = 0;
		for (SessionSummary s : sessions) {
			if (s.end() <= setAt) {
				made += money.paidAfter(s.id(), setAt);
				continue;
			}
			boolean whole = s.start() >= setAt;
			Worth w = whole ? money.of(s) : money.between(s, setAt, Long.MAX_VALUE);
			Double coins = w.coins();
			if (coins != null) made += coins;
			if (whole) made -= money.paidUntil(s, setAt);
		}
		return made;
	}

	public static double running(SessionMoney money, long session, List<MiningEntry> mining, long setAt) {
		Double outside = money.outside(mining.stream().filter(entry -> entry.at() > setAt).toList());
		return (outside == null ? 0 : outside) + money.paidAfter(session, setAt);
	}

	public static Double perHour(SessionMoney money, List<SessionSummary> sessions) {
		List<SessionSummary> newest = sessions.stream().sorted(Comparator.comparingLong(SessionSummary::start).reversed()).toList();
		double coins = 0;
		long millis = 0;
		boolean any = false;
		for (SessionSummary s : newest) {
			if (millis >= RATE_MILLIS) break;
			Worth w = money.of(s);
			millis += w.moneyMillis();
			Double rate = w.averageCoins();
			if (rate == null) continue;
			coins += rate;
			any = true;
		}
		return any ? JournalStats.perHour(coins, millis) : null;
	}

	public record Status(Goal goal, Double price, double made, Double perHour) {
		public double have() {
			return made + goal.saved();
		}

		public Double left() {
			return price == null ? null : Math.max(0, price - have());
		}

		public boolean reached() {
			Double left = left();
			return left != null && left <= 0;
		}

		public Long timeLeftMillis() {
			Double left = left();
			if (left == null) return null;
			if (left <= 0) return 0L;
			if (perHour == null || perHour <= 0) return null;
			return Math.round(left / perHour * 3_600_000.0);
		}

		public Double fraction() {
			if (price == null) return null;
			if (price <= 0) return 1.0;
			return Math.clamp(have() / price, 0, 1);
		}
	}
}
