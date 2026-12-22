package dev.skysurveyor.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PingTimerTest {
	@Test
	void pingFromBlockAcks() {
		PingTimer ping = new PingTimer();
		assertNull(ping.ping(0), "no mining yet");
		ping.onSent(1, 1_000);
		ping.onSent(2, 1_010);
		ping.onSent(3, 1_020);
		ping.onAck(3, 1_100);
		assertEquals(80L, ping.ping(1_100), "only the acked sequence is timed, 1 + 2 waited longer");
		ping.onAck(2, 1_200);
		assertEquals(80L, ping.ping(1_200), "old ack ignored");
		for (int i = 4; i < 4 + PingTimer.SAMPLES; i++) {
			ping.onSent(i, i * 1_000L);
			ping.onAck(i, i * 1_000L + (i == 5 ? 900 : 50));
		}
		assertEquals(50L, ping.ping(20_000), "median, one slow ack doesnt move it");
		long last = (3 + PingTimer.SAMPLES) * 1_000L + 50;
		assertNull(ping.ping(last + PingTimer.STALE_MILLIS + 1), "stopped mining a while ago");
		ping.onSent(100, 200_000);
		ping.reset();
		ping.onAck(100, 200_050);
		assertNull(ping.ping(200_050), "server switch drops whats in flight");
		ping.onSent(1, 300_000);
		ping.onAck(1, 300_030);
		assertEquals(30L, ping.ping(300_030), "old samples dropped after a long break");
	}
}
