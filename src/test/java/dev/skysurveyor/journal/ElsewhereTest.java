package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;
import dev.skysurveyor.detection.ShaftEvent.SacksChanged;
import dev.skysurveyor.detection.ShaftEvent.ZoneChanged;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElsewhereTest {
	private final List<MiningEntry> mined = new ArrayList<>();
	private String place = "Crystal Hollows";
	private long now;
	private final Elsewhere elsewhere = new Elsewhere(TextPatterns.defaults(), () -> place, () -> Journal.SESSION_GAP_MILLIS, mined::add,
			block -> false);

	@Test
	void aRunInOnePlaceIsOneSession() {
		elsewhere.onEvent(new ZoneChanged("Crystal Hollows", "Jungle"), 0);
		elsewhere.onBlockHit(1_000);
		sacks(20_000, 30, item("Rough Amethyst Gemstone", 400));
		elsewhere.onBlockHit(60_000);
		sacks(80_000, 30, item("Rough Amethyst Gemstone", 300));

		assertEquals(List.of(1_000L, 1_000L), mined.stream().map(MiningEntry::sessionId).toList());
		assertEquals(Map.of("Rough Amethyst Gemstone", 400L), mined.getFirst().items());
		assertEquals("Crystal Hollows", mined.getFirst().area());
		assertEquals("Jungle", mined.getFirst().zone());
	}

	@Test
	void anotherPlaceStartsANewSession() {
		elsewhere.onBlockHit(1_000);
		sacks(20_000, 30, item("Hard Stone", 400));
		elsewhere.onWorldChange(30_000);
		place = "Deep Caverns";
		elsewhere.onBlockHit(40_000);
		sacks(60_000, 30, item("Redstone Dust", 900));

		assertEquals(List.of(1_000L, 40_000L), mined.stream().map(MiningEntry::sessionId).toList());
	}

	@Test
	void theSessionGapStartsANewSession() {
		elsewhere.onBlockHit(1_000);
		sacks(20_000, 30, item("Hard Stone", 400));
		long later = 20_000 + Journal.SESSION_GAP_MILLIS + 1;
		elsewhere.onBlockHit(later);
		sacks(later + 10_000, 8, item("Hard Stone", 100));

		assertEquals(List.of(1_000L, later), mined.stream().map(MiningEntry::sessionId).toList());
	}

	@Test
	void anEndedSessionKeepsWhatItStillHadComing() {
		elsewhere.onBlockHit(1_000);
		elsewhere.end(5_000);
		elsewhere.onBlockHit(6_000);
		sacks(20_000, 30, item("Hard Stone", 400));
		elsewhere.onBlockHit(40_000);
		sacks(50_000, 20, item("Hard Stone", 100));

		assertEquals(List.of(1_000L, 6_000L), mined.stream().map(MiningEntry::sessionId).toList());
	}

	@Test
	void anAbilityAloneStartsASession() {
		elsewhere.onEvent(new PickaxeAbility("Pickobulus"), 1_000);
		sacks(4_000, 5, item("Hard Stone", 700));

		assertEquals(List.of(1_000L), mined.stream().map(MiningEntry::sessionId).toList());
	}

	@Test
	void whatTheCompactorOwesStaysInItsPlace() {
		place = "Golemforge";
		elsewhere.onBlockHit(1_000);
		elsewhere.onEvent(new SacksChanged(30, List.of(item("Iron Ingot", 10), item("Enchanted Iron Ingot", 1)), List.of(item("Iron Ingot", 160)), 0, 0),
				20_000);
		elsewhere.onWorldChange(30_000);
		place = "Deep Caverns";
		elsewhere.onBlockHit(40_000);
		sacks(60_000, 30, item("Iron Ingot", 100));

		assertEquals(Map.of("Iron Ingot", 100L), mined.getLast().items());
	}

	@Test
	void anAbilityInANewPlaceIsSavedThere() {
		elsewhere.onEvent(new ZoneChanged("Crystal Hollows", "Jungle"), 0);
		elsewhere.onBlockHit(1_000);
		elsewhere.onWorldChange(5_000);
		place = "Deep Caverns";
		elsewhere.onEvent(new ZoneChanged("Deep Caverns", "Lapis Quarry"), 6_000);
		elsewhere.onEvent(new PickaxeAbility("Pickobulus"), 7_000);
		sacks(10_000, 5, item("Lapis Lazuli", 700));

		assertEquals("Deep Caverns", mined.getLast().area());
		assertEquals(7_000, mined.getLast().sessionId());
	}

	@Test
	void nothingCountsOffTheseIslands() {
		place = null;
		elsewhere.onBlockHit(1_000);
		sacks(20_000, 30, item("Mithril", 400));
		place = "Crystal Hollows";
		sacks(40_000, 30, item("Mithril", 400));

		assertTrue(mined.isEmpty());
	}

	@Test
	void aShaftsCompactionShortfallStaysOnItsIsland() {
		place = null;
		ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), event -> elsewhere.onEvent(event, now));
		now = 5_000;
		tracker.onWorldChange(now);
		tracker.onScoreboard(now, List.of("§8§711/15/26 §8m10§8§u§8§88A TUNG_1", "§b §7 §bGlacite M§b§p§b§bineshafts"));
		now = 30_000;
		tracker.onChat(now, "§6[Sacks] §a+21§e items§e, §c-160§e items§e.§8 (Last 18s.)", List.of(
				"§aAdded items:\n§a  +1 §eEnchanted Glacite§8 (Enchanted Mining Sack)§a\n§a  +20 §eGlacite§8 (Mining Sack)§a"
						+ "\n\n§8This message can be disabled in the settings.",
				"§cRemoved items:\n§c  -160 §eGlacite§8 (Mining Sack)§c\n\n§8This message can be disabled in the settings."));
		now = 40_000;
		tracker.onWorldChange(now);
		elsewhere.onWorldChange(now);
		place = "Crystal Hollows";
		elsewhere.onBlockHit(50_000);
		sacks(60_000, 30, item("Glacite", 200));

		assertEquals(Map.of("Glacite", 200L), mined.getLast().items());
	}

	private void sacks(long at, int window, ItemCount... added) {
		elsewhere.onEvent(new SacksChanged(window, List.of(added), List.of(), 0, 0), at);
	}

	private static ItemCount item(String name, long count) {
		return new ItemCount(name, count);
	}
}
