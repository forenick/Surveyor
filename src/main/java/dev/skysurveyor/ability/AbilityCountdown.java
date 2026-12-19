package dev.skysurveyor.ability;

public final class AbilityCountdown {
	private int last = Integer.MAX_VALUE;

	public Integer tick(long now, long readyAt, int seconds, boolean show) {
		if (readyAt < 0 || now >= readyAt) {
			last = Integer.MAX_VALUE;
			return null;
		}
		int left = (int) ((readyAt - now + 999) / 1000);
		if (left > seconds || left >= last) return null;
		last = left;
		return show ? left : null;
	}
}
