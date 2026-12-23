package dev.skysurveyor.screen;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerTest {
	@Test
	void stripSaysTheSameWithoutOwnWords() {
		Answer answer = new Answer("§fLast session", "§7Nov 21, 21:14", "§6+52.6M", "§a51.3M coins / h", "§71h 08m");
		assertEquals("§a51.3M coins / h", answer.stripLine());
		assertEquals("§7Last session, Nov 21, 21:14", answer.stripUnder());
		assertEquals("§7Ruby", new Answer("§fRuby", "", "", "", "").stripUnder());
	}

	@Test
	void stripCanHaveItsOwnWords() {
		Answer answer = new Answer("§fRuby", "", "§a+3M", "Mine it", "").strip("short", "under");
		assertEquals("short", answer.stripLine());
		assertEquals("under", answer.stripUnder());
		assertEquals("Mine it", answer.line());
		assertTrue(answer.better(true).strip("a", "b").better());
	}

	@Test
	void shiftKeepsTheRest() {
		Answer answer = new Answer("§fAll-time", "§729 sessions", "§651.9M / h", "§f+569.8M coins", "").tips(List.of("big"), List.of("line")).shift(List.of("more"));
		assertEquals(List.of("more"), answer.lineShift());
		assertEquals(List.of("line"), answer.lineTip());
		assertEquals(List.of("more"), answer.strip("a", "b").better(true).lineShift());
	}
}
