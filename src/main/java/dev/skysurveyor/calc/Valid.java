package dev.skysurveyor.calc;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.MiningStats;

final class Valid {
	private Valid() {
	}

	static boolean atLeastZero(double value) {
		return Double.isFinite(value) && value >= 0;
	}

	static boolean duration(JournalEntry entry) {
		long millis = entry.durationMillis();
		return millis > 0 && (entry.mining() == null || millis >= entry.mining().millis());
	}

	static boolean timed(JournalEntry entry) {
		return entry.searchMillis() != null && entry.searchMillis() >= 0;
	}

	static boolean gap(JournalEntry before, JournalEntry entry) {
		return duration(before) && before.endedAt() <= entry.enteredAt() && timed(entry);
	}

	static boolean ticks(Double ticks, GameData data) {
		return ticks != null && Double.isFinite(ticks) && ticks >= data.value("min_ticks");
	}

	static boolean boost(MiningStats mining) {
		return mining.boostMillis() >= 0 && mining.boostMillis() <= mining.millis();
	}

	static boolean blocks(MiningStats mining) {
		return mining.blocks() > 0 && mining.spread() >= 0;
	}

	static boolean gems(JournalEntry entry) {
		double pristine = entry.flawedShare();
		return entry.gems() != null && atLeastZero(entry.gems().fineEquivalent()) && pristine >= 0 && pristine <= 1;
	}

	static Double measured(MiningStats saved, GameData data) {
		if (saved == null) return null;
		MiningStats mining = data.read(saved);
		if (!boost(mining) || mining.ticks() != null && !ticks(mining.ticks(), data)) return null;
		Double efficiency = Efficiency.shown(mining);
		return efficiency != null && Double.isFinite(efficiency) ? efficiency : null;
	}

	static Double efficiency(MiningStats mining, GameData data) {
		Double measured = measured(mining, data);
		return measured != null && NumberId.EFFICIENCY.validTracked(measured) ? measured : null;
	}
}
