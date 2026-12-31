package dev.skysurveyor.recorder;

import java.util.List;
import java.util.Set;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NameMaskTest {
	@Test
	void ownNameIsYouOthersNumbered() {
		NameMask mask = new NameMask(Set.of());
		mask.update("Steve_1", List.of("Alex", "Steve_1", "Notch"));
		assertEquals("[MVP+] You entered Glacite Mineshafts!", mask.apply("[MVP+] Steve_1 entered Glacite Mineshafts!"));
		assertEquals("§b[MVP+] You's Mineshaft Portal", mask.apply("§b[MVP+] Steve_1's Mineshaft Portal"));
		assertEquals("§7[312] §aPlayer1 §7and Player2", mask.apply("§7[312] §aAlex §7and Notch"));
	}

	@Test
	void sameMaskAllFileLongAndNewNamesGetTheNext() {
		NameMask mask = new NameMask(Set.of());
		mask.update(null, List.of("Alex"));
		mask.update(null, List.of("Notch", "Alex"));
		assertEquals("Player1 Player2", mask.apply("Alex Notch"));
		mask.reset();
		mask.update(null, List.of("Notch"));
		assertEquals("Player1", mask.apply("Notch"));
	}

	@Test
	void partsOfWordsAndGameWordsStay() {
		NameMask mask = new NameMask(Set.of("Jasper"));
		mask.update(null, List.of("Ab", "jasper", "Alex", "!A-a", "Al"));
		assertEquals("Alexander Jasper Gemstone Player1", mask.apply("Alexander Jasper Gemstone Alex"));
		assertEquals("Ab", mask.apply("Ab"), "too short to be a name");
	}

	@Test
	void longerNameWinsOverItsStart() {
		NameMask mask = new NameMask(Set.of());
		mask.update(null, List.of("Alex", "Alex_2"));
		assertEquals("Player2 Player1", mask.apply("Alex_2 Alex"));
	}

	@Test
	void everyStringInAJsonLine() {
		NameMask mask = new NameMask(Set.of());
		mask.update("Alex", List.of());
		JsonObject line = JsonParser.parseString("{\"type\":\"tablist\",\"lines\":[\"[100] Alex\",\"x\"],\"stand\":{\"name\":\"Alex's Portable Campfire\"},"
				+ "\"t\":5}").getAsJsonObject();
		mask.apply(line);
		assertEquals("{\"type\":\"tablist\",\"lines\":[\"[100] You\",\"x\"],\"stand\":{\"name\":\"You's Portable Campfire\"},\"t\":5}",
				line.toString());
	}

	@Test
	void lineStructureStays() {
		NameMask mask = new NameMask(Set.of());
		mask.update(null, List.of("mark", "live"));
		JsonObject line = JsonParser.parseString("{\"type\":\"mark\",\"auto\":\"live\",\"note\":\"mark live\"}").getAsJsonObject();
		mask.apply(line);
		assertEquals("{\"type\":\"mark\",\"auto\":\"live\",\"note\":\"Player1 Player2\"}", line.toString());
	}

	@Test
	void rankedNamesFromOtherLobbiesMaskedInTheWholeLine() {
		NameMask mask = new NameMask(Set.of());
		mask.update("Steve_1", List.of());
		JsonObject line = JsonParser.parseString("{\"type\":\"chat\",\"text\":\"Party > Alex_9 hi\","
				+ "\"legacy\":\"§9The party leader, §b[MVP§c+§b] Alex_9 §ehas disconnected\"}").getAsJsonObject();
		mask.apply(line);
		assertEquals("Party > Player1 hi", line.get("text").getAsString());
		assertEquals("§9The party leader, §b[MVP§c+§b] Player1 §ehas disconnected", line.get("legacy").getAsString());
		assertEquals("[NPC] Kalhuiki", mask.apply("[NPC] Kalhuiki"), "npcs arent ranks");
	}

	private static String chat(String text) {
		JsonObject line = new JsonObject();
		line.addProperty("type", "chat");
		line.addProperty("text", TextPatterns.strip(text));
		line.addProperty("legacy", text);
		NameMask.defaults().apply(line);
		assertEquals(TextPatterns.strip(line.get("legacy").getAsString()), line.get("text").getAsString());
		return line.get("text").getAsString();
	}

	@Test
	void namesWithoutARank() {
		assertEquals("[MVP+] Player1 ●  Player2 ●  Player3 ●  ", chat("§b[MVP§9+§b] Alex_9§c ●  §7Steve_1§c ●  §7Notch22§a ●  "));
		assertEquals("Party Members: Player2 ● [VIP] Player1 ●", chat("§eParty Members: §7Steve_1§a ● §a[VIP] Alex_9§a ●"));
		assertEquals("Guild > Player1 joined.", chat("§2Guild > §7Steve_1 §ejoined."));
		assertEquals("From Player1: hi", chat("§dFrom §7Steve_1§7: hi"));
		assertEquals("Player1 has left the party.", chat("§7Steve_1 §ehas left the party."));
		assertEquals("---\n Friends (Page 1 of 4)\nPlayer1 is currently offline\nPlayer2 is in SkyBlock - Garden\n---",
				chat("---\n Friends (Page 1 of 4)\n§7Steve_1 §cis currently offline\n§7Notch22 §eis in SkyBlock - Garden\n---"));
	}

	@Test
	void withoutARankOnlyInChat() {
		JsonObject menu = JsonParser.parseString("{\"type\":\"screen\",\"text\":\"To Auctions: leaping\"}").getAsJsonObject();
		new NameMask(Set.of()).apply(menu);
		assertEquals("To Auctions: leaping", menu.get("text").getAsString());
	}

	@Test
	void anOverrideAddsARank() {
		TextPatterns patterns = TextPatterns.builtInWith(List.of("recorder.ranked \\[NEWRANK] (?<name>[A-Za-z0-9_]{3,16})"));
		NameMask mask = new NameMask(Set.of(), patterns);
		JsonObject line = JsonParser.parseString("{\"type\":\"chat\",\"legacy\":\"§d[NEWRANK] Alex_9 §ejoined the party\"}").getAsJsonObject();
		mask.apply(line);
		assertEquals("§d[NEWRANK] Player1 §ejoined the party", line.get("legacy").getAsString());
	}

	@Test
	void nameRightAfterAColourCode() {
		NameMask mask = new NameMask(Set.of());
		mask.update(null, List.of("Alex"));
		assertEquals("§bPlayer1 §#a1b2c3Player1 bAlex", mask.apply("§bAlex §#a1b2c3Alex bAlex"));
	}

	@Test
	void realVocabularyKeepsGameWords() {
		NameMask mask = NameMask.defaults();
		mask.update(null, List.of("Jasper", "Umber", "Alex"));
		assertEquals("Jasper Umber Player1", mask.apply("Jasper Umber Alex"));
	}

	@Test
	void aPlayerNamedAfterAGemIsHiddenWhereTheLineSaysItsAPlayer() {
		assertEquals("[MVP+] Player1: selling Jasper", chat("§b[MVP§9+§b] Jasper§f: selling Jasper"));
		assertEquals(" ☠ Player1 was killed by Glacite Walker.", chat("§c ☠ §7Umber§7 was killed by Glacite Walker§7."));
		assertEquals(" ☠ You were killed by Jasper.", chat("§c ☠ §7You were killed by Jasper."));
		assertEquals("Trade completed with [MVP+] Player1!", chat("§6Trade completed with §b[MVP§c+§b] Jasper§f§6!"));
		assertEquals("PRISTINE! You found Flawed Jasper Gemstone x32!", chat("§d§lPRISTINE! §fYou found §aFlawed Jasper Gemstone §8x32§f!"));
		assertEquals("[312] Player1", NameMask.defaults().apply("[312] Jasper"));
		assertEquals("Player1's Mineshaft Portal", NameMask.defaults().apply("Umber's Mineshaft Portal"));
	}

	@Test
	void yourOwnGemNameIsYou() {
		NameMask mask = NameMask.defaults();
		mask.update("Jasper", List.of());
		assertEquals("[VIP] You: Jasper", mask.apply("[VIP] Jasper: Jasper"));
	}
}
