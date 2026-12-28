package dev.skysurveyor.money;

import java.util.List;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;

// when to give the advice: a Vanguard is waiting in this shaft, or a corpse just changed what's best
final class MeterReminder {
	private boolean vanguard;
	private boolean due;
	private MeterAdvice told;

	// the corpses can be known before the shaft is, so both start a reminder
	void entered(List<Corpse> corpses) {
		told = null;
		vanguard = false;
		corpses(corpses);
	}

	void left() {
		told = null;
		vanguard = false;
		due = false;
	}

	void corpses(List<Corpse> corpses) {
		boolean now = waiting(corpses);
		if (now && !vanguard) due = true;
		vanguard = now;
	}

	void looted(String type, RngMeter before, RngMeter after, Double best) {
		if (isVanguard(type)) {
			vanguard = false;
			due = false;
		}
		if (vanguard || MeterAdvice.afterLoot(before, after, best) != null) due = true;
	}

	// solving = the best point isn't known yet, then only a full meter can be told
	MeterAdvice next(RngMeter meter, Double best, boolean solving) {
		if (!due) return null;
		MeterAdvice advice = MeterAdvice.of(meter, best);
		if (advice == null && solving) return null;
		due = false;
		if (advice == null || advice == told) return null;
		told = advice;
		return advice;
	}

	boolean due() {
		return due;
	}

	static boolean waiting(List<Corpse> corpses) {
		return corpses.stream().anyMatch(corpse -> !corpse.looted() && isVanguard(corpse.type()));
	}

	private static boolean isVanguard(String type) {
		return CorpseType.VANGUARD.label().equals(type);
	}
}
