package dev.skysurveyor.mining;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TabListParser.Pity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PityStallTest {
	private static void mine(PityStall stall, int blocks, String block) {
		for (int i = 0; i < blocks; i++) stall.onBreak(block);
	}

	@Test
	void stuckPityAlertsOnce() {
		PityStall stall = new PityStall();
		stall.onPity(0, new Pity(1_097, 2_000));
		mine(stall, 29, "green_stained_glass");
		assertFalse(stall.alert(20_000));
		stall.onBreak("green_stained_glass_pane");
		assertTrue(stall.alert(20_000));
		mine(stall, 40, "packed_ice");
		assertFalse(stall.alert(60_000));
	}

	@Test
	void risingPityNeverAlerts() {
		PityStall stall = new PityStall();
		for (int i = 0; i < 20; i++) {
			stall.onPity(i * 5_000L, new Pity(100 + i * 70, 2_000));
			mine(stall, 8, "black_stained_glass");
			assertFalse(stall.alert(i * 5_000L + 4_999));
		}
	}

	@Test
	void needsTimeToo() {
		PityStall stall = new PityStall();
		stall.onPity(0, new Pity(500, 2_000));
		mine(stall, 40, "lime_stained_glass");
		assertFalse(stall.alert(14_000));
		assertTrue(stall.alert(15_000));
	}

	@Test
	void hardStoneDoesntCount() {
		PityStall stall = new PityStall();
		stall.onPity(0, new Pity(500, 2_000));
		mine(stall, 100, "stone");
		mine(stall, 100, "cobblestone");
		assertFalse(stall.alert(120_000));
	}

	@Test
	void skippedPortalAndMaxAreFine() {
		PityStall stall = new PityStall();
		stall.onPity(0, new Pity(1_900, 2_000));
		stall.onPortal(1_000);
		stall.onPity(2_000, new Pity(0, 2_000));
		mine(stall, 60, "green_stained_glass");
		assertFalse(stall.alert(40_000));
		mine(stall, 168, "green_stained_glass");
		assertFalse(stall.alert(120_000), "at 0 for two minutes after a skipped portal");
		stall.onPity(124_000, new Pity(7, 2_000));
		mine(stall, 30, "green_stained_glass");
		assertTrue(stall.alert(140_000), "went up again and then got stuck");

		PityStall full = new PityStall();
		full.onPity(0, new Pity(2_000, 2_000));
		mine(full, 60, "green_stained_glass");
		assertFalse(full.alert(60_000));
	}

	@Test
	void lateTabListAfterAPortalIsNoRise() {
		PityStall stall = new PityStall();
		stall.onPity(0, new Pity(1_900, 2_000));
		stall.onPortal(1_000);
		stall.onPity(1_500, new Pity(1_907, 2_000));
		stall.onPity(3_000, new Pity(0, 2_000));
		mine(stall, 60, "green_stained_glass");
		assertFalse(stall.alert(70_000));
	}

	@Test
	void newLobbyAfterAPortalAlertsAgain() {
		PityStall stall = new PityStall();
		stall.onPortal(1_000);
		stall.onWorldChange();
		stall.onPity(20_000, new Pity(0, 2_000));
		mine(stall, 30, "green_stained_glass");
		assertTrue(stall.alert(40_000));
	}

	@Test
	void noWidgetOrNewLobbyStartsOver() {
		PityStall stall = new PityStall();
		mine(stall, 60, "green_stained_glass");
		assertFalse(stall.alert(60_000));
		stall.onPity(60_000, new Pity(800, 2_000));
		mine(stall, 29, "green_stained_glass");
		stall.onWorldChange();
		stall.onPity(80_000, new Pity(800, 2_000));
		mine(stall, 29, "green_stained_glass");
		assertFalse(stall.alert(100_000));
	}
}
