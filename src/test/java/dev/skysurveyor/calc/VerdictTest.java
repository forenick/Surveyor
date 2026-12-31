package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VerdictTest {
	private static final YourNumbers PLAYER = ShaftModelTest.numbers(ShaftModelTest.player(), "PERI");
	private static final ShaftModel.Guide GUIDE = ShaftModel.run(PLAYER, ShaftModelTest.PRICES, 2_810_000.0, GameData.defaults());

	private static ShaftId id(String type) {
		return new ShaftId(type + "_1", type, "1");
	}

	private static List<Corpse> corpses(String... types) {
		return java.util.Arrays.stream(types).map(t -> new Corpse(t, false)).toList();
	}

	@Test
	void lapisDecideIt() {
		assertEquals(expected(Verdict.State.SKIP, "PERI", 0), Verdict.of(GUIDE, PLAYER, id("PERI"), corpses("Umber", "Tungsten")));
		assertEquals(expected(Verdict.State.CLOSE, "PERI", 1), Verdict.of(GUIDE, PLAYER, id("PERI"), corpses("Lapis", "Umber")));
		assertEquals(expected(Verdict.State.MINE, "PERI", 2), Verdict.of(GUIDE, PLAYER, id("PERI"), corpses("Lapis", "Lapis", "Tungsten")));
		assertEquals(expected(Verdict.State.SKIP, "RUBY", 4), Verdict.of(GUIDE, PLAYER, id("RUBY"), corpses("Lapis", "Lapis", "Lapis", "Lapis")));
	}

	private static Verdict expected(Verdict.State state, String gem, int lapis) {
		return new Verdict(state, GUIDE.row(gem).lapis().get(lapis).gain(), MetalCorpses.NONE);
	}

	@Test
	void saysTheGain() {
		assertEquals("§cSkip: -69.7k §7over leaving", new Verdict(Verdict.State.SKIP, -69_672.6, MetalCorpses.NONE).text());
		assertEquals("§eYour call: +612.3k §7over leaving", new Verdict(Verdict.State.CLOSE, 612_317.5, MetalCorpses.NONE).text());
		assertEquals("§aMine: +1.3M §7over leaving", new Verdict(Verdict.State.MINE, 1_294_307.5, MetalCorpses.NONE).text());
	}

	@Test
	void campfire() {
		ShaftModel.Shaft two = GUIDE.row("PERI").lapis().get(2);
		assertEquals(two.campfire(), Verdict.campfire(GUIDE, PLAYER, id("PERI"), corpses("Lapis", "Lapis"), 0), 1e-6);
		assertEquals(-1_975_081.3, two.campfire(), 0.5);
		double perCold = ColdModel.exposure(755) / 100;
		double second = ColdModel.secondsUntil(200, perCold) - ColdModel.secondsUntil(150, perCold);
		assertEquals(second * two.extraSecond() - 2_810_000, Verdict.campfire(GUIDE, PLAYER, id("PERI"), corpses("Lapis", "Lapis"), 1), 1e-6);
	}

	private static double left(ShaftModel.Guide guide, long insideMillis, int placed) {
		return Verdict.left(guide, PLAYER, null, insideMillis, placed);
	}

	@Test
	void keyCorpseLosesItsPristineAsTheShaftRunsOut() {
		ShaftModel.Guide keyed = ShaftModel.run(PLAYER, ShaftModelTest.PRICES, 2_810_000.0, java.util.Map.of("Tungsten", 3_213_703.1), MetalCorpses.NONE,
				GameData.defaults());
		List<Corpse> corpses = corpses("Lapis", "Lapis", "Tungsten");
		double start = 681_990.0 + 2_989_000 - 3_213_703.1;
		assertEquals(start, Verdict.key(keyed, PLAYER, id("PERI"), corpses, "Tungsten", 1), 0.5);
		assertEquals(start - 681_990.0 / 2, Verdict.key(keyed, PLAYER, id("PERI"), corpses, "Tungsten", 0.5), 0.5);
		assertEquals(1, left(keyed, 30_000, 0), 1e-9, "still setting up");
		assertEquals(0.5, left(keyed, 413_500, 0), 1e-9);
		assertEquals(0, left(keyed, 900_000, 0), 1e-9);
		double perCold = ColdModel.exposure(755) / 100;
		double campfire = ColdModel.secondsUntil(150, perCold) - 755;
		assertEquals((683 + campfire - 828) / 683, left(keyed, 900_000, 1), 1e-9, "past the old freeze, still mining");
		double withFire = left(keyed, 180_000, 1);
		assertEquals(start - 681_990.0 * (1 - withFire), Verdict.key(keyed, PLAYER, id("PERI"), corpses, "Tungsten", withFire), 0.5);
		assertEquals(true, withFire > 1);
	}

	@Test
	void aSkipHasNoPristineInItsKey() {
		ShaftModel.Guide keyed = ShaftModel.run(PLAYER, ShaftModelTest.PRICES, 2_810_000.0, java.util.Map.of("Tungsten", 3_213_703.1), MetalCorpses.NONE,
				GameData.defaults());
		double loot = 2_989_000 - 3_213_703.1;
		double pristine = keyed.row("PERI").lapis().getFirst().pristine();
		List<Corpse> skip = corpses("Umber", "Tungsten");
		assertEquals(Verdict.State.SKIP, Verdict.of(keyed, PLAYER, id("PERI"), skip).state());
		for (long inside : new long[] {10_000, 100_000}) {
			assertEquals(loot, Verdict.keyNow(keyed, PLAYER, id("PERI"), skip, "Tungsten", inside, 0, false), 0.5);
		}
		double left = Verdict.left(keyed, PLAYER, id("PERI"), 100_000, 0);
		assertEquals(loot + pristine * left, Verdict.keyNow(keyed, PLAYER, id("PERI"), skip, "Tungsten", 100_000, 0, true), 0.5);
		assertEquals(true, Verdict.keyNow(keyed, PLAYER, id("PERI"), skip, "Tungsten", 10_000, 1, false) > 0, "campfire down");
		assertEquals(loot + pristine, Verdict.keyNow(keyed, PLAYER, id("PERI"), corpses("Lapis", "Lapis", "Tungsten"), "Tungsten", 10_000, 0, false), 0.5);
		assertNull(Verdict.keyNow(keyed, PLAYER, id("PERI"), skip, "Umber", 10_000, 0, false), "no key price");
	}

	@Test
	void noCampfirePriceIsNoCampfireGain() {
		ShaftModel.Guide unpriced = ShaftModel.run(PLAYER, ShaftModelTest.PRICES, null, GameData.defaults());
		assertNull(Verdict.campfire(unpriced, PLAYER, id("PERI"), corpses("Lapis", "Lapis"), 0));
		assertNull(unpriced.row("PERI").lapis().get(2).campfire());
		assertNull(unpriced.row("PERI").campfireFrom(s -> -1e12));
		assertEquals(GUIDE.row("PERI").lapis().get(2).gain(), unpriced.row("PERI").lapis().get(2).gain(), 1e-6);
	}

	@Test
	void ownTicksOnAnotherGemAreEnough() {
		EnumMap<NumberId, Num> nums = new EnumMap<>(PLAYER.numbers());
		nums.put(NumberId.TICKS_4000, new Num(11, Source.CALCULATED, null, 0, null));
		nums.put(NumberId.TICKS_3000, new Num(8, Source.TRACKED, 8.0, 5, "shafts"));
		YourNumbers jadeOnly = new YourNumbers(nums, "JADE", YourNumbers.PerState.NONE);
		assertEquals(true, jadeOnly.ownPace());
		nums.put(NumberId.TICKS_3000, new Num(8, Source.CALCULATED, null, 0, null));
		assertEquals(false, new YourNumbers(nums, "JADE", YourNumbers.PerState.NONE).ownPace());
	}

	@Test
	void theLayoutYouAreInDecides() {
		YourNumbers.LayoutNum slow = ShaftModelTest.layout(new Num(0.55, Source.SET, null, 0, null), 0.5);
		YourNumbers.LayoutNum fast = ShaftModelTest.layout(new Num(0.75, Source.SET, null, 0, null), 0.5);
		YourNumbers yours = PLAYER.withLayouts(java.util.Map.of("PERI_1", slow, "PERI_2", fast));
		ShaftModel.Guide guide = ShaftModel.run(yours, ShaftModelTest.PRICES, 2_810_000.0, GameData.defaults());
		List<Corpse> corpses = corpses("Lapis", "Tungsten");
		double one = Verdict.of(guide, yours, new ShaftId("PERI_1", "PERI", "1"), corpses).gain();
		double two = Verdict.of(guide, yours, new ShaftId("PERI_2", "PERI", "2"), corpses).gain();
		assertEquals(guide.row("PERI", "1").lapis().get(1).gain(), one, 1e-6);
		assertEquals(guide.row("PERI", "2").lapis().get(1).gain(), two, 1e-6);
		assertEquals(0.75 / 0.55, guide.row("PERI", "2").lapis().get(1).gems() / guide.row("PERI", "1").lapis().get(1).gems(), 1e-9);
		assertEquals(guide.row("PERI").lapis().get(1).gain(), Verdict.of(guide, yours, new ShaftId("PERI_C", "PERI", "C"), corpses).gain(), 1e-6);
		assertEquals((one + two) / 2, guide.row("PERI").lapis().get(1).gain(), 1e-6);
	}

	@Test
	void nothingToSay() {
		assertNull(Verdict.of(GUIDE, PLAYER, id("TUNG"), corpses("Lapis")), "not a gem shaft");
		assertNull(Verdict.of(GUIDE, PLAYER, id("PERI"), List.of()), "corpses not known yet");
		assertNull(Verdict.of(null, PLAYER, id("PERI"), corpses("Lapis")), "no prices");
		assertNull(Verdict.of(GUIDE, PLAYER, null, corpses("Lapis")), "shaft id not read yet");
		EnumMap<NumberId, Num> nums = new EnumMap<>(PLAYER.numbers());
		nums.put(NumberId.EFFICIENCY, new Num(0.65, Source.START, null, 0, null));
		assertNull(Verdict.of(GUIDE, new YourNumbers(nums, "PERI", YourNumbers.PerState.NONE), id("PERI"), corpses("Lapis")), "pace not tracked yet");
	}

	@Test
	void saysWhyWhileThePaceIsntYours() {
		EnumMap<NumberId, Num> nums = new EnumMap<>(PLAYER.numbers());
		nums.put(NumberId.EFFICIENCY, new Num(0.65, Source.START, null, 0, null));
		YourNumbers starting = new YourNumbers(nums, "PERI", YourNumbers.PerState.NONE);
		assertEquals("§7Mine or skip: after you mine a shaft for 5 minutes", Verdict.waiting(GUIDE, starting, id("PERI"), corpses("Lapis")));
		assertNull(Verdict.waiting(GUIDE, PLAYER, id("PERI"), corpses("Lapis")), "own numbers = a verdict");
		assertNull(Verdict.waiting(GUIDE, starting, id("TUNG"), corpses("Lapis")), "not a gem shaft");
		assertNull(Verdict.waiting(GUIDE, starting, id("PERI"), List.of()), "corpses not known yet");
		assertNull(Verdict.waiting(null, starting, id("PERI"), corpses("Lapis")), "not built or no prices");
		YourNumbers nothing = with(starting, NumberId.SPAWN, Source.START);
		assertEquals("§7Mine or skip: after 5 spawns and a shaft mined for 5 minutes", Verdict.waiting(GUIDE, nothing, id("PERI"), corpses("Lapis")));
	}

	private static YourNumbers with(YourNumbers numbers, NumberId id, Source source) {
		return numbers.withNum(id, new Num(numbers.get(id), source, null, 0, null));
	}

	@Test
	void ownShaftsVsStartingSpawnsIsNoVerdict() {
		for (NumberId id : List.of(NumberId.SPAWN, NumberId.COINS_PER_SPAWN)) {
			YourNumbers mix = with(PLAYER, id, Source.START);
			assertEquals(true, mix.ownPace());
			assertEquals(false, mix.ownSpawns(), id.name());
			assertNull(Verdict.of(GUIDE, mix, id("PERI"), corpses("Lapis")), id.name());
			assertNull(Verdict.band(GUIDE, mix, id("PERI"), corpses("Lapis")));
			assertNull(Verdict.campfire(GUIDE, mix, id("PERI"), corpses("Lapis"), 0));
			assertNull(Verdict.keyNow(GUIDE, mix, id("PERI"), corpses("Tungsten"), "Tungsten", 10_000, 0, false));
			assertEquals("§7Mine or skip: after 5 spawns", Verdict.waiting(GUIDE, mix, id("PERI"), corpses("Lapis")));
		}
	}

	@Test
	void ownSpawnsVsStartingShaftsIsNoVerdict() {
		YourNumbers mix = with(PLAYER, NumberId.GEMS_PER_BLOCK, Source.START);
		assertEquals(true, mix.ownSpawns());
		assertEquals(false, mix.own());
		assertNull(Verdict.of(GUIDE, mix, id("PERI"), corpses("Lapis")));
	}

	@Test
	void scaledAndTypedSpawnNumbersAreOwn() {
		for (Source source : List.of(Source.CALCULATED, Source.SET)) {
			YourNumbers numbers = with(PLAYER, NumberId.COINS_PER_SPAWN, source);
			assertEquals(true, numbers.own(), source.name());
			assertEquals(Verdict.State.CLOSE, Verdict.of(GUIDE, numbers, id("PERI"), corpses("Lapis")).state());
		}
		YourNumbers rest = with(with(PLAYER, NumberId.NOT_MINING, Source.START), NumberId.BACK_MINED, Source.START);
		assertEquals(true, rest.own());
	}

	@Test
	void aShaftWithoutGemsStillSaysIfTheKeyPays() {
		ShaftModel.Guide keyed = ShaftModel.run(PLAYER, ShaftModelTest.PRICES, 2_810_000.0, java.util.Map.of("Tungsten", 3_213_703.1), MetalCorpses.NONE,
				GameData.defaults());
		for (String type : List.of("UMBE", "TUNG", "TITA", "LITT")) {
			assertEquals(2_989_000 - 3_213_703.1, Verdict.keyNow(keyed, PLAYER, id(type), corpses("Tungsten"), "Tungsten", 100_000, 0, true), 0.5, type);
			assertNull(Verdict.keyNow(keyed, PLAYER, id(type), corpses("Umber"), "Umber", 100_000, 0, true), "no key price");
		}
	}
}
