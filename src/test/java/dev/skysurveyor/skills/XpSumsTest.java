package dev.skysurveyor.skills;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class XpSumsTest {
	@Test
	void since() {
		XpSums sums = new XpSums();
		sums.add(List.of(new XpGain(100, 1, 0, 5), new XpGain(200, 1, 0, 7)));
		assertEquals(7, sums.since(200));
		sums.add(List.of(new XpGain(300, 2, 0, 11), new XpGain(50, 1, 0, 90)));
		assertEquals(18, sums.since(200), "lines that come in later, in any order");
		assertEquals(23, sums.since(100));
		assertEquals(0, sums.since(301));
		assertEquals(113, sums.allTime());
	}
}
