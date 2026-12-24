package dev.skysurveyor.screen;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.mining.MiningStats;

import static dev.skysurveyor.journal.EntryBuilder.entry;
import static dev.skysurveyor.mining.MiningStatsBuilder.stats;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ShaftCellsTest {
	@Test
	void addedCells() {
		JournalEntry full = entry().shaftId("JADE_1").exit("DEATH").mayhemBuffs(List.of("Pickaxe Ability cooldown")).coldAtExit(100)
				.pristineProcs(1234).scrapFound(2)
				.mining(stats().millis(650_000).setup(0).blocks(1000).spread(0).block("lime_stained_glass").ticks(13.0).noBoost().blockTicks(13.0)
						.boostBlocks(250).build()).build();
		assertEquals(List.of("§bFroze", "§eCooldown", "§b100", "§d1,234", "§f2", "§f1,000", "§f25%"),
				List.of(JournalText.exit(full), ShaftCells.mayhem(full), JournalText.cold(full), ShaftCells.pristine(full),
						ShaftCells.scrap(full), ShaftCells.blocks(full), ShaftCells.boost(full)));
		JournalEntry bare = entry().shaftId("JADE_1").exit("BYE").mayhemBuffs(List.of()).build();
		assertEquals(List.of("§7Left", "§8-", "§8-", "§8-", "§8-", "§8-", "§8-"),
				List.of(JournalText.exit(bare), ShaftCells.mayhem(bare), JournalText.cold(bare), ShaftCells.pristine(bare),
						ShaftCells.scrap(bare), ShaftCells.blocks(bare), ShaftCells.boost(bare)));
		assertEquals("§eSome new buff", ShaftCells.mayhem(entry().mayhemBuffs(List.of("Some new buff")).build()));
		assertEquals("§7Warped", JournalText.exit(entry().exit("WARP").build()));
		assertEquals("§8?", JournalText.exit(entry().exit("LATER_REASON").build()));
	}

	@Test
	void addedColumnsSortNoneLast() {
		List<JournalEntry> shafts = List.of(entry().exit("BYE").pristineProcs(5).build(), entry().exit("DEATH").pristineProcs(0).build(),
				entry().exit("BYE").pristineProcs(9).build());
		List<Double> coins = Arrays.asList(1.0, 1.0, 1.0);
		assertArrayEquals(new int[] {2, 0, 1}, ShaftCells.shaftOrder(shafts, coins, "pristine", false, 1));
		assertArrayEquals(new int[] {0, 2, 1}, ShaftCells.shaftOrder(shafts, coins, "pristine", true, 1));
		assertArrayEquals(new int[] {1, 0, 2}, ShaftCells.shaftOrder(shafts, coins, "exit", false, 1));
	}

	private static final List<JournalEntry> SHAFTS = List.of(
			entry().shaftId("TOPAZ_1").searchMillis(30_000L).build(), entry().shaftId("AMBER_1").build(),
			entry().shaftId("JADE_1").searchMillis(10_000L).build(), entry().shaftId("AMBER_2").searchMillis(30_000L).build());
	private static final List<Double> COINS = Arrays.asList(5.0, null, 9.0, 5.0);

	private static int[] order(String key, boolean flipped) {
		return ShaftCells.shaftOrder(SHAFTS, COINS, key, flipped, 1);
	}

	@Test
	void noSortIsPlayedOrder() {
		assertArrayEquals(new int[] {0, 1, 2, 3}, order(null, false));
	}

	@Test
	void spawnFastestFirstThenFlipped() {
		assertArrayEquals(new int[] {2, 0, 3, 1}, order("spawn", false));
		assertArrayEquals(new int[] {0, 3, 2, 1}, order("spawn", true));
	}

	@Test
	void shaftByShownName() {
		List<JournalEntry> shafts = List.of(entry().shaftId("JASP_C").build(), entry().shaftId("FAIR_1").build(), entry().shaftId(null).build(),
				entry().shaftId("JADE_1").build(), entry().shaftId("JASP_1").build());
		List<Double> coins = Arrays.asList(null, null, null, null, null);
		assertArrayEquals(new int[] {3, 4, 0, 1, 2}, ShaftCells.shaftOrder(shafts, coins, "shaft", false, 1));
		assertArrayEquals(new int[] {1, 0, 4, 3, 2}, ShaftCells.shaftOrder(shafts, coins, "shaft", true, 1));
	}

	@Test
	void coinsBiggestFirst() {
		assertArrayEquals(new int[] {2, 0, 3, 1}, order("coins", false));
		assertArrayEquals(new int[] {0, 3, 2, 1}, order("coins", true));
	}

	private static MiningStats mined(int blocks, long millis) {
		return stats().millis(millis).setup(0).blocks(blocks).spread(0).ticks(13.0).noBoost().blockTicks(null).build();
	}

	private static final List<JournalEntry> MINED = List.of(
			entry().shaftId("JASP_1").mining(mined(1000, 1_300_000)).build(), entry().shaftId("TOPA_1").build(),
			entry().shaftId("JASP_C").mining(mined(1000, 650_000)).build(), entry().shaftId("RUBY_1").mining(mined(99, 60_000)).build());

	@Test
	void efficiencyCells() {
		assertEquals(List.of("§f50%", "§8-", "§f100%", "§8-"), MINED.stream().map(JournalText::efficiency).toList());
	}

	@Test
	void efficiencyBestFirstNoneLast() {
		List<Double> coins = Arrays.asList(1.0, 1.0, 1.0, 1.0);
		assertArrayEquals(new int[] {2, 0, 1, 3}, ShaftCells.shaftOrder(MINED, coins, "eff", false, 1));
		assertArrayEquals(new int[] {0, 2, 1, 3}, ShaftCells.shaftOrder(MINED, coins, "eff", true, 1));
	}

	@Test
	void shaftNamesAToZ() {
		assertArrayEquals(new int[] {1, 3, 2, 0}, order("shaft", false));
	}

	@Test
	void campfiresPlacedOrUsed() {
		assertEquals(0, JournalStats.campfireCount(entry().build()));
		assertEquals(2, JournalStats.campfireCount(entry().campfiresAt(List.of(1L, 2L)).campfireColds(List.of(-50)).build()));
		assertEquals(3, JournalStats.campfireCount(entry().campfiresAt(List.of(1L)).campfireColds(Arrays.asList(-50, null, -70)).build()));
	}
}
