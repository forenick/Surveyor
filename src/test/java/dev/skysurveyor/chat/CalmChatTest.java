package dev.skysurveyor.chat;

import java.util.List;
import java.util.function.ToDoubleFunction;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.chat.CalmChat.Line;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.Resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CalmChatTest {
	private static final String JADE = "§d§lPRISTINE! §fYou found §a\ue053 Flawed Jade Gemstone §8x29§f!";
	private static final String TOPAZ = "§d§lPRISTINE! §fYou found §a\ue01c Flawed Topaz Gemstone §8x24§f!";
	private static final String CLICK = "§r§f                §3§l>>> §3§lCLICK HERE§b to pick them up! §3§l<<<";
	private static final ToDoubleFunction<String> NO_PRICE = gem -> 0;

	private final CalmChat calm = new CalmChat(TextPatterns.defaults());

	@Test
	void readsTheLinesOnTheList() {
		assertEquals(Line.PRISTINE, calm.read(JADE));
		assertEquals(Line.COMPACT, calm.read("§b§lCOMPACT! §fYou found an §aEnchanted Hard Stone§f!"));
		assertEquals(Line.STASH_COUNT, calm.read("§r§f             §7You have §36,729,496 §7materials stashed away!"));
		assertEquals(Line.STASH_TYPES, calm.read("§r§f             §8(This totals 14 types of materials stashed!)"));
		assertEquals(Line.STASH_CLICK, calm.read(CLICK));
		assertEquals(Line.STASH_BLANK, calm.read("  "));
	}

	@Test
	void leavesEveryOtherLineAlone() {
		for (String line : Resources.lines("/pattern-examples.txt")) {
			String key = line.split("\\|", 2)[0];
			if (line.startsWith("#") || line.isBlank() || key.startsWith("calm.") || key.equals("pristine") || key.equals("stash.count")) continue;
			assertEquals(Line.OTHER, calm.read(line.substring(key.length() + 1)), line);
		}
	}

	@Test
	void leavesTheSameWordsFromAPlayerAlone() {
		for (String sender : List.of("§8[§e91§8] §7Steve_1§7: ", "§9Party §8> §b[MVP] Steve_1§f: ", "§dFrom §b[MVP] Steve_1§7: ", "§2Guild > §7Steve_1: ", "Steve_1: ")) {
			assertEquals(Line.OTHER, calm.read(sender + "PRISTINE! You found Flawed Jade Gemstone x29!"));
			assertEquals(Line.OTHER, calm.read(sender + "COMPACT! You found an Enchanted Hard Stone!"));
		}
	}

	@Test
	void leavesTheItemStashAlone() {
		assertEquals(Line.OTHER, calm.read("§r§f                     §7You have §31 §7item stashed away!"));
		assertEquals(Line.OTHER, calm.read(CLICK));
		assertEquals(Line.OTHER, calm.read("  "));
	}

	@Test
	void countsDropsGemsAndCoins() {
		calm.add(JADE);
		assertEquals("§d§lPRISTINE! §a\ue053 Flawed Jade Gemstone §8x29 §7in 1 drop", calm.text(NO_PRICE));
		for (int i = 0; i < 99; i++) calm.add(JADE);
		assertEquals("§d§lPRISTINE! §a\ue053 Flawed Jade Gemstone §8x2,900 §7in 100 drops§7, §629.0k coins",
				calm.text(gem -> gem.equals("Jade") ? 800 : 0));
		assertNull(calm.hover());
	}

	@Test
	void moreKindsGoInTheHover() {
		calm.add(TOPAZ);
		calm.add(JADE);
		assertEquals("§d§lPRISTINE! §aFlawed Gemstones §8x53 §7in 2 drops", calm.text(NO_PRICE));
		assertEquals("§a\ue053 Flawed Jade Gemstone §8x29\n§a\ue01c Flawed Topaz Gemstone §8x24", calm.hover());
		calm.clear();
		calm.add(JADE);
		assertEquals("§d§lPRISTINE! §a\ue053 Flawed Jade Gemstone §8x29 §7in 1 drop", calm.text(NO_PRICE));
	}
}
