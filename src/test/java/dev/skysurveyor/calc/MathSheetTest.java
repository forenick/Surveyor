package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.MathSheet.Sum;
import dev.skysurveyor.calc.YourNumbers.LayoutNum;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.Shaft.ColdStep;
import dev.skysurveyor.detection.ShaftId;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MathSheetTest {
	private static final GameData DATA = GameData.defaults();
	private static final ShaftNames NAMES = ShaftNames.defaults();
	private static final MathSheet.Prices PRICES = new MathSheet.Prices(gem -> "Flawless", "insta-sell");
	private static final Map<String, Double> KEYS = Map.of("Tungsten", 3_213_703.0, "Umber", 3_705_229.0);

	static YourNumbers seeded() {
		YourNumbers base = ShaftModelTest.numbers(ShaftModelTest.player(), "PERI");
		Map<String, LayoutNum> layouts = new LinkedHashMap<>();
		layouts.put("PERI_1", new LayoutNum(eff(0.64, Source.TRACKED), route(1479, Source.CALCULATED), 31, 31, 76, null));
		layouts.put("PERI_2", new LayoutNum(eff(0.61, Source.SET), route(1300, Source.TRACKED), 24, 24, 76, null));
		layouts.put("PERI_C", new LayoutNum(eff(0.58, Source.CALCULATED), route(0, Source.START), 21, 21, 76, null));
		layouts.put("CITR_1", new LayoutNum(eff(0.66, Source.CALCULATED), route(784, Source.CALCULATED), 1, 1, 3, null));
		layouts.put("CITR_2", new LayoutNum(eff(0.66, Source.CALCULATED), route(1038, Source.CALCULATED), 1, 1, 3, 0.66));
		layouts.put("CITR_C", new LayoutNum(eff(0.66, Source.CALCULATED), route(0, Source.START), 1, 1, 3, null));
		layouts.put("TOPA_1", new LayoutNum(eff(0.6, Source.CALCULATED), route(1937, Source.CALCULATED), 6, 6, 6, null));
		return base.withLayouts(layouts).withSpeed(new YourNumbers.Speed(new Num((90_000 / 8.5 + 120_000 / 10.5) / 2, Source.CALCULATED, null, 7, "shafts"),
				90_000 / 8.5, 120_000 / 10.5, false)).withNum(NumberId.TICKS_3500, base.num(NumberId.TICKS_3500).withDetail(new YourNumbers.Open(9, 10)));
	}

	private static YourNumbers inFiesta(YourNumbers plain, Map<NumberId, Num> nums, Fiesta.State now,
			Map<NumberId, Map<Fiesta.State, YourNumbers.StateNum>> states) {
		return new YourNumbers(nums, plain.spawnGem(), new YourNumbers.PerState(now, states), plain.layouts(), plain.speed(), null);
	}

	private static MathSheet.Sheet sheet(ShaftModel.Guide guide, YourNumbers numbers, String code, int layout, int lapis) {
		return MathSheet.build(guide, guide, numbers, DATA, NAMES, new MathSheet.Pick(code, layout, lapis), PRICES, null, null, null, Unsure.NONE, 0);
	}

	private static Num eff(double value, Source source) {
		return new Num(value, source, source == Source.SET ? 0.63 : null, 3, "shafts");
	}

	private static Num route(double value, Source source) {
		return new Num(value, source, null, source == Source.TRACKED ? 2 : 0, "shafts");
	}

	private static MetalCorpses metal(YourNumbers n) {
		return MetalCorpses.of(n.get(NumberId.KEY_LOOT), KEYS, DATA);
	}

	private static ShaftModel.Guide guide(YourNumbers n) {
		return ShaftModel.run(n, ShaftModelTest.PRICES, 3_250_000.0, KEYS, MetalCorpses.NONE, DATA);
	}

	@Test
	void copiedTextHasNoWindowsLineEndings() {
		YourNumbers n = seeded();
		assertFalse(sheet(guide(n), n, "PERI", 0, 1).plain().contains("\r"));
	}

	@Test
	void hoversNameNoInternalSources() {
		YourNumbers n = seeded();
		for (MathSheet.Section section : sheet(guide(n), n, "PERI", 0, 1).sections()) {
			for (MathSheet.Line line : section.lines()) {
				if (!(line instanceof Sum sum)) continue;
				for (MathSheet.Part part : sum.numbers()) {
					for (String hover : part.tip()) assertFalse(hover.matches(".*([Rr]esearch \\d|[Gg]ame log \\d|\\bCW ).*"), hover);
				}
			}
		}
	}

	@Test
	void resultsAreTheGuides() {
		YourNumbers n = seeded();
		resultsAre(guide(n), n);
	}

	@Test
	void resultsAreTheGuidesWithMetalCorpses() {
		YourNumbers n = seeded();
		for (double loot : new double[] {0, 3_400_000, 9_000_000}) {
			YourNumbers rich = n.withNum(NumberId.KEY_LOOT, new Num(loot, Source.SET, null, 0, null));
			resultsAre(ShaftModel.run(rich, ShaftModelTest.PRICES, 3_250_000.0, KEYS, metal(rich), DATA), rich);
		}
	}

	@Test
	void liveGainCountsTheMetalCorpsesInYourShaft() {
		YourNumbers n = seeded();
		ShaftModel.Guide g = ShaftModel.run(n, ShaftModelTest.PRICES, 3_250_000.0, KEYS, metal(n), DATA);
		ShaftId id = new ShaftId("CITR_2", "CITR", "2");
		List<Corpse> corpses = List.of(new Corpse("Lapis", true), new Corpse("Tungsten", false), new Corpse("Umber", true));
		MathSheet.Moment moment = new MathSheet.Moment(id, corpses, 60_000, List.of(new ColdStep(2_000, 0)), 0, List.of("Tungsten"), true);
		MathSheet.Sheet sheet = MathSheet.build(g, g, n, DATA, NAMES, new MathSheet.Pick("CITR", 1, 1), PRICES, moment, 4.0, null, Unsure.NONE, 0);
		for (String name : List.of("Shaft gain", "1st campfire")) {
			Sum sum = last(sheet, "live", name);
			assertEquals(name.equals("Shaft gain") ? Verdict.of(g, n, id, corpses).gain() : Verdict.campfire(g, n, id, corpses, 0), sum.value(), 1e-6);
			assertEquals(sum.value(), sum.check().applyAsDouble(sum.inputs()), 1e-3);
		}
	}

	private static void resultsAre(ShaftModel.Guide g, YourNumbers n) {
		int sheets = 0;
		for (ShaftModel.Row row : g.rows()) {
			List<GameData.Layout> layouts = MathSheet.layouts(g, DATA, row.gem().code());
			for (int li = 0; li < Math.max(1, layouts.size()); li++) {
				for (int k = g.metal().least(); k <= ShaftModel.MAX_CORPSES; k++) {
					MathSheet.Sheet sheet = sheet(g, n, row.gem().code(), li, k);
					assertNotNull(sheet);
					String what = sheet.plain().lines().findFirst().orElse("");
					ShaftModel.Row lr = layouts.isEmpty() ? row : g.layouts().get(layouts.get(li).id());
					ShaftModel.Shaft shaft = lr.lapis().get(k);
					Sum gain = last(sheet, "gain", layouts.size() > 1 ? "Row" : "Shaft gain");
					assertEquals(row.lapis().get(k).gain(), gain.value(), 1e-6, what);
					assertEquals(g.leaving(), last(sheet, "leave", "Best loop").value(), 1e-9, what);
					assertEquals(shaft.coins(), last(sheet, "coins", "Coins").value(), 1e-6, what);
					assertEquals(shaft.campfire(), last(sheet, "campfire", "Campfire gain").value(), 1e-6, what);
					for (String type : KEYS.keySet()) {
						assertEquals(g.keyGain(lr, k, type), last(sheet, "key", type + " key").value(), 1e-6, what);
					}
					for (MathSheet.Section section : sheet.sections()) {
						for (MathSheet.Line line : section.lines()) {
							if (!(line instanceof Sum sum) || sum.check() == null) continue;
							double again = sum.check().applyAsDouble(sum.inputs());
							assertEquals(sum.value(), again, Math.max(1e-3, 1e-6 * Math.abs(sum.value())), what + " " + section.title() + " " + sum.name().text());
						}
					}
					String plain = sheet.plain();
					assertFalse(plain.contains("§"), what);
					assertFalse(plain.contains(" · "), what);
					sheets++;
				}
			}
		}
		assertEquals((ShaftModel.MAX_CORPSES + 1 - g.metal().least()) * (12 + 2 + 2), sheets);
	}

	@Test
	void fiestaScaledGemsPerBlock() {
		YourNumbers plain = seeded();
		double donor = plain.get(NumberId.GEMS_PER_BLOCK);
		double cole = donor * DATA.value("fiesta_fortune");
		Map<NumberId, Num> nums = new EnumMap<>(plain.numbers());
		nums.put(NumberId.GEMS_PER_BLOCK, new Num(cole, Source.CALCULATED, null, 7, "shafts"));
		Map<Fiesta.State, YourNumbers.StateNum> states = new EnumMap<>(Fiesta.State.class);
		states.put(Fiesta.State.NONE, new YourNumbers.StateNum(new Num(donor, Source.TRACKED, donor, 7, "shafts")));
		states.put(Fiesta.State.COLE, new YourNumbers.StateNum(nums.get(NumberId.GEMS_PER_BLOCK), List.of(Fiesta.State.NONE), false));
		YourNumbers n = inFiesta(plain, nums, Fiesta.State.COLE, Map.of(NumberId.GEMS_PER_BLOCK, states));
		ShaftModel.Guide g = guide(n);
		MathSheet.Sheet sheet = sheet(g, n, "JASP", 0, 2);
		Sum gpb = last(sheet, "coins", "Gems per block");
		assertEquals(cole, gpb.value(), 1e-9);
		assertEquals(cole, gpb.check().applyAsDouble(gpb.inputs()), 1e-9);
		assertTrue(sheet.plain().startsWith("Surveyor calculator: Jasper"));
		assertTrue(sheet.plain().contains(", Cole"));
	}

	@Test
	void aMixedStateShowsItsSum() {
		YourNumbers plain = seeded();
		Map<NumberId, Num> nums = new EnumMap<>(plain.numbers());
		nums.put(NumberId.GEMS_PER_BLOCK, new Num(140, Source.TRACKED, 200.0, 1, "shafts", new YourNumbers.Mixed(125, 4, 5), null));
		nums.put(NumberId.COINS_PER_SPAWN, new Num(1_500_000, Source.TRACKED, 2_000_000.0, 5, "spawns", new YourNumbers.Mixed(1_000_000, 5, 10), null));
		Map<NumberId, Map<Fiesta.State, YourNumbers.StateNum>> states = new EnumMap<>(NumberId.class);
		for (NumberId id : List.of(NumberId.GEMS_PER_BLOCK, NumberId.COINS_PER_SPAWN)) {
			states.put(id, Map.of(Fiesta.State.COLE, new YourNumbers.StateNum(nums.get(id), List.of(Fiesta.State.NONE), false)));
		}
		YourNumbers n = inFiesta(plain, nums, Fiesta.State.COLE, states);
		MathSheet.Sheet sheet = sheet(guide(n), n, "JASP", 0, 2);
		for (NumberId id : List.of(NumberId.GEMS_PER_BLOCK, NumberId.COINS_PER_SPAWN)) {
			Sum sum = last(sheet, "yours", id.displayName());
			assertEquals(n.get(id), sum.check().applyAsDouble(sum.inputs()), 1e-6, id.name());
			assertTrue(sum.formula().contains("scaled from your other states"), id.name());
		}
	}

	@Test
	void fiestaDropsAddUpInOtherDrops() {
		YourNumbers plain = seeded();
		YourNumbers.FiestaDrops drops = new YourNumbers.FiestaDrops(100_000, 2_000, 90, 7);
		for (YourNumbers.Mixed mix : new YourNumbers.Mixed[] {null, new YourNumbers.Mixed(400_000, 2, 5)}) {
			int own = mix == null ? 5 : 1;
			double value = mix == null ? 280_000 : 360_000;
			Map<NumberId, Num> nums = new EnumMap<>(plain.numbers());
			nums.put(NumberId.OTHER, new Num(value, Source.TRACKED, 280_000.0, own, "shafts", mix, null));
			Map<Fiesta.State, YourNumbers.StateNum> states = Map.of(Fiesta.State.FLASK,
					new YourNumbers.StateNum(nums.get(NumberId.OTHER), mix == null ? List.of() : List.of(Fiesta.State.NONE), false, drops));
			YourNumbers n = inFiesta(plain, nums, Fiesta.State.FLASK, Map.of(NumberId.OTHER, states));
			MathSheet.Sheet sheet = sheet(guide(n), n, "JASP", 0, 2);
			Sum yours = last(sheet, "yours", mix == null ? NumberId.OTHER.displayName() : "Other drops, yours");
			assertEquals(280_000, yours.value(), 1e-9);
			assertEquals(280_000, yours.check().applyAsDouble(yours.inputs()), 1e-9);
			assertTrue(yours.formula().endsWith("average over 7 shafts"));
			Sum shown = last(sheet, "yours", NumberId.OTHER.displayName());
			assertEquals(value, shown.value(), 1e-9);
			assertEquals(value, shown.check().applyAsDouble(shown.inputs()), 1e-6);
		}
	}

	@Test
	void gemsScaledFromTwoStatesAddUp() {
		YourNumbers plain = seeded();
		Map<NumberId, Num> nums = new EnumMap<>(plain.numbers());
		double value = (3 * 100 * 1.5 + 2 * 150 * 1.2) / 5;
		nums.put(NumberId.GEMS_PER_BLOCK, new Num(value, Source.CALCULATED, null, 5, "shafts"));
		Map<Fiesta.State, YourNumbers.StateNum> states = Map.of(Fiesta.State.FLASK,
				new YourNumbers.StateNum(nums.get(NumberId.GEMS_PER_BLOCK), List.of(Fiesta.State.NONE, Fiesta.State.COLE), false),
				Fiesta.State.NONE, new YourNumbers.StateNum(new Num(108, Source.TRACKED, 100.0, 3, "shafts", new YourNumbers.Mixed(120, 2, 5), null), List.of(Fiesta.State.COLE), false),
				Fiesta.State.COLE, new YourNumbers.StateNum(new Num(135, Source.TRACKED, 150.0, 2, "shafts", new YourNumbers.Mixed(125, 3, 5), null), List.of(Fiesta.State.NONE), false));
		YourNumbers n = inFiesta(plain, nums, Fiesta.State.FLASK, Map.of(NumberId.GEMS_PER_BLOCK, states));
		MathSheet.Sheet sheet = sheet(guide(n), n, "JASP", 0, 2);
		Sum gems = (Sum) sheet.sections().stream().filter(s -> s.id().equals("coins")).findFirst().orElseThrow().lines().stream()
				.filter(l -> l instanceof Sum s && s.name().text().equals("Gems per block")).findFirst().orElseThrow();
		assertEquals(value, gems.value(), 1e-9);
		assertEquals(value, gems.check().applyAsDouble(gems.inputs()), 1e-9);
		assertTrue(sheet.plain().contains("(3 × 100 × 1.5 + 2 × 150 × 1.2) ÷ 5"));
	}

	@Test
	void walkPeaksAtLeaving() {
		ShaftModel.Guide g = guide(seeded());
		double best = g.walk().stream().mapToDouble(ShaftModel.Step::loop).max().orElseThrow();
		assertEquals(g.leaving(), Math.max(best, 0), 1e-9);
		for (int i = 1; i < g.walk().size(); i++) assertTrue(g.walk().get(i - 1).rate() >= g.walk().get(i).rate());
	}

	@Test
	void exampleMomentFreezesOnTime() {
		YourNumbers n = seeded();
		ShaftModel.Guide g = guide(n);
		double freeze = n.get(NumberId.FREEZE);
		MathSheet.Sheet sheet = sheet(g, n, "PERI", 1, 2);
		assertEquals(freeze, last(sheet, "live", "Freeze at").value(), 1.5);
		ShaftId id = new ShaftId("PERI_2", "PERI", "2");
		List<Corpse> corpses = List.of(new Corpse("Lapis", true), new Corpse("Lapis", true));
		assertEquals(Verdict.of(g, n, id, corpses).gain(), last(sheet, "live", "Shaft gain").value(), 1e-9);
		assertEquals(Verdict.campfire(g, n, id, corpses, 0), last(sheet, "live", "1st campfire").value(), 1e-9);
		assertEquals(Verdict.campfire(g, n, id, corpses, 1), last(sheet, "live", "2nd campfire").value(), 1e-9);
		double left = Verdict.left(g, n, id, 360_000, 0);
		assertEquals(left, last(sheet, "live", "Mining left").value(), 1e-12);
		assertEquals(Verdict.key(g, n, id, corpses, "Tungsten", left), last(sheet, "live", "Tungsten key").value(), 1e-9);
	}

	@Test
	void aSkipShowsLootMinusKey() {
		YourNumbers n = seeded();
		ShaftModel.Guide g = guide(n);
		ShaftId id = new ShaftId("RUBY_C", "RUBY", "C");
		List<Corpse> corpses = List.of(new Corpse("Umber", false), new Corpse("Tungsten", false));
		assertEquals(Verdict.State.SKIP, Verdict.of(g, n, id, corpses).state());
		MathSheet.Moment moment = new MathSheet.Moment(id, corpses, 5_000, List.of(new ColdStep(2_000, 0)), 0, List.of("Tungsten"), false);
		MathSheet.Sheet sheet = MathSheet.build(g, g, n, DATA, NAMES, new MathSheet.Pick("RUBY", 2, 0), PRICES, moment, 4.0,
				new MathSheet.Scope("Last 5 sessions", 5, AverageSpawn.AVERAGE), Unsure.NONE, 0);
		Sum key = last(sheet, "live", "Tungsten key");
		assertEquals(g.keyGainSkipped("Tungsten"), key.value(), 1e-9);
		assertEquals(key.value(), key.check().applyAsDouble(key.inputs()), 1e-9);
	}

	@Test
	void liveMomentIsTheHuds() {
		YourNumbers n = seeded();
		ShaftModel.Guide g = guide(n);
		double prior = ColdModel.exposure(n.get(NumberId.FREEZE)) / ColdModel.FREEZE_COLD;
		List<ColdStep> steps = new ArrayList<>();
		steps.add(new ColdStep(2_000, 0));
		long at = 2_000;
		for (int cold = 1; cold <= 30; cold++) {
			at += cold == 12 ? 1_000 : 9_000 + (cold % 3) * 1_500;
			steps.add(new ColdStep(at, -(cold == 12 ? cold + 2 : cold > 12 ? cold + 2 : cold)));
		}
		ShaftId id = new ShaftId("CITR_2", "CITR", "2");
		List<Corpse> corpses = List.of(new Corpse("Lapis", true), new Corpse("Tungsten", false), new Corpse("Umber", true));
		long inside = at + 4_000;
		MathSheet.Moment moment = new MathSheet.Moment(id, corpses, inside, steps, 1, List.of("Tungsten"), true);
		MathSheet.Sheet sheet = MathSheet.build(g, g, n, DATA, NAMES, new MathSheet.Pick("CITR", 1, 1), PRICES, moment, prior,
				new MathSheet.Scope("Last 5 sessions", 5, AverageSpawn.AVERAGE), Unsure.NONE, 0);
		Long freezeAt = FreezeClock.freezeAt(steps, prior);
		assertEquals(freezeAt / 1000.0, last(sheet, "live", "Freeze at").value(), 1e-9);
		assertEquals(Math.max(0, freezeAt - inside) / 1000.0, last(sheet, "live", "Freeze in").value(), 1e-9);
		assertEquals(Verdict.campfire(g, n, id, corpses, 1), last(sheet, "live", "2nd campfire").value(), 1e-9);
		assertEquals(Verdict.campfire(g, n, id, corpses, 2), last(sheet, "live", "3rd campfire").value(), 1e-9);
		double left = Verdict.left(g, n, id, inside, 1);
		assertEquals(left, last(sheet, "live", "Mining left").value(), 1e-12);
		assertEquals(Verdict.key(g, n, id, corpses, "Tungsten", left), last(sheet, "live", "Tungsten key").value(), 1e-9);
		assertTrue(sheet.section("live").lines().stream().noneMatch(l -> l instanceof Sum sum && sum.name().text().equals("Umber key")));
		for (MathSheet.Line line : sheet.section("live").lines()) {
			if (line instanceof Sum sum && sum.check() != null)
			assertEquals(sum.value(), sum.check().applyAsDouble(sum.inputs()), 1e-3, sum.name().text());
		}
		MathSheet.Scope scope = new MathSheet.Scope("Last 5 sessions", 5, AverageSpawn.AVERAGE);
		MathSheet.Moment later = new MathSheet.Moment(id, corpses, inside + 7_000, steps, 2, List.of("Tungsten"), true);
		MathSheet.Sheet full = MathSheet.build(g, g, n, DATA, NAMES, new MathSheet.Pick("CITR", 1, 1), PRICES, later, prior, scope, Unsure.NONE, 0);
		MathSheet.Sheet swapped = MathSheet.withLive(sheet, g, g, n, DATA, NAMES, PRICES, later, prior, scope);
		assertNotEquals(sheet.plain(), full.plain());
		assertEquals(full.plain(), swapped.plain());
		assertEquals(full.sections().stream().map(x -> x.id() + x.number() + x.result().text()).toList(),
				swapped.sections().stream().map(x -> x.id() + x.number() + x.result().text()).toList());
		for (NumberId num : NumberId.values()) {
			Sum line = sheet.section("yours").lines().stream().filter(l -> l instanceof Sum sum && sum.name().text().equals(num.displayName()))
					.map(l -> (Sum) l).findFirst().orElseThrow();
			assertEquals(n.get(num), line.value(), 0, num.name());
		}
		assertTrue(sheet.plain().contains("Layout Citrine 2"));
		assertTrue(sheet.plain().contains("Route's efficiency"));
	}

	@Test
	void averageSpawnSaysHowItIsWorkedOut() {
		YourNumbers n = seeded();
		ShaftModel.Guide g = guide(n);
		Map<AverageSpawn, String> says = Map.of(AverageSpawn.AVERAGE, "Average spawn = average, same spawns as Coins per spawn",
				AverageSpawn.MIDDLE, "Average spawn = middle per session with 5 spawns, then middle of the sessions");
		says.forEach((how, text) -> {
			MathSheet.Sheet sheet = MathSheet.build(g, g, n, DATA, NAMES, new MathSheet.Pick("PERI", 1, 2), PRICES, null, null,
					new MathSheet.Scope("All-time", 5, how), Unsure.NONE, 0);
			assertTrue(sheet.plain().contains(text), sheet.plain());
		});
		assertNotEquals(NumberId.SPAWN.description(AverageSpawn.AVERAGE), NumberId.SPAWN.description(AverageSpawn.MIDDLE));
		assertEquals(NumberId.SETUP.description(AverageSpawn.AVERAGE), NumberId.SETUP.description(AverageSpawn.MIDDLE));
	}

	@Test
	void greyWithoutOwnNumbers() {
		YourNumbers own = seeded();
		ShaftModel.Guide g = guide(own);
		assertTrue(verdictText(sheet(g, own, "PERI", 1, 2)));
		for (NumberId id : List.of(NumberId.COINS_PER_SPAWN, NumberId.EFFICIENCY)) {
			YourNumbers n = own.withNum(id, new Num(own.get(id), Source.START, null, 0, null));
			for (ShaftModel.Row row : g.rows()) {
				for (int k = 0; k <= ShaftModel.MAX_CORPSES; k++) {
					MathSheet.Sheet sheet = sheet(g, n, row.gem().code(), 0, k);
					assertFalse(verdictText(sheet), id + " " + row.gem().name() + " " + k);
					assertTrue(sheet.section("gain").result().text().startsWith("§7"));
				}
			}
		}
	}

	@Test
	void noVerdictFromOldNumbersAfterAFailedBuild() {
		YourNumbers n = seeded();
		ShaftModel.Guide g = guide(n);
		ShaftId id = new ShaftId("CITR_2", "CITR", "2");
		List<Corpse> corpses = List.of(new Corpse("Lapis", true), new Corpse("Tungsten", false));
		MathSheet.Moment moment = new MathSheet.Moment(id, corpses, 60_000, List.of(new ColdStep(2_000, 0), new ColdStep(11_000, -1)), 0,
				List.of("Tungsten"), true);
		MathSheet.Pick pick = new MathSheet.Pick("CITR", 1, 1);
		MathSheet.Sheet good = MathSheet.build(g, g, n, DATA, NAMES, pick, PRICES, moment, 4.0, null, Unsure.NONE, 0);
		MathSheet.Sheet failed = MathSheet.build(g, null, n, DATA, NAMES, pick, PRICES, moment, 4.0, null, Unsure.NONE, 0);
		assertTrue(liveNames(good).containsAll(List.of("Shaft gain", "1st campfire", "Tungsten key")));
		assertEquals(List.of("Pace", "Freeze at", "Freeze in"), liveNames(failed));
		assertFalse(verdictText(failed));
		MathSheet.Sheet swapped = MathSheet.withLive(good, g, null, n, DATA, NAMES, PRICES, moment, 4.0, null);
		assertEquals(List.of("Pace", "Freeze at", "Freeze in"), liveNames(swapped));
		assertEquals(last(good, "gain", "Row").value(), last(failed, "gain", "Row").value());
	}

	private static List<String> liveNames(MathSheet.Sheet sheet) {
		return sheet.section("live").lines().stream().filter(l -> l instanceof Sum).map(l -> ((Sum) l).name().text()).toList();
	}

	private static boolean verdictText(MathSheet.Sheet sheet) {
		for (MathSheet.Section section : sheet.sections()) {
			List<String> texts = new ArrayList<>(List.of(section.result().text()));
			for (MathSheet.Line line : section.lines()) {
				if (line instanceof Sum sum) {
					texts.add(sum.result().text());
					sum.numbers().forEach(part -> texts.add(part.text()));
				} else if (line instanceof MathSheet.Say say) {
					say.parts().forEach(part -> texts.add(part.text()));
				}
			}
			for (String text : texts) {
				if (text.matches("(?s).*§[aec][+-].*|.*(Mine: |Your call: |Skip: |Green from|You skip it).*")) return true;
			}
		}
		return false;
	}

	private static Sum last(MathSheet.Sheet sheet, String section, String name) {
		Sum found = null;
		for (MathSheet.Line line : sheet.section(section).lines()) {
			if (line instanceof Sum sum && MathSheet.strip(sum.name().text()).equals(name)) found = sum;
		}
		assertNotNull(found, section + " has no " + name);
		return found;
	}

	@Test
	void copySaysTheBuildFailed() {
		YourNumbers n = seeded();
		MathSheet.Sheet sheet = sheet(guide(n), n, "JASP", 0, 2);
		assertEquals(sheet.plain(), sheet.plain(null));
		assertEquals("Couldn't work out your numbers, the log says why\n" + sheet.plain(), sheet.plain("§cCouldn't work out your numbers, the log says why"));
	}
}
