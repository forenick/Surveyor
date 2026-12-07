package dev.skysurveyor.deployable;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.deployable.DeployableAlert.Alert;
import dev.skysurveyor.deployable.DeployableAlert.Type;
import dev.skysurveyor.deployable.DeployableTimers.Shown;
import dev.skysurveyor.deployable.Deployables.Kind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeployableAlertTest {
	private static final Kind WISP = Deployables.defaults().byName("Will-o'-wisp");
	private static final Shown OUT = new Shown(WISP, 100_000, true);

	private final DeployableAlert alert = new DeployableAlert();

	// hits every 250 ms from..to, a tick after each
	private Alert mine(long from, long to, boolean inShaft, boolean on, Kind carried, Shown shown) {
		Alert first = null;
		for (long t = from; t <= to; t += 250) {
			alert.onHit(t);
			Alert a = alert.tick(t, inShaft, on, carried, shown, null);
			if (a != null && first == null) first = a;
		}
		return first;
	}

	@Test
	void ranOutWhileMining() {
		assertNull(mine(0, 10_000, true, true, WISP, OUT));
		Alert ran = alert.tick(10_100, true, true, WISP, null, WISP);
		assertEquals(new Alert(Type.RAN_OUT, "Will-o'-wisp"), ran);
		assertTrue(ran.sound());
		assertNull(mine(10_250, 30_000, true, true, WISP, null), "no none after a ran out");
	}

	@Test
	void ranOutIdleThenNoneOnceMiningAgain() {
		assertNull(mine(0, 1_000, true, true, WISP, OUT));
		assertNull(alert.tick(20_000, true, true, WISP, null, WISP), "not mining");
		assertNull(mine(30_000, 32_750, true, true, WISP, null), "under 3 s");
		Alert none = mine(33_000, 33_000, true, true, WISP, null);
		assertEquals(new Alert(Type.NONE, "Will-o'-wisp"), none);
		assertFalse(none.sound());
	}

	@Test
	void noneOncePerShaft() {
		assertEquals(Type.NONE, mine(0, 5_000, true, true, WISP, null).type());
		assertNull(mine(5_250, 60_000, true, true, WISP, null));
		alert.onWorldChange();
		assertNull(mine(70_000, 80_000, false, true, WISP, null), "tunnels");
		alert.onWorldChange();
		assertEquals(Type.NONE, mine(90_000, 95_000, true, true, WISP, null).type(), "next shaft");
	}

	@Test
	void switchOffOrNoneCarried() {
		assertNull(mine(0, 10_000, true, false, WISP, null));
		assertNull(alert.tick(10_100, true, false, WISP, null, WISP));
		alert.onWorldChange();
		assertNull(mine(0, 10_000, true, true, null, null));
		assertNull(alert.tick(10_100, true, true, null, null, WISP));
	}

	// 12-06 JASP_1: one hit 3.4 s in, next 14 s later
	@Test
	void oneHitIsntThreeSeconds() {
		alert.onHit(3_400);
		for (long t = 3_400; t <= 8_000; t += 50) assertNull(alert.tick(t, true, true, WISP, null, null));
	}

	@Test
	void placedInTimeNoTitle() {
		assertNull(mine(0, 2_500, true, true, WISP, null));
		assertNull(mine(2_750, 20_000, true, true, WISP, OUT));
	}

	@Test
	void texts() {
		assertEquals("§cWill-o'-wisp ran out", DeployableAlert.text(new Alert(Type.RAN_OUT, "Will-o'-wisp")).title());
		assertEquals(List.of(), DeployableAlert.text(new Alert(Type.RAN_OUT, "Will-o'-wisp")).lines());
		assertEquals("§cNo Glacite Lantern", DeployableAlert.text(new Alert(Type.NONE, "Glacite Lantern")).title());
	}
}
