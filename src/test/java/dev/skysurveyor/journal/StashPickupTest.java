package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// pickup line from rec 11-21 20:02 at 14:02, counts made up
// discord report 12-04: 1.7M peridot from the stash counted as aqua crystal shaft drops
class StashPickupTest {
	private static final TextPatterns PATTERNS = TextPatterns.defaults();

	private final List<Shaft> left = new ArrayList<>();
	private final ShaftTracker tracker = new ShaftTracker(PATTERNS, event -> {
		if (event instanceof ShaftLeft l) left.add(l.shaft());
	});

	private JournalEntry entry() {
		return JournalEntry.of(left.getFirst(), 0, null, PATTERNS);
	}

	private void enter(String id) {
		tracker.onWorldChange(0);
		tracker.onScoreboard(1_000, List.of("§e§lSKYBLOCK", "§711/17/26 §8m19AB " + id));
	}

	private void pickup(long now, long count) {
		tracker.onChat(now, "§eYou picked up §a" + String.format("%,d", count) + " §eitems from your material stash!", List.of());
	}

	private void sacks(long now, int window, String... lines) {
		tracker.onChat(now, "§6[Sacks] §a+1§e items§e.§8 (Last " + window + "s.)", List.of("§aAdded items:\n" + String.join("\n", lines)));
	}

	private void sacksWithRemoved(long now, int window, String added, String removed) {
		tracker.onChat(now, "§6[Sacks] §a+1§e items§e, §c-1§e items§e.§8 (Last " + window + "s.)",
				List.of("§aAdded items:\n" + added, "§cRemoved items:\n" + removed.replace("§a  +", "§c  -")));
	}

	private static String line(long count, String item) {
		return "§a  +" + String.format("%,d", count) + " §e " + item + "§8 (Gemstones Sack)§a";
	}

	@Test
	void pickupInAShaftIsntADrop() {
		enter("AQUA_C");
		pickup(20_000, 1_000);
		sacks(40_000, 30, line(1_000, "Fine Peridot Gemstone"));
		tracker.onWorldChange(70_000);
		assertEquals(Map.of(), entry().otherDrops());
		assertNull(entry().gems());
	}

	// new items first, the mined ones were in earlier msgs
	@Test
	void minedItemsInTheSameMsgStay() {
		enter("JADE_1");
		sacks(10_000, 8, line(3_000, "Rough Jade Gemstone"), line(5, "Glacite Jewel"));
		pickup(20_000, 1_200);
		sacks(40_000, 30, line(4_000, "Rough Jade Gemstone"), line(1_000, "Fine Peridot Gemstone"), line(200, "Flawed Peridot Gemstone"),
				line(3, "Glacite Jewel"));
		tracker.onWorldChange(70_000);
		JournalEntry entry = entry();
		assertEquals(Map.of("Glacite Jewel", 8L), entry.otherDrops());
		assertEquals(7_000 / 6_400.0, entry.gems().reportedFine(), 1e-9);
	}

	// sacks full: stash went to the inventory, next msg is all mined (rec 11-21)
	@Test
	void pickupBeforeTheWindowTakesNothing() {
		enter("JADE_1");
		pickup(5_000, 393);
		sacks(50_000, 30, line(500, "Fine Peridot Gemstone"));
		sacks(80_000, 30, line(600, "Fine Peridot Gemstone"));
		tracker.onWorldChange(90_000);
		assertEquals(Map.of("Fine Peridot Gemstone", 1_100L), entry().otherDrops());
	}

	@Test
	void onlyTheNextMsg() {
		enter("JADE_1");
		pickup(20_000, 1_000);
		sacks(40_000, 30, line(400, "Fine Peridot Gemstone"));
		sacks(70_000, 30, line(500, "Fine Peridot Gemstone"));
		tracker.onWorldChange(90_000);
		assertEquals(Map.of("Fine Peridot Gemstone", 500L), entry().otherDrops(), "rest went to the inventory");
	}

	// first msg: nothing seen yet, own gem goes last
	@Test
	void firstMsgInAShaft() {
		enter("JADE_1");
		pickup(20_000, 1_000);
		sacks(40_000, 30, line(4_000, "Rough Jade Gemstone"), line(1_000, "Fine Peridot Gemstone"));
		tracker.onWorldChange(70_000);
		assertEquals(Map.of(), entry().otherDrops());
		assertEquals(4_000 / 6_400.0, entry().gems().reportedFine(), 1e-9);
	}

	// sacks had room for 200, the rest went to the inventory
	@Test
	void partialPickupLeavesSeenItems() {
		enter("JADE_1");
		sacks(10_000, 8, line(3_000, "Rough Jade Gemstone"));
		pickup(20_000, 1_000);
		sacks(40_000, 30, line(200, "Fine Peridot Gemstone"), line(5_000, "Rough Jade Gemstone"));
		tracker.onWorldChange(70_000);
		assertEquals(Map.of(), entry().otherDrops());
		assertEquals(8_000 / 6_400.0, entry().gems().reportedFine(), 1e-9);
	}

	// 6,400 flawed compacted into 80 fine, only the fine comes off
	@Test
	void compactedPickup() {
		enter("JADE_1");
		sacks(10_000, 8, line(3_000, "Rough Jade Gemstone"));
		pickup(20_000, 6_400);
		sacksWithRemoved(40_000, 30, line(6_400, "Flawed Jade Gemstone") + "\n" + line(80, "Fine Jade Gemstone") + "\n"
				+ line(4_000, "Rough Jade Gemstone"), line(6_400, "Flawed Jade Gemstone"));
		tracker.onWorldChange(70_000);
		assertEquals(7_000 / 6_400.0, entry().gems().reportedFine(), 1e-9);
	}

	// msg came right before the chat line, already counted, next msg stays
	@Test
	void msgBeforeTheChatLine() {
		enter("JADE_1");
		sacks(10_000, 8, line(3_000, "Rough Jade Gemstone"));
		sacks(40_000, 30, line(1_000, "Fine Peridot Gemstone"), line(4_000, "Rough Jade Gemstone"));
		pickup(40_050, 1_000);
		sacks(70_000, 30, line(300, "Flawed Peridot Gemstone"), line(4_000, "Rough Jade Gemstone"));
		tracker.onWorldChange(80_000);
		assertEquals(Map.of("Fine Peridot Gemstone", 1_000L, "Flawed Peridot Gemstone", 300L), entry().otherDrops());
	}

	// picked up in the tunnels, msg came in the shaft
	@Test
	void pickupBeforeEntering() {
		tracker.onWorldChange(0);
		pickup(5_000, 1_000);
		tracker.onWorldChange(10_000);
		tracker.onScoreboard(11_000, List.of("§e§lSKYBLOCK", "§711/17/26 §8m19AB AQUA_C"));
		sacks(30_000, 30, line(1_000, "Fine Peridot Gemstone"));
		tracker.onWorldChange(70_000);
		assertEquals(Map.of(), entry().otherDrops());
	}
}
