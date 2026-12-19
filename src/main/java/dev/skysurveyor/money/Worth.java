package dev.skysurveyor.money;

import dev.skysurveyor.journal.JournalStats;

public record Worth(Double shafts, Double outside, Double inside, int counted, int valued, int excluded, long rateMillis,
		long moneyMillis, Double spent, RareDrops rare, Double sold) {
	public static final Worth NONE = new Worth(null, null, null, 0, 0, 0, 0, 0, null, null, null);

	public Worth(Double shafts, Double outside, Double inside, int counted, int valued, int excluded, long rateMillis, long moneyMillis) {
		this(shafts, outside, inside, counted, valued, excluded, rateMillis, moneyMillis, null, null, null);
	}

	public Worth(Double shafts, Double outside, Double inside, int counted, int valued, int excluded, long rateMillis, long moneyMillis,
			Double spent, RareDrops rare) {
		this(shafts, outside, inside, counted, valued, excluded, rateMillis, moneyMillis, spent, rare, null);
	}

	public Double coins() {
		return MoneyStats.plus(MoneyStats.plus(MoneyStats.plus(MoneyStats.plus(shafts, outside), inside), spent), sold);
	}

	public Worth plusSpent(Double more) {
		return more == null ? this
				: new Worth(shafts, outside, inside, counted, valued, excluded, rateMillis, moneyMillis, MoneyStats.plus(spent, more), rare, sold);
	}

	public Worth plusSold(Double more) {
		return more == null ? this
				: new Worth(shafts, outside, inside, counted, valued, excluded, rateMillis, moneyMillis, spent, rare, MoneyStats.plus(sold, more));
	}

	public Worth withRare(RareDrops more) {
		return more == null ? this
				: new Worth(shafts, outside, inside, counted, valued, excluded, rateMillis, moneyMillis, spent, rare == null ? more : rare.plus(more),
						sold);
	}

	public Double rateCoins() {
		Double coins = coins();
		if (coins == null || rare == null) return coins;
		return coins + rare.shift();
	}

	public Double perHour() {
		Double coins = rateCoins();
		return coins == null ? null : JournalStats.perHour(coins, moneyMillis);
	}

	public Double outsidePerHour() {
		return outside == null ? null : JournalStats.perHour(outside, rateMillis);
	}

	public Double perShaft() {
		return perShaft(shafts, valued);
	}

	static Double perShaft(Double shafts, int valued) {
		return shafts == null || valued == 0 ? null : shafts / valued;
	}

	public long excludedMillis() {
		return rateMillis - moneyMillis;
	}

	public Worth plus(Worth other) {
		return new Worth(MoneyStats.plus(shafts, other.shafts), MoneyStats.plus(outside, other.outside), MoneyStats.plus(inside, other.inside),
				counted + other.counted, valued + other.valued, excluded + other.excluded, rateMillis + other.rateMillis,
				moneyMillis + other.moneyMillis, MoneyStats.plus(spent, other.spent), rare == null ? other.rare : rare.plus(other.rare),
				MoneyStats.plus(sold, other.sold));
	}
}
