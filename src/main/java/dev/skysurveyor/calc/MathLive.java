package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.skysurveyor.calc.MathSheet.Ctx;
import dev.skysurveyor.calc.MathSheet.Line;
import dev.skysurveyor.calc.MathSheet.Moment;
import dev.skysurveyor.calc.MathSheet.Part;
import dev.skysurveyor.calc.MathSheet.Say;
import dev.skysurveyor.calc.MathSheet.Section;
import dev.skysurveyor.calc.MathSheet.Sub;
import dev.skysurveyor.calc.MathSheet.Sum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.Shaft.ColdStep;
import dev.skysurveyor.detection.ShaftId;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.calc.MathSheet.clock;
import static dev.skysurveyor.calc.MathSheet.coins;
import static dev.skysurveyor.calc.MathSheet.dur;
import static dev.skysurveyor.calc.MathSheet.hour;
import static dev.skysurveyor.calc.MathSheet.jump;
import static dev.skysurveyor.calc.MathSheet.plainNumber;
import static dev.skysurveyor.calc.MathSheet.two;

// the In a shaft section: the HUD's numbers for the shaft you're in, or an example
final class MathLive {
	private static final double EXAMPLE_SECONDS = 360;

	private final MathSheet sheet;
	private final ShaftModel.Guide g;
	private final ShaftModel.Guide verdicts;
	private final YourNumbers n;
	private final Double prior;
	private final Ctx c;
	private final boolean real;
	private final double usual;
	private final Moment m;
	private final ShaftModel.Row row;
	private final int lapis;
	private final ShaftModel.Opened opened;
	private final double inside;
	private final List<Line> lines = new ArrayList<>();

	MathLive(MathSheet sheet, Ctx c, Moment moment, Double prior) {
		this.sheet = sheet;
		this.c = c;
		this.prior = prior;
		g = sheet.g;
		verdicts = sheet.verdicts;
		n = sheet.n;
		real = moment != null;
		usual = prior != null ? prior : ColdModel.perColdAt(n.get(NumberId.FREEZE));
		m = real ? moment : example();
		row = g.row(m.id().type(), m.id().variant());
		lapis = Verdict.lapis(m.corpses());
		opened = Verdict.opened(g, row, m.corpses());
		inside = m.insideMillis() / 1000.0;
	}

	Section section() {
		int cold = m.steps().isEmpty() ? 0 : Math.abs(m.steps().getLast().cold());
		String campfires = m.placed() == 0 ? "no campfire" : m.placed() == 1 ? "1 campfire placed" : m.placed() + " campfires placed";
		if (real) {
			lines.add(new Say(List.of(Part.of("§7Your shaft now: " + sheet.shaftName(m.id()) + ", " + clock(inside) + " inside, cold " + cold + ", "
					+ GuideText.lapis(lapis) + ", " + campfires + "."))));
		} else {
			lines.add(new Say(List.of(Part.of("§7Example: " + clock(inside) + " inside, cold " + cold + " at your usual pace, " + campfires + ", "
					+ GuideText.lapis(lapis) + ". In a " + c.row().gem().name() + " shaft it shows yours."))));
		}
		Part result = freezeIn();
		if (verdicts != null) {
			shaftGain();
			campfires();
			keys();
		}
		return new Section("live", 0, "In a shaft", real ? "your shaft now" : "an example moment", result, lines);
	}

	private Part freezeIn() {
		lines.add(new Sub("Freeze in"));
		Double pacePrior = prior != null || !real ? usual : null;
		Long at = FreezeClock.freezeAt(m.steps(), pacePrior);
		FreezeClock.Fit fit = FreezeClock.fit(m.steps(), pacePrior);
		if (at == null || fit == null) {
			lines.add(new Say(List.of(Part.of("§7Too few cold changes yet to tell, or Surveyor started mid shaft."))));
			return Part.of("");
		}
		double pace = fit.perCold();
		pace(fit, pace);
		ColdStep last = m.steps().isEmpty() ? new ColdStep(0, 0) : m.steps().getLast();
		int level = Math.abs(last.cold());
		double atSeconds = at / 1000.0;
		lines.add(Sum.of(Part.of("Freeze at"), "last cold change + the cold left at the pace",
				List.of(Part.of(clock(last.millis() / 1000.0) + ", " + Math.max(0, ColdModel.FREEZE_COLD - level) + " cold left × " + two(pace) + "s")),
				Part.of(clock(atSeconds)), atSeconds, x -> x[1] >= ColdModel.FREEZE_COLD ? x[0] : ColdModel.seconds(ColdModel.exposure(x[0]) + (ColdModel.FREEZE_COLD - x[1]) * x[2]), last.millis() / 1000.0, level, pace));
		double in = Math.max(0, atSeconds - inside);
		lines.add(Sum.total(Part.of("Freeze in"), "Freeze at − now", List.of(Part.of(clock(atSeconds) + " − " + clock(inside))), Part.of(dur(in)), in, x -> Math.max(0, x[0] - x[1]), atSeconds, inside));
		return Part.of(dur(in));
	}

	private void pace(FreezeClock.Fit fit, double pace) {
		if (fit.kept() > 0 && fit.prior() != null) {
			double w = FreezeClock.PRIOR_WEIGHT;
			lines.add(Sum.of(Part.of("Pace"), "(last steps of +1 cold × their average + " + plainNumber(w) + " × your usual pace) ÷ (steps + "
					+ plainNumber(w) + ")",
					List.of(Part.of("(" + fit.kept() + " × " + two(fit.mean()) + "s + " + plainNumber(w) + " × "), usualPart(),
							Part.of(") ÷ " + plainNumber(fit.kept() + w))),
					Part.of(two(pace) + "s a cold"), pace, x -> (x[0] * x[1] + x[3] * x[2]) / (x[0] + x[3]), fit.kept(), fit.mean(), fit.prior(), w));
		} else if (fit.kept() > 0) {
			lines.add(Sum.of(Part.of("Pace"), "average of the last steps of +1 cold", List.of(Part.of(fit.kept() + " steps")),
					Part.of(two(pace) + "s a cold"), pace, x -> x[0], fit.mean()));
		} else {
			lines.add(Sum.of(Part.of("Pace"), "your usual pace, no steps yet", List.of(usualPart()), Part.of(two(pace) + "s a cold"), pace, x -> x[0], fit.prior()));
		}
		lines.add(new Say(List.of(Part.of("§7The last " + FreezeClock.WINDOW + fit.counted() + " count, steps under " + plainNumber(FreezeClock.TOO_FAST)
				+ " or over " + plainNumber(FreezeClock.TOO_SLOW) + " times the middle one left out (mob hits, campfires): " + fit.kept() + " of "
				+ fit.gaps() + " kept."))));
	}

	private void shaftGain() {
		lines.add(new Sub("Entry title and Shaft gain"));
		Verdict verdict = Verdict.of(verdicts, n, m.id(), m.corpses());
		if (verdict == null) {
			lines.add(new Say(List.of(Part.of(n.own() ? "§7No price for its gems yet."
					: !n.ownPace() ? "§7Shows once your own pace is tracked: Efficiency, Gems per block and ticks from a mined shaft."
					: "§7Shows once your own spawns are tracked: Average spawn and Coins per spawn."))));
			return;
		}
		ShaftModel.Shaft cell = row.lapis().get(lapis);
		double gain = cell.gain();
		String text = sheet.signed(verdict.gain(), g.band(opened.coins()));
		if (g.metal().opened()) {
			List<String> metal = g.metal().in(m.corpses());
			double keys = g.metal().of(metal);
			lines.add(Sum.of(Part.of("Shaft gain"), "its Lapis cell + (metal corpses here − usual) × Pristine + Keys here − the cell's",
					List.of(Part.of(Coins.signed(gain) + " + (" + metal.size() + " − " + two(cell.metal()) + ") × " + coins(cell.pristine()) + " + "
							+ Coins.signed(keys) + " − " + Coins.signed(cell.keys()))),
					Part.of(text), verdict.gain(), x -> x[0] + (x[1] - x[2]) * x[3] + x[4] - x[5], gain, metal.size(), cell.metal(), cell.pristine(), keys,
					cell.keys()));
			return;
		}
		boolean same = row == c.lr() && lapis == c.k();
		lines.add(Sum.of(Part.of("Shaft gain"), "the cell for this layout and its Lapis count",
				List.of(Part.of(sheet.shaftName(m.id()) + ", " + GuideText.lapis(lapis) + ": "), Part.of(verdict.text())),
				same ? jump(Coins.signed(verdict.gain()), "gain") : Part.of(text), verdict.gain(), x -> x[0], gain));
	}

	private void campfires() {
		lines.add(new Sub("Campfire gain"));
		double freeze = n.get(NumberId.FREEZE);
		boolean said = false;
		for (int placed = m.placed(); placed <= m.placed() + 1; placed++) {
			Double gain = Verdict.campfire(verdicts, n, m.id(), m.corpses(), placed);
			if (gain == null) {
				if (!said) lines.add(new Say(List.of(Part.of("§7Needs your own numbers and a campfire price."))));
				said = true;
				continue;
			}
			ShaftModel.Shaft shaft = row.lapis().get(lapis);
			double after = Math.max(0, shaft.route() - c.fullMining());
			double extra = Math.min(ColdModel.campfireSeconds(freeze, placed + 1), after) - Math.min(ColdModel.campfireSeconds(freeze, placed), after);
			double cost = g.campfireCost();
			double rate = opened.extraSecond();
			lines.add(Sum.of(Part.of(ordinal(placed + 1) + " campfire"),
					placed == m.placed() ? "Adds × (Extra rate − Best loop) − Costs" : "same, it adds less",
					List.of(Part.of(dur(extra) + " × " + hour(rate) + " − " + coins(cost))), Part.of(sheet.signed(gain, g.band(opened.coins()))), gain, x -> x[0] * x[1] - x[2], extra, rate, cost));
		}
	}

	private void keys() {
		lines.add(new Sub("Key corpse, looted now"));
		double left = Verdict.left(g, n, m.id(), m.insideMillis(), m.placed());
		double route = row.lapis().getFirst().route();
		double mining = Math.min(c.fullMining(), route);
		double done = Math.max(0, inside - c.setup());
		double until = Math.min(c.fullMining() + ColdModel.campfireSeconds(n.get(NumberId.FREEZE), m.placed()), route);
		lines.add(Sum.of(Part.of("Mining left"), "(Mining time, campfires in − mined so far) ÷ Mining time",
				List.of(Part.of("(" + dur(until) + " − " + dur(done) + ") ÷ " + dur(mining))), Part.of(Format.percent(left)), left, x -> x[2] <= 0 ? 0 : Math.max(0, (x[0] - x[1]) / x[2]), until, done, mining));
		boolean any = false;
		boolean leaving = Verdict.leaving(verdicts, n, m.id(), m.corpses(), m.placed(), m.mining());
		double loot = g.keyLoot();
		for (String type : m.keys()) {
			Double gain = Verdict.keyNow(verdicts, n, m.id(), m.corpses(), type, m.insideMillis(), m.placed(), m.mining());
			Double key = g.keyCosts().get(type);
			if (gain == null || key == null) continue;
			any = true;
			Part result = Part.of(sheet.signed(gain, g.keyBand()));
			if (leaving) {
				lines.add(Sum.of(Part.of(type + " key"), "Loot − Key, you skip it", List.of(Part.of(coins(loot) + " − " + coins(key))), result, gain,
						x -> x[0] - x[1], loot, key));
				continue;
			}
			double pristine = row.lapis().get(lapis).pristine();
			lines.add(Sum.of(Part.of(type + " key"), "Loot + Pristine × Mining left − Key",
					List.of(Part.of(coins(loot) + " + " + coins(pristine) + " × " + Format.percent(left) + " − " + coins(key))), result, gain,
					x -> x[0] + x[1] * Math.max(0, x[2]) - x[3], loot, pristine, left, key));
		}
		if (!any) lines.add(new Say(List.of(Part.of(real && m.keys().isEmpty() ? "§7No key corpse left to loot." : "§7No key price or own numbers yet."))));
	}

	private Moment example() {
		GameData.Gem gem = c.row().gem();
		ShaftId id = c.layout() == null ? new ShaftId(gem.code(), gem.code(), null) : new ShaftId(c.layout().id(), gem.code(), c.layout().variant());
		List<Corpse> corpses = new ArrayList<>();
		for (int i = 0; i < c.k(); i++) corpses.add(new Corpse(CorpseType.LAPIS.label(), true));
		for (int i = c.k(); i < 2; i++) corpses.add(new Corpse(CorpseType.UMBER.label(), false));
		double at = Math.min(EXAMPLE_SECONDS, n.get(NumberId.FREEZE) / 2);
		List<ColdStep> steps = new ArrayList<>();
		steps.add(new ColdStep(0, 0));
		for (int level = 1; level < ColdModel.FREEZE_COLD; level++) {
			double step = ColdModel.seconds(level * usual);
			if (step > at) break;
			steps.add(new ColdStep(Math.round(step * 1000), -level));
		}
		List<String> keys = new ArrayList<>(g.keyCosts().keySet());
		Collections.sort(keys);
		return new Moment(id, corpses, Math.round(at * 1000), steps, 0, keys, true);
	}

	private Part usualPart() {
		Num freeze = n.num(NumberId.FREEZE);
		boolean fromFreeze = prior == null || freeze.source() != Source.START;
		return new Part(two(usual) + "s", Mark.CALCULATED, List.of("§fYour usual cold pace", Mark.CALCULATED.line(),
				"§7" + (fromFreeze ? "From Freeze after, " + clock(n.get(NumberId.FREEZE)) : "From your last cold shafts in the journal")), null, -1);
	}

	private static String ordinal(int n) {
		return switch (n) {
			case 1 -> "1st";
			case 2 -> "2nd";
			case 3 -> "3rd";
			default -> n + "th";
		};
	}
}
