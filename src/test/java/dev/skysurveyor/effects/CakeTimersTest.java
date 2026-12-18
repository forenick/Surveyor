package dev.skysurveyor.effects;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CakeTimersTest {
	private static final long HOUR = 3_600_000L;
	private final CakeTimers cakes = new CakeTimers(TextPatterns.defaults());

	private static List<String> tab(String cakeLine) {
		return List.of("§r               §3§lInfo", "§a§lActive Effects: §f(38)", "§r §dCookie Buff§f: 4d", "§r §eCentury Cakes§f: " + cakeLine,
				"§r §cGod Potion§f: 19h");
	}

	@Test
	void eatingStartsFortyEightHours() {
		cakes.onChat(1000, "§d§lYum! §eYou gain §6+5☘ Mining Fortune §efor §a48 §ehours!");
		cakes.onChat(1000, "Yum! You gain +5 Mining Fortune for 48 hours!");
		cakes.onChat(2000, "Yum! You gain +1 Sea Creature Chance for 48 hours!");
		assertEquals(Set.of(CakeTimers.MINING_FORTUNE), cakes.running(1000 + 48 * HOUR - 1));
		assertEquals(Set.of(), cakes.running(1000 + 48 * HOUR));
	}

	@Test
	void refreshingStartsAgain() {
		cakes.onChat(0, "Yum! You gain +1 Cold Resistance for 48 hours!");
		cakes.onChat(10 * HOUR, "Big Yum! You refresh +1 Cold Resistance for 48 hours!");
		assertEquals(Set.of(CakeTimers.COLD_RESISTANCE), cakes.running(50 * HOUR));
	}

	@Test
	void inactiveTabClearsThem() {
		cakes.onChat(0, "Yum! You gain +5 Mining Fortune for 48 hours!");
		cakes.onTab(HOUR, tab("INACTIVE"));
		assertEquals(Set.of(), cakes.running(HOUR));
	}

	@Test
	void allCakesOnTheTabFillsUnknownOnes() {
		cakes.onChat(0, "Yum! You gain +5 Mining Fortune for 48 hours!");
		cakes.onTab(HOUR, tab("20h (20/20)"));
		assertEquals(Map.of(CakeTimers.MINING_FORTUNE, 48 * HOUR, CakeTimers.COLD_RESISTANCE, 21 * HOUR), cakes.saved());
		CakeTimers other = new CakeTimers(TextPatterns.defaults());
		other.onTab(0, tab("47h (18/20)"));
		assertEquals(Set.of(), other.running(0));
	}

	@Test
	void restoreKeepsOnlyRunning() {
		cakes.restore(Map.of(CakeTimers.MINING_FORTUNE, 5 * HOUR, CakeTimers.COLD_RESISTANCE, HOUR, "cake_other", 9 * HOUR), 2 * HOUR);
		assertEquals(Set.of(CakeTimers.MINING_FORTUNE), cakes.running(2 * HOUR));
	}
}
