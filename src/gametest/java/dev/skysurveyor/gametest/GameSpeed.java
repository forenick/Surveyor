package dev.skysurveyor.gametest;

public final class GameSpeed {
	private static final int FAST = Integer.getInteger("skysurveyor.speed", 1);
	private static final int LONG_WAIT = 20;
	private static final int CLICK_TICKS = 5;
	private static final long CLICK_MILLIS = 300;

	private static volatile int times = FAST;
	private static volatile boolean inWorld;
	private static int ticksSinceClick;
	private static long clickedAt;

	private GameSpeed() {
	}

	public static int times() {
		return inWorld ? 1 : times;
	}

	public static void inWorld(boolean now) {
		inWorld = now;
	}

	public static void waiting(int ticks) {
		// menus wait in real time
		times = ticks >= LONG_WAIT ? 1 : FAST;
		ticksSinceClick += ticks;
	}

	public static void done() {
		times = FAST;
	}

	public static void beforeClick() {
		long left = clickedAt + CLICK_MILLIS - System.currentTimeMillis();
		// else two clicks become a double click
		if (left > 0 && ticksSinceClick >= CLICK_TICKS) {
			try {
				Thread.sleep(left);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		clickedAt = System.currentTimeMillis();
		ticksSinceClick = 0;
	}
}
