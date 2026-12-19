package dev.skysurveyor.card;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OwnRankTest {
	private static final String ME = "Miner_42";

	@Test
	void shaftEntryLine() {
		assertEquals("§b[MVP§a+§b]", OwnRank.find("§9§m-----------------------------\n§b[MVP§a+§b] Miner_42§f §eentered §aGlacite Mineshafts§e!\n§9§m-----------------------------", ME));
		assertEquals("§6[MVP§6++§6]", OwnRank.find("§9§m-----------------------------\n§6[MVP§6++§6] Miner_42§f §eentered §aGlacite Mineshafts§e!\n§9§m-----------------------------", ME));
	}

	@Test
	void lobbyLines() {
		assertEquals("§6[MVP§6++§6]", OwnRank.find("§r §b>§c>§a>§r §r§6[MVP§6++§6] Miner_42§f §6slid into the lobby!§r §a<§c<§b<", ME));
		assertEquals("§b[MVP§a+§b]", OwnRank.find("§r§b[MVP§a+§b] Miner_42§f §6joined the lobby!", ME));
	}

	@Test
	void ownChatLines() {
		assertEquals("§b[MVP§a+§b]", OwnRank.find("§r§b[MVP§a+§b] Miner_42§f§f: nice", ME));
		assertEquals("§b[MVP§a+§b]", OwnRank.find("§r§8[§d341§8] §f §r§b[MVP§a+§b] Miner_42§f§7 is holding §r§8[§bGlacial Divan's Drill§8]", ME));
		assertEquals("§b[MVP§a+§b]", OwnRank.find("§b[MVP§a+§b] Miner_42 §einvited §b[MVP§6+§b] Someone_Else §eto the party! They have §c60 §eseconds to accept.", ME));
	}

	@Test
	void otherPlayersAreNotUs() {
		assertNull(OwnRank.find("§r§b[MVP§c+§b] Someone_Else§f §6slid into the lobby!", ME));
		assertNull(OwnRank.find("§r§b[MVP§c+§b] Miner_421§f §6slid into the lobby!", ME));
		assertNull(OwnRank.find("§r§b[MVP§c+§b] Someone_Else§f§f: hi Miner_42", ME));
		assertNull(OwnRank.find("§7Miner_42§7: no rank", ME));
		assertNull(OwnRank.find(null, ME));
	}

	@Test
	void colourIsTheBracketColour() {
		assertEquals('b', OwnRank.color("§b[MVP§a+§b]"));
		assertEquals('6', OwnRank.color("§6[MVP§6++§6]"));
		assertEquals('7', OwnRank.color(null));
	}
}
