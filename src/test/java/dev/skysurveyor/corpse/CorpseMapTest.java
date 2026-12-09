package dev.skysurveyor.corpse;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.CorpseSpots;
import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorpseMapTest {
	// jasper 1 spots from corpse_spots.txt, 1st two
	private static final List<Spot> FIXED = CorpseSpots.defaults().get("JASP_1");
	private static final Spot A = FIXED.get(0);
	private static final Spot B = FIXED.get(1);
	// tab list format from EntryTitleTest
	private static final List<String> TWO = List.of("§b§lFrozen Corpses:", "§r §9Lapis§f: §c§lNOT LOOTED", "§r §7Tungsten§f: §c§lNOT LOOTED", "");
	private static final List<String> THREE = List.of("§b§lFrozen Corpses:", "§r §9Lapis§f: §c§lNOT LOOTED", "§r §7Tungsten§f: §c§lNOT LOOTED",
			"§r §6Umber§f: §c§lNOT LOOTED", "");
	private static final List<String> DONE = List.of("§b§lFrozen Corpses:", "§r §9Lapis§f: §a§lLOOTED", "§r §7Tungsten§f: §a§lLOOTED", "");
	private static final int LAPIS_DYE = 0x123456;

	private final ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), event -> {
	});
	private final CorpseMap map = new CorpseMap();

	private Shaft enter(String code) {
		tracker.onWorldChange(0);
		tracker.onScoreboard(0, List.of("§711/21/26 §8m113BD " + code));
		return tracker.current();
	}

	@Test
	void standsColourTheirSpotTheRestWaits() {
		Shaft shaft = enter("JASP_1");
		tracker.onTabList(0, THREE);
		map.onStand(shaft, 1, CorpseType.LAPIS, LAPIS_DYE, A.x() + 0.3, A.y(), A.z());
		List<CorpseMap.Box> boxes = map.boxes(shaft, FIXED);
		assertEquals(FIXED.size(), boxes.size());
		assertEquals(new CorpseMap.Box(new Spot(A.x() + 0.3, A.y(), A.z()), CorpseType.LAPIS, LAPIS_DYE), boxes.getFirst());
		assertEquals(new CorpseMap.Box(B, null, -1), boxes.get(1));
		assertEquals("Lapis 3m", CorpseMap.label(boxes.getFirst(), 3.2));
		assertEquals("Corpse 3m", CorpseMap.label(boxes.get(1), 3.2));
	}

	@Test
	void everyCorpseSeenHidesEmptySpots() {
		Shaft shaft = enter("JASP_1");
		tracker.onTabList(0, TWO);
		map.onStand(shaft, 1, CorpseType.LAPIS, -1, A.x(), A.y(), A.z());
		assertEquals(FIXED.size(), map.boxes(shaft, FIXED).size(), "1 of 2 seen");
		// not on a known spot, still drawn. no dye = type colour
		map.onStand(shaft, 2, CorpseType.TUNGSTEN, -1, 0, 0, 0);
		List<CorpseMap.Box> boxes = map.boxes(shaft, FIXED);
		assertEquals(2, boxes.size());
		assertEquals(CorpseType.LAPIS.argb() & 0xFFFFFF, boxes.getFirst().rgb());
		assertEquals(new Spot(0, 0, 0), boxes.get(1).at());
	}

	@Test
	void lootHidesTheNearestOfItsType() {
		Shaft shaft = enter("JASP_1");
		tracker.onTabList(0, TWO);
		map.onStand(shaft, 1, CorpseType.LAPIS, -1, A.x(), A.y(), A.z());
		map.onStand(shaft, 2, CorpseType.TUNGSTEN, -1, B.x(), B.y(), B.z());
		// tungsten msg next to the lapis: nothing
		map.onLoot(shaft, "Tungsten", A.x() + 2, A.y(), A.z());
		assertEquals(2, map.boxes(shaft, FIXED).size());
		map.onLoot(shaft, "Lapis", A.x() + 2, A.y(), A.z());
		List<CorpseMap.Box> boxes = map.boxes(shaft, FIXED);
		assertEquals(1, boxes.size());
		assertEquals(CorpseType.TUNGSTEN, boxes.getFirst().type());
		tracker.onTabList(1, DONE);
		assertTrue(map.boxes(shaft, FIXED).isEmpty(), "tab list says all looted");
	}

	@Test
	void lootWithoutAStandHidesTheSpot() {
		Shaft shaft = enter("JASP_1");
		map.boxes(shaft, FIXED);
		map.onLoot(shaft, "Umber", B.x() + 1, B.y(), B.z());
		List<CorpseMap.Box> boxes = map.boxes(shaft, FIXED);
		assertEquals(FIXED.size() - 1, boxes.size());
		assertTrue(boxes.stream().noneMatch(box -> box.at().equals(B)));
	}

	@Test
	void newShaftStartsOver() {
		Shaft first = enter("JASP_1");
		map.onStand(first, 1, CorpseType.LAPIS, -1, A.x(), A.y(), A.z());
		Shaft second = enter("JASP_1");
		assertTrue(map.boxes(second, FIXED).stream().allMatch(box -> box.type() == null));
		assertTrue(map.boxes(null, FIXED).isEmpty());
	}

	@Test
	void helmetIdsFromTheLogs() {
		assertEquals(CorpseType.UMBER, CorpseType.ofHelmet("ARMOR_OF_YOG_HELMET"));
		assertEquals(CorpseType.TUNGSTEN, CorpseType.ofHelmet("MINERAL_HELMET"));
		assertEquals(null, CorpseType.ofHelmet("UMBER_HELMET"));
		assertEquals(null, CorpseType.ofHelmet(null));
	}

	@Test
	void distanceToTheBox() {
		Spot spot = new Spot(10.5, 4, 10.5);
		assertEquals(0, CorpseMap.distance(spot, 10.8, 4.5, 10.2));
		assertEquals(2, CorpseMap.distance(spot, 13, 4, 10.5), 1e-9);
		assertEquals(3, CorpseMap.distance(spot, 10.5, 1, 10.5), 1e-9);
	}
}
