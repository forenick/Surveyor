package dev.skysurveyor.tools;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonObject;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

// numbers a player would call wrong at first sight. a check that cries wolf goes out again
final class LogSense {
	private static final double SAME_COINS = 0.01;
	// a shaft can end a little over 100% when the ticks per block are rounded
	private static final double TOO_EFFICIENT = 1.05;
	// without a key pressed the ring is exact, 0.0 off in most leaps
	private static final double RING_OFF_BLOCKS = 3;

	private LogSense() {
	}

	static List<String> coins(Double coins, Double perHour, Double parts, long millis) {
		List<String> odd = new ArrayList<>();
		if (coins == null) return odd;
		if (parts != null && differ(coins, parts)) {
			odd.add("Coins are " + Coins.format(coins) + ", but the parts add up to " + Coins.format(parts));
		}
		Double again = JournalStats.perHour(coins, millis);
		if (again != null && (perHour == null || differ(perHour, again))) {
			odd.add("Coins / h is " + (perHour == null ? "empty" : Coins.format(perHour)) + ", but " + Coins.format(coins) + " in "
					+ Format.duration(millis) + " is " + Coins.format(again));
		}
		return odd;
	}

	private static boolean differ(double a, double b) {
		return Math.abs(a - b) > SAME_COINS * Math.max(Math.abs(a), Math.abs(b));
	}

	static String efficiency(JournalEntry entry) {
		return efficiency(entry.shaftId(), Efficiency.shown(entry.mining()));
	}

	static String efficiency(String shaft, Double efficiency) {
		return efficiency == null || efficiency <= TOO_EFFICIENT ? null : shaft + " has " + Format.percent(efficiency) + " efficiency";
	}

	static String leap(JsonObject landing, String held) {
		// a teleport in the air ends the leap somewhere else
		if (held != null && held.contains("Aspect of the")) return null;
		if (!landing.has("ring_off") || landing.get("keys").getAsBoolean() || !landing.get("steady").getAsBoolean()) return null;
		double off = landing.get("ring_off").getAsDouble();
		return off <= RING_OFF_BLOCKS ? null : String.format(Locale.ROOT, "leap landed %.1f blocks from the ring, no key pressed", off);
	}
}
