package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.calc.MathSheet.Line;
import dev.skysurveyor.calc.MathSheet.Part;
import dev.skysurveyor.calc.MathSheet.Sum;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.calc.MathSheet.coins;
import static dev.skysurveyor.calc.MathSheet.dur;
import static dev.skysurveyor.calc.MathSheet.hour;
import static dev.skysurveyor.calc.MathSheet.jump;
import static dev.skysurveyor.calc.MathSheet.pct;
import static dev.skysurveyor.calc.MathSheet.two;

// the math sheet's lines that change with the corpses you open
final class MathMetal {
	private MathMetal() {
	}

	static Sum skipAll(MathSheet sheet) {
		YourNumbers n = sheet.n;
		MetalCorpses metal = sheet.g.metal();
		double lapis = ShaftModel.expected(ShaftModel.lapisChance(n, n.data()));
		double cps = n.get(NumberId.COINS_PER_SPAWN);
		double loot = n.get(NumberId.LAPIS_LOOT);
		double spawn = n.get(NumberId.SPAWN);
		double skip = n.get(NumberId.NOT_MINING);
		double notVanguard = 1 - ShaftModel.vanguardChance(n, n.data());
		double keys = metal.opened() ? ShaftModel.expectedMetal(n, n.data()) : 0;
		double worth = metal.opened() ? metal.worth() : 0;
		List<Part> parts = new ArrayList<>(List.of(Part.of("("), sheet.num(NumberId.COINS_PER_SPAWN, coins(cps)), Part.of(metal.opened() ? " + (" : " + "),
				sheet.num(NumberId.LAPIS_LOOT, coins(loot)), Part.of(" × "), jump(two(lapis), "odds")));
		if (metal.opened()) parts.addAll(List.of(Part.of(" + "), jump(Coins.signed(worth), "key"), Part.of(" × "), jump(two(keys), "odds"), Part.of(")")));
		parts.addAll(List.of(Part.of(" × " + pct(notVanguard, 1) + ") ÷ ("), sheet.num(NumberId.SPAWN, dur(spawn)), Part.of(" + "),
				sheet.num(NumberId.NOT_MINING, dur(skip)), Part.of(")")));
		String made = metal.opened() ? "(Lapis loot × Lapis a shaft + (Loot − Key) × Metal a shaft)" : "Lapis loot × Lapis a shaft";
		return Sum.of(Part.of("Skip all"), "(Coins per spawn + " + made + " × Not Vanguard) ÷ (Average spawn + Time per skip)", parts,
				Part.of(hour(sheet.g.skipAll())), sheet.g.skipAll(), x -> (x[0] + (x[1] * x[2] + x[6] * x[7]) * x[3]) / Math.max(1, x[4] + x[5]), cps, loot, lapis,
				notVanguard, spawn, skip, worth, keys);
	}

	static void odds(List<Line> lines, MathSheet sheet) {
		YourNumbers n = sheet.n;
		double[] chance = ShaftModel.lapisChance(n, n.data());
		StringBuilder spread = new StringBuilder();
		for (int k = 0; k < chance.length; k++) {
			if (k > 0) spread.append("  ");
			spread.append(k).append(": ").append(pct(chance[k], 1));
		}
		double lapis = ShaftModel.expected(chance);
		lines.add(Sum.info(Part.of("Lapis"), "each corpse at Lapis share",
				List.of(sheet.num(NumberId.LAPIS_SHARE, Format.percent(n.get(NumberId.LAPIS_SHARE)))), Part.of(spread.toString()), 0));
		lines.add(Sum.of(Part.of("Lapis a shaft"), "average", List.of(), Part.of(two(lapis)), lapis, ShaftModel::expected, chance));
		if (!sheet.g.metal().opened()) return;
		double all = ShaftModel.expected(ShaftModel.corpseChance(n, n.data()));
		lines.add(Sum.of(Part.of("Metal a shaft"), "Corpses − Lapis, average", List.of(Part.of(two(all) + " − " + two(lapis))), Part.of(two(all - lapis)),
				all - lapis, x -> x[0] - x[1], all, lapis));
	}
}
