package dev.skysurveyor.money;

import java.util.List;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;

// mark = the share to take the drop off at, gain = XP of a corpse looted just now
// inHere = XP the shaft's corpses still give, null without corpses. chance = null without an unlooted Vanguard
public record MeterView(RngMeter meter, Double mark, MeterAdvice advice, Double gain, Double inHere, Double chance) {
	public static MeterView of(RngMeter meter, Double best, Double gain, List<Corpse> corpses, double extraRoll) {
		Double inHere = corpses.isEmpty() ? null
				: corpses.stream().filter(corpse -> !corpse.looted()).mapToDouble(corpse -> meter.each(corpse.type())).sum();
		String vanguard = CorpseType.VANGUARD.label();
		boolean waiting = corpses.stream().anyMatch(corpse -> !corpse.looted() && vanguard.equals(corpse.type()));
		return new MeterView(meter, best, MeterAdvice.of(meter, best), gain, inHere, waiting ? meter.chance(vanguard, extraRoll) : null);
	}
}
