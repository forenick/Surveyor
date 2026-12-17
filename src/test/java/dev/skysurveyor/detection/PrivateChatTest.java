package dev.skysurveyor.detection;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// lobby + friend lines from recs, names swapped. party + co-op unconfirmed
class PrivateChatTest {
	private final TextPatterns patterns = TextPatterns.defaults();

	private boolean skipped(String legacy) {
		return PlayerChat.tagged(patterns, TextPatterns.clean(legacy));
	}

	private boolean anyone(String legacy) {
		return PlayerChat.anyone(patterns, TextPatterns.clean(legacy));
	}

	@Test
	void rankWithoutALevel() {
		for (String line : List.of("§b[MVP§c+§b] Someone§f: meet by the shaft", "§a[VIP] Someone§f: hi", "[✌] [MVP+] Someone: hi",
				"⚝ [MVP++] Someone ♲: hi", "[MVP] Someone [Pro]: hi")) {
			assertTrue(skipped(line), line);
			assertTrue(anyone(line), line);
		}
	}

	@Test
	void noRankOnlyForTheGameLog() {
		for (String line : List.of("Someone: +5 Fossil Essence lol", "Hint: mine some gems")) {
			assertTrue(anyone(line), line);
			assertFalse(skipped(line), line);
		}
	}

	@Test
	void npcsAreGameText() {
		for (String line : List.of("§e[NPC] §bGwendolyn§f: The Mineshaft is cold!", "[NPC] Queen Mismyla: Hello", "[NPC] Bubu: +5 Fossil Essence")) {
			assertFalse(skipped(line), line);
			assertFalse(anyone(line), line);
		}
	}

	@Test
	void playerChatIsSkipped() {
		assertTrue(skipped("[89] ⚝ §b[MVP] Someone§f: royal mines"));
		assertTrue(skipped("[20] Someone: go to ice wall and then through the gate"));
		assertTrue(skipped("Friend > Someone joined."));
		assertTrue(skipped("Guild > [VIP] Someone: hi"));
		assertTrue(skipped("From [MVP+] Someone: hi"));
		assertTrue(skipped("Party > [MVP+] Someone: hi"));
	}

	@Test
	void gameTextIsKept() {
		assertFalse(skipped("§5§lWOW! §aYou found a §bGlacite Mineshaft §aportal!"));
		assertFalse(skipped("Warping..."));
		assertFalse(skipped("  FROZEN CORPSE LOOT! "));
		assertFalse(skipped("BYE! You got a +1,234 Glacite Powder bonus for leaving a Mineshaft before you died!"));
	}
}
