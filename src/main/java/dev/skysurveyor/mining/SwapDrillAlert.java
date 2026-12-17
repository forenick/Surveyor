package dev.skysurveyor.mining;

public final class SwapDrillAlert {
	private boolean above;

	public Integer onCold(int cold, int at, boolean on) {
		boolean now = Math.abs(cold) >= at;
		boolean fire = on && now && !above;
		above = now;
		return fire ? Math.abs(cold) : null;
	}

	public void reset() {
		above = false;
	}
}
