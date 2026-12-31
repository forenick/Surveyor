package dev.skysurveyor.hud;

import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.deployable.DeployableTimers;
import dev.skysurveyor.deployable.Deployables;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.hud.HudValue.Range;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.money.DropList;
import dev.skysurveyor.money.MeterView;
import dev.skysurveyor.money.RngMeter;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.skills.SkillLevels;

final class HudExamples {
	private static final long XP_PER_HOUR = 1_038_000L;

	private HudExamples() {
	}

	static HudData data() {
		HudData example = new HudData();
		example.inShaft = true;
		example.gemPrices = Map.of("JADE", 160_000.0, "ONYX", 168_000.0);
		return coins(skills(example))
				.put(HudValue.SESSION_SHAFTS, 6L)
				.put(HudValue.PICKAXE_ABILITY, "Mining Speed Boost: 23s")
				.put(HudValue.ABILITY_NAME, "Mining Speed Boost")
				.put(HudValue.ABILITY_TIME, "23s")
				.put(HudValue.SESSION_SHAFTS, Range.ALL_TIME, 412L)
				.put(HudValue.SHAFTS_PER_HOUR, 19.4)
				.put(HudValue.AVERAGE_SPAWN, 85_000L)
				.put(HudValue.AVERAGE_SPAWN, Range.SHAFT, 102_000L)
				.put(HudValue.AVERAGE_SPAWN, Range.ALL_TIME, 91_000L)
				.put(HudValue.SESSION_POWDER, Range.SHAFT, 7_120L)
				.put(HudValue.SESSION_POWDER, 43_436L)
				.put(HudValue.SESSION_POWDER, Range.PER_HOUR, 137_166L)
				.put(HudValue.SESSION_POWDER, Range.ALL_TIME, 1_204_310L)
				.put(HudValue.SESSION_CORPSE_FINE, Range.SHAFT, 3.1)
				.put(HudValue.SESSION_CORPSE_FINE, 15.6)
				.put(HudValue.SESSION_CORPSE_FINE, Range.PER_HOUR, 49.3)
				.put(HudValue.SESSION_CORPSE_FINE, Range.ALL_TIME, 412.8)
				.put(HudValue.MINED_METAL, Range.SHAFT, 41.2)
				.put(HudValue.MINED_METAL, 301.3)
				.put(HudValue.MINED_METAL, Range.PER_HOUR, 98.6)
				.put(HudValue.MINED_METAL, Range.ALL_TIME, 2_140.7)
				.put(HudValue.FOSSIL_ESSENCE, Range.SHAFT, 283L)
				.put(HudValue.FOSSIL_ESSENCE, 1_131L)
				.put(HudValue.FOSSIL_ESSENCE, Range.PER_HOUR, 566L)
				.put(HudValue.FOSSIL_ESSENCE, Range.ALL_TIME, 6_412L)
				.put(HudValue.SPAWN_TIMER, 102_000L)
				.put(HudValue.DRYSTREAK, 12L)
				.pity(new TabListParser.Pity(1_498, 2_000))
				.efficiency(69L)
				.freezeIn(308_000L)
				.shaftGain(1_500_000.0)
				.campfireGain(-2_000_000.0)
				.closeCall(700_000.0)
				.keyCorpses("§7Tungsten §a+400.0k")
				.efficiencyTrack(List.of(0.74, 0.81, 0.78, 0.58, 0.70, 0.68, 0.69, 0.52, 0.62, 0.78, 0.62), 0.68)
				.recentSpawns(List.of(new HudData.Spawn(16_000, "UMBE"), new HudData.Spawn(4_000, "TITA"), new HudData.Spawn(79_000, "FAIR"),
						new HudData.Spawn(81_000, "JASP"), new HudData.Spawn(41_000, "TUNG"), new HudData.Spawn(42_000, "CITR"), new HudData.Spawn(80_000, "ONYX"),
						new HudData.Spawn(93_000, "JADE"), new HudData.Spawn(81_000, "UMBE"), new HudData.Spawn(91_000, "TITA"), new HudData.Spawn(78_000, "SAPP"),
						new HudData.Spawn(98_000, "JASP")))
				.put(HudValue.SINCE_LAST_SHAFT, 48_000L)
				.put(HudValue.PORTAL_LEFT, 18_000L)
				.put(HudValue.SHAFT_COOLDOWN, 12_000L)
				.put(HudValue.CORPSES_LOOTED, Range.SHAFT, 2L)
				.put(HudValue.CORPSES_LOOTED, 9L)
				.put(HudValue.CORPSES_LOOTED, Range.PER_HOUR, 28L)
				.put(HudValue.CORPSES_LOOTED, Range.ALL_TIME, 172L)
				.put(HudValue.SESSION_TIME, 1_142_000L)
				.put(HudValue.SHAFTS_TODAY, 11L)
				.put(HudValue.PERSONAL_BEST, null, "session_rate", "26.5")
				.put(HudValue.PERSONAL_BEST, null, "session_shafts", "22")
				.put(HudValue.PERSONAL_BEST, null, "shaft_powder", "27,429")
				.put(HudValue.PERSONAL_BEST, null, "shaft_gems", "391.0 Fine")
				.put(HudValue.PERSONAL_BEST, null, "shaft_metal", "303.3 Enchanted Tungsten")
				.put(HudValue.PERSONAL_BEST, null, "shaft_coins", "+10.0M")
				.put(HudValue.PERSONAL_BEST, null, "session_coin_rate", "+33.4M")
				.put(HudValue.PERSONAL_BEST, null, "drystreak_jasp", "9 (longest 18)")
				.shaftType(ShaftNames.defaults(), "JADE", "1")
				.put(HudValue.SHAFT_TIME, 134_000L)
				.put(HudValue.SHAFT_CORPSES, HudData.paint('9', "2/2 L") + " " + HudData.paint('8', "0/2 U"))
				.cold(-12)
				.put(HudValue.SHAFT_CAMPFIRES, 1L)
				.shaft(EntryShaft.examples().getFirst(), ShaftNames.defaults())
				.meter(meter())
				.drops(Range.SESSION, session(1))
				.drops(Range.ALL_TIME, session(612.3 / 14.82))
				.drops(Range.SHAFT, drops(List.of(gem("Jasper", 45, 2.091), gem("Citrine", 6, 0.2), item("Suspicious Scrap", 1, 0.14)), List.of(),
						List.of(source("Mined gems", 2.091, gem("Jasper", 45, 2.091)), source("Corpse loot", 0.2, gem("Citrine", 6, 0.2)),
								source("Suspicious Scrap", 0.14, item("Suspicious Scrap", 1, 0.14)))))
				.consumables(Map.of(Consumable.PRISTINE_POTATO, 2_532_000L, Consumable.FILET_O_FORTUNE, 2_528_000L,
						Consumable.COLD_RESISTANCE, 1_814_000L, Consumable.FIESTA_FLASK, 712_000L))
				.deployable(new DeployableTimers.Shown(Deployables.defaults().byName("Will-o'-wisp"), 252_000L, true))
				.put(HudValue.FPS, 144L)
				.put(HudValue.PING, 42L)
				.put(HudValue.TPS, 19.9);
	}

	private static HudData coins(HudData example) {
		return example
				.put(HudValue.COINS, Range.SHAFT, 2_431_000.0)
				.put(HudValue.COINS, 14_820_000.0)
				.put(HudValue.COINS, Range.PER_HOUR, 46_800_000.0)
				.put(HudValue.COINS, Range.ALL_TIME, 612_300_000.0)
				.put(HudValue.COINS_WITH_METER, 52_300_000.0)
				.put(HudValue.COINS_PER_SHAFT, 2_470_000.0)
				.put(HudValue.COINS_PER_SHAFT, Range.ALL_TIME, 1_486_000.0)
				.put(HudValue.OUTSIDE_COINS, 4_210_000.0)
				.put(HudValue.OUTSIDE_COINS, Range.PER_HOUR, 13_300_000.0)
				.put(HudValue.OUTSIDE_COINS, Range.ALL_TIME, 96_400_000.0)
				.goal(goal());
	}

	private static HudData skills(HudData example) {
		SkillLevels.Level level = SkillLevels.of(622_721_426L);
		return example
				.put(HudValue.MINING_XP, Range.SESSION, 1_033_000L)
				.put(HudValue.MINING_XP, Range.PER_HOUR, XP_PER_HOUR)
				.put(HudValue.MINING_XP, Range.ALL_TIME, 1_404_000L)
				.put(HudValue.MINING_LEVEL, level)
				.put(HudValue.NEXT_LEVEL, HudData.nextLevelMillis(level, (double) XP_PER_HOUR))
				.put(HudValue.COLEWEIGHT, 2.4)
				.put(HudValue.COLEWEIGHT, Range.PER_HOUR, 6.6)
				.put(HudValue.COLEWEIGHT_TOTAL, 3_316.9)
				.put(HudValue.COLEWEIGHT_PLACE, 1_206L)
				.put(HudValue.COLEWEIGHT_NEXT, 0.7)
				.put(HudValue.COLEWEIGHT_TIME, 382_000L)
				.put(HudValue.COLEWEIGHT_GOAL, 267.3)
				.put(HudValue.COLEWEIGHT_GOAL_PLACE, 1_000L)
				.put(HudValue.COLEWEIGHT_GOAL_TIME, 145_800_000L);
	}

	private static MeterView meter() {
		Map<String, Double> xp = Map.of("Lapis", 500.0, "Umber", 2_500.0, "Tungsten", 2_500.0, "Vanguard", 25_000.0);
		List<Corpse> corpses = List.of(new Corpse("Lapis", false), new Corpse("Lapis", false), new Corpse("Umber", false));
		return MeterView.of(new RngMeter("Shattered Locket", 2_500_000, xp, 10, 1_282_450.0, true), null, null, corpses, 0);
	}

	private static Goal.Status goal() {
		return new Goal.Status(new Goal("divan_topaz", 0, 0, 0, false), 16_500_000.0, 9_200_000, 19_200_000.0);
	}

	private static DropList session(double times) {
		DropList one = drops(List.of(gem("Jasper", 202, 9.27), item("Glossy Gemstone", 2, 2.9), gem("Jade", 78, 2.3), item("Refined Mineral", 7, 0.7),
				item("Suspicious Scrap", 5, 0.7), gem("Amber", 19, 0.6), gem("Aquamarine", 15, 0.5), gem("Citrine", 15, 0.5), gem("Sapphire", 14, 0.5),
				gem("Peridot", 9, 0.3), item("Enchanted Umber", 6, 0.2), item("Enchanted Glacite", 35, 0.1)),
				List.of(spent("Tungsten Key", 1, -3.5), spent(Consumable.PRISTINE_POTATO.item(), 1, -0.25)),
				List.of(source("Mined gems", 9.27, gem("Jasper", 202, 9.27)),
						source(DropList.OUTSIDE, 4.21, gem("Jade", 75, 2.2), item("Glossy Gemstone", 1, 1.45), item("Refined Mineral", 6, 0.56)),
						source("Corpse loot", 3.0, gem("Aquamarine", 15, 0.5), gem("Citrine", 15, 0.5), item("Suspicious Scrap", 3, 0.42)),
						source("Glossy Gemstones", 1.45, item("Glossy Gemstone", 1, 1.45)), source("Other drops", 0.36),
						source("Suspicious Scrap", 0.28, item("Suspicious Scrap", 2, 0.28))));
		return times == 1 ? one : times(one, times);
	}

	private static DropList times(DropList list, double times) {
		return new DropList(times(list.items(), times), times(list.spent(), times), list.unpriced(), list.ironman(), list.noPrices(),
				list.sources().stream().map(s -> new DropList.Source(times(s.row(), times), times(s.items(), times))).toList(), times(list.notCounted(), times));
	}

	private static List<DropList.Row> times(List<DropList.Row> rows, double times) {
		return rows.stream().map(row -> times(row, times)).toList();
	}

	private static DropList.Row times(DropList.Row row, double times) {
		return new DropList.Row(row.kind(), row.name(), row.count() * times, row.coins() * times, row.color());
	}

	private static DropList.Row spent(String name, double count, double millions) {
		return new DropList.Row(DropList.Kind.SPENT, name, count, millions * 1e6, ItemNames.current().color(name));
	}

	private static DropList drops(List<DropList.Row> items, List<DropList.Row> spent, List<DropList.Source> sources) {
		return new DropList(items, spent, 0, false, false, sources);
	}

	private static DropList.Source source(String name, double millions, DropList.Row... items) {
		return new DropList.Source(new DropList.Row(DropList.Kind.SOURCE, name, 0, millions * 1e6, 'f'), List.of(items));
	}

	private static DropList.Row gem(String gem, double fine, double millions) {
		String name = GemYield.fineName(gem);
		return new DropList.Row(DropList.Kind.GEM, name, fine, millions * 1e6, ItemNames.current().color(name));
	}

	private static DropList.Row item(String name, double count, double millions) {
		return new DropList.Row(DropList.Kind.ITEM, name, count, millions * 1e6, ItemNames.current().color(name));
	}
}
