package dev.skysurveyor.calc;

import java.util.Collections;
import java.util.List;

import dev.skysurveyor.calc.MathSheet.Ctx;
import dev.skysurveyor.calc.MathSheet.Line;
import dev.skysurveyor.calc.MathSheet.Part;
import dev.skysurveyor.calc.MathSheet.Sum;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.money.Coins;

import static dev.skysurveyor.calc.MathSheet.jump;
import static dev.skysurveyor.calc.MathSheet.two;

// the math sheet's parts for metal corpses
final class MathMetal {
	private MathMetal() {
	}

	static String looted(Ctx c) {
		return c.shaft().metal() == 0 ? String.valueOf(c.k()) : "(" + c.k() + " Lapis + " + two(c.shaft().metal()) + " metal)";
	}

	static void keys(List<Line> lines, MetalCorpses metal, Ctx c) {
		if (!metal.opened()) return;
		ShaftModel.Shaft s = c.shaft();
		lines.add(Sum.of(Part.of("Keys"), "metal corpses × (Loot − Key), average of Umber and Tungsten",
				List.of(jump(two(s.metal()), "odds"), Part.of(" × "), jump(Coins.signed(metal.average()), "key")), Part.of(Coins.signed(s.keys())), s.keys(),
				x -> x[0] * x[1], s.metal(), metal.average()));
	}

	static void odds(List<Line> lines, ShaftModel.Guide g, YourNumbers n, GameData data, Ctx c) {
		if (!g.metal().opened()) return;
		double usual = c.shaft().metal();
		lines.add(Sum.of(Part.of("Metal corpses"), "average in a shaft with " + GuideText.lapis(c.k()), List.of(), Part.of(two(usual)), usual, ShaftModel::mean,
				ShaftModel.corpseChance(n, data)[c.k()]));
	}

	static String step(ShaftModel.Step step) {
		StringBuilder text = new StringBuilder(GuideText.lapis(step.lapis()));
		for (CorpseType type : CorpseType.KEY_LOOT) {
			int count = Collections.frequency(step.metal(), type.label());
			if (count > 0) text.append(", ").append(count).append(' ').append(type.label());
		}
		return text.toString();
	}
}
