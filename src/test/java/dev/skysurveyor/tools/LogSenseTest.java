package dev.skysurveyor.tools;

import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class LogSenseTest {
	private static final long HOUR = 3_600_000;

	@Test
	void coinsThatAddUp() {
		assertEquals(List.of(), LogSense.coins(60e6, 60e6, 60e6, HOUR));
		assertEquals(List.of(), LogSense.coins(60e6, 30.1e6, 60e6, 2 * HOUR), "rounding");
		assertEquals(List.of(), LogSense.coins(60e6, null, 60e6, 60_000), "too short for a rate");
		assertEquals(List.of(), LogSense.coins(null, null, null, HOUR), "no prices");
	}

	@Test
	void coinsPerHourOfAnotherTotal() {
		assertEquals(1, LogSense.coins(60e6, 80e6, 60e6, HOUR).size());
		assertEquals(1, LogSense.coins(60e6, null, 60e6, HOUR).size());
	}

	@Test
	void partsOfAnotherTotal() {
		assertEquals(1, LogSense.coins(60e6, 60e6, 50e6, HOUR).size());
	}

	@Test
	void onlyEfficiencyClearlyOverAHundred() {
		assertNull(LogSense.efficiency("JASP_1", null));
		assertNull(LogSense.efficiency("JASP_1", 1.02));
		assertEquals("JASP_1 has 113% efficiency", LogSense.efficiency("JASP_1", 1.13));
	}

	@Test
	void onlyLeapsThatHadToBeExact() {
		assertNotNull(LogSense.leap(landing(25.45, false, true), "Leaping Sword"));
		assertNull(LogSense.leap(landing(25.45, false, true), "Heroic Aspect of the Void"), "teleported");
		assertNull(LogSense.leap(landing(0.68, false, true), null));
		assertNull(LogSense.leap(landing(25.45, true, true), null), "a key moves the player away from the ring");
		assertNull(LogSense.leap(landing(25.45, false, false), null));
	}

	@Test
	void sameTextWithOtherNumbers() {
		assertEquals(LogPage.shape("You sold 1,204 Jade for 3.5 coins!"), LogPage.shape("You sold 7 Jade for 12 coins!"));
	}

	private static JsonObject landing(double off, boolean keys, boolean steady) {
		return JsonParser.parseString("{\"t\":1,\"type\":\"leap_landing\",\"ring_off\":" + off + ",\"keys\":" + keys + ",\"steady\":" + steady + "}")
				.getAsJsonObject();
	}
}
