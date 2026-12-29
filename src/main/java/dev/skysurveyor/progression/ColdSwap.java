package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// a 2nd Lustrous drill is also the better one early in a shaft, until Cold makes Glacial win. not in the data:
// older versions read the same file and would count a shaft stat for the whole shaft
final class ColdSwap {
	private static final String FORTUNE = "mining_fortune";
	private static final String PER_COLD = "fortune_per_cold";
	private static final String SPEED = "mining_speed";

	private ColdSwap() {
	}

	static Map<String, Double> withShaft(Map<String, Double> step, Valued.Player player) {
		Double until = until(step, player);
		if (until == null) return step;
		double[] blocks = player.shaftColds();
		double[] early = Arrays.stream(blocks).filter(cold -> cold < until).toArray();
		if (early.length == 0) return step;
		double share = (double) early.length / blocks.length;
		double cold = Arrays.stream(early).average().orElse(0);
		Map<String, Double> shaft = new LinkedHashMap<>();
		shaft.put(Upgrades.SHAFT + FORTUNE, share * (tunnel(step, FORTUNE) + tunnel(step, PER_COLD) * cold));
		shaft.put(Upgrades.SHAFT + SPEED, share * tunnel(step, SPEED));
		return Valued.merge(step, shaft);
	}

	// the Cold where the lost Fortune per Cold eats up the flat Fortune and the speed, null = nothing to swap
	static Double until(Map<String, Double> step, Valued.Player player) {
		double perCold = tunnel(step, PER_COLD);
		if (perCold >= 0) return null;
		double point = player.gain(Map.of(Upgrades.SHAFT + FORTUNE, 1.0));
		if (point <= 0) return null;
		double speed = tunnel(step, SPEED);
		double fromSpeed = speed == 0 ? 0 : player.gain(Map.of(Upgrades.SHAFT + SPEED, speed)) / point;
		return (tunnel(step, FORTUNE) + fromSpeed) / -perCold;
	}

	// the shaft side only has the share it's used for, the row shows the drill's full points
	static Valued valued(Upgrades.Upgrade u, Valued.Player player, Map<String, Double> step, Double price) {
		Valued v = Valued.of(player, step, price);
		if (!u.on().second() || tunnel(step, PER_COLD) >= 0) return v;
		List<Valued.StatPart> parts = new ArrayList<>();
		for (Valued.StatPart p : v.parts()) {
			double full = tunnel(step, p.stat());
			Double each = p.pointPrice();
			if (each != null && full != 0) each *= Math.abs(p.points() / full);
			parts.add(full == 0 ? p : new Valued.StatPart(p.stat(), full, p.gain(), each));
		}
		return new Valued(v.gain(), v.price(), v.perMillion(), v.payback(), v.step(), List.copyOf(parts), v.derived());
	}

	private static double tunnel(Map<String, Double> step, String stat) {
		return step.getOrDefault(Upgrades.TUNNEL + stat, 0.0);
	}
}
