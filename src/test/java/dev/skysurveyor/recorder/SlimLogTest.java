package dev.skysurveyor.recorder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.ability.AbilityText;
import dev.skysurveyor.detection.RecordingReplay;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.FossilEssence;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlimLogTest {
	private final SlimLog slim = new SlimLog(TextPatterns.builtInWith(List.of()));

	@Test
	void keepsChatAPatternReads() {
		for (String line : List.of("§d§lPRISTINE! §fYou found §a Flawed Aquamarine Gemstone §8x32§f!",
				"§5§lWOW! §aYou found a §bGlacite Mineshaft §aportal!",
				"§aYou used your §6Mining Speed Boost §aPickaxe Ability!",
				"§r    §bGlacite Powder §8x4,475",
				"§6[Sacks] §a+3,094§e items§e.§8 (Last 20s.)",
				"§f                    §d§lBETTER TOGETHER STARTED!",
				"§r§f             §7You have §36,729,496 §7materials stashed away!")) {
			assertTrue(slim.reads(line), line);
		}
	}

	@Test
	void dropsTheRest() {
		for (String line : List.of("§eProfile ID: §a11111111-2222-4333-8444-555555555555",
				"§cThere are blocks in the way!",
				"§c ☠ §7Steve_42§7 was killed by Glacite Walker§7.",
				"§9§m-----------------------------\n§6[MVP§6++§6] Steve_42§f §eentered §aGlacite Mineshafts§e!\n§9§m-----------------------------",
				"§7Sending to server mini147DN...",
				"§eThe party was transferred to §b[MVP§3+§b] Steve_1 §eby §7Steve_2",
				"§r ", "")) {
			assertFalse(slim.reads(line), line);
		}
	}

	@Test
	void menuPatternsDontLetChatIn() {
		for (String line : List.of("§6[Auction] §aSteve_42 §ebought §fMole §efor §61,000 coins §lCLICK",
				"§6[Auction] §aSteve_42 §ebought §7[Lvl 1] §6Mole §efor §61,000 coins §lCLICK",
				"§b[MVP§c+§b] Steve_42§f: who does tier V",
				"§b[MVP§c+§b] Steve_42§f: brb in 30s")) {
			assertFalse(slim.reads(line), line);
		}
	}

	@Test
	void playerChatNeverGetsIn() {
		assertFalse(slim.reads("§8[§d338§8] §b[MVP§c+§b] Steve_42§f: +5 Fossil Essence lol"));
		assertFalse(slim.reads("§9Party §8> §b[MVP§c+§b] Steve_42§f: +5 Fossil Essence lol"));
	}

	@Test
	void playersWithoutALevelStayOut() {
		for (String chat : List.of("§b[MVP§c+§b] Steve_42§f: +5 Fossil Essence lol", "§7Steve_42§7: +5 Fossil Essence lol")) {
			assertNull(slim.keep(text("chat", chat)), chat);
		}
		assertNotNull(slim.keep(text("chat", "§e[NPC] §bBubu§f: +5 Fossil Essence")));
	}

	@Test
	void droppedBarEndsTheKeptOne() {
		String essence = "§c100 HP §b+5 Fossil Essence";
		assertNull(slim.keep(text("actionbar", "§c100 HP")), "nothing kept b4 it");
		assertEquals(essence, slim.keep(text("actionbar", essence)).get("legacy").getAsString());
		JsonObject gone = slim.keep(text("actionbar", "§c100 HP §b12 Purse"));
		assertEquals("{\"type\":\"actionbar\",\"text\":\"\",\"legacy\":\"\"}", gone.toString());
		assertNull(slim.keep(text("actionbar", "§c100 HP")), "once");
		assertNotNull(slim.keep(text("actionbar", essence)));
		slim.keep(json("{\"t\":5,\"type\":\"world_change\"}"));
		assertNull(slim.keep(text("actionbar", "§c100 HP")), "new world starts over");
	}

	@Test
	void essenceTwiceReplaysTwice() {
		List<JsonObject> full = List.of(text("world_change", ""), text("actionbar", "100 HP +5 Fossil Essence"), text("actionbar", "100 HP"),
				text("actionbar", "100 HP +5 Fossil Essence"), text("actionbar", "100 HP +5 Fossil Essence"));
		List<JsonObject> kept = full.stream().map(line -> slim.keep(line.deepCopy())).filter(Objects::nonNull).toList();
		assertEquals(2, essences(full));
		assertEquals(2, essences(kept));
	}

	private static int essences(List<JsonObject> lines) {
		List<ShaftEvent> events = new ArrayList<>();
		ShaftTracker tracker = new ShaftTracker(TextPatterns.builtInWith(List.of()), events::add);
		for (JsonObject line : lines) {
			line.addProperty("t", 1);
			RecordingReplay.feed(line, tracker, t -> {
			});
		}
		return (int) events.stream().filter(FossilEssence.class::isInstance).count();
	}

	@Test
	void abilityRowOnlyWhenItIsOne() {
		for (String row : List.of("§r §fMining Speed Boost: §aAvailable", "§r §fMining Speed Boost: §c38s", "§r §7None selected!")) {
			assertEquals(row, slim.keep(ability(row)).get("line").getAsString());
		}
		JsonObject other = slim.keep(ability("§r Bank: §6582.4M"));
		assertEquals("", other.get("line").getAsString());
		assertNull(new AbilityText(TextPatterns.builtInWith(List.of())).widget(other.get("line").getAsString()));
	}

	@Test
	void startPetRowOnlyWhenItIsOne() {
		String start = "{\"t\":0,\"type\":\"start\",\"pet\":{\"name\":\"Mammoth\",\"level\":100,\"rarity\":\"6\",\"line\":\"%s\"}}";
		for (String row : List.of("§r §7[Lvl 100] §6Mammoth", "§r §7No pet selected")) {
			assertEquals(row, slim.keep(json(start.formatted(row))).getAsJsonObject("pet").get("line").getAsString());
		}
		JsonObject pet = slim.keep(json(start.formatted("§r Bank: §6582.4M"))).getAsJsonObject("pet");
		assertEquals("{\"name\":\"Mammoth\",\"level\":100,\"rarity\":\"6\"}", pet.toString());
	}

	private static JsonObject text(String type, String legacy) {
		JsonObject json = new JsonObject();
		json.addProperty("type", type);
		json.addProperty("text", TextPatterns.clean(legacy));
		json.addProperty("legacy", legacy);
		return json;
	}

	private static JsonObject ability(String row) {
		JsonObject json = new JsonObject();
		json.addProperty("type", "ability_widget");
		json.addProperty("line", row);
		return json;
	}

	@Test
	void wholeLineOrNothing() {
		JsonObject kept = slim.keep(json("{\"t\":1,\"type\":\"chat\",\"text\":\"x\",\"legacy\":\"§6[Sacks] §a+3,094§e items§e.§8 (Last 20s.)\","
				+ "\"hover\":[\"  §a+64 §bGlacite §8(Mining Sack)\"]}"));
		assertEquals(1, kept.getAsJsonArray("hover").size());
		assertNull(slim.keep(json("{\"t\":1,\"type\":\"title\",\"text\":\"x\",\"legacy\":\"§r§c§lFROSTBITE!\"}")));
		assertNull(slim.keep(json("{\"t\":1,\"type\":\"actionbar\",\"text\":\"x\",\"legacy\":\"§63,862/3,487     §b Glacite Tunnels\"}")));
		assertNotNull(slim.keep(json("{\"t\":1,\"type\":\"actionbar\",\"text\":\"x\","
				+ "\"legacy\":\"§63,862/3,487     §3+181.5 Mining (511,055,355/0)\"}")));
	}

	@Test
	void tabListOnlyWhatIsRead() {
		List<String> read = List.of("§r               §3§lInfo", "§b§lArea: §7Mineshaft", "§e§lPet:", "§r §7[Lvl 100] §6Mammoth", "§e§lStats:",
				"§r Mining Speed: §66576", "§b§lFrozen Corpses:", "§r §9Lapis§f: §c§lNOT LOOTED", "§9§lPickaxe Ability:",
				"§r §fMining Speed Boost: §aAvailable");
		JsonObject first = lines("tablist", "§r         §a§lPlayers §f(1)", "§8[§d342§8] §6Steve_42 §6§l⸕", "", read.get(0), read.get(1),
				"§r Server: §8mini147DN", "", "§e§lProfile: §aApple", "§r Bank: §6582.4M", "", read.get(2), read.get(3), "§r §b§lMAX LEVEL", "",
				read.get(4), read.get(5), "", read.get(6), read.get(7), "", read.get(8), read.get(9));
		assertEquals(read, strings(slim.keep(first)));
		assertNull(slim.keep(lines("tablist", read.toArray(String[]::new))));
		assertEquals(1, strings(slim.keep(lines("tablist", "§b§lArea: §7Mineshaft", "§8[§d1§8] §6Alex_9"))).size());
	}

	@Test
	void scoreboardOnlyWhatIsRead() {
		JsonObject board = lines("scoreboard", "§e§lSKYBLOCK", "§712/16/26 §8m19§8§y§8§80DM", "§f Early Summer 9t§f§w§fh", "§b §7 §bGreat Glacite Lake",
				"§fCold: §b-4❄§b§s", "§fPurse: §6582,400,000");
		assertEquals(List.of("§e§lSKYBLOCK", "§712/16/26 §8m19§8§y§8§80DM", "§b §7 §bGreat Glacite Lake", "§fCold: §b-4❄§b§s"),
				strings(slim.keep(board.deepCopy())));
		assertNull(slim.keep(board.deepCopy()), "same lines");
		slim.keep(json("{\"t\":5,\"type\":\"world_change\"}"));
		assertNotNull(slim.keep(board.deepCopy()));
	}

	@Test
	void aGuestIslandsOwnerIsNotAZone() {
		JsonObject board = lines("scoreboard", "§e§lSKYBLOCK", "§a §7  §b[MVP§c+§b] Steve_1's", "§a §7✌ §7(§a2§7/6)");
		assertEquals(List.of("§e§lSKYBLOCK"), strings(slim.keep(board)));
	}

	@Test
	void emptiedListIsWrittenOnce() {
		assertNull(slim.keep(lines("scoreboard")), "nothing b4 either");
		slim.keep(lines("scoreboard", "§e§lSKYBLOCK"));
		assertEquals(List.of(), strings(slim.keep(lines("scoreboard", "§fPurse: §61"))));
		assertNull(slim.keep(lines("scoreboard", "§fPurse: §62")));
	}

	@Test
	void footerKeepsTheEffects() {
		JsonObject line = new JsonObject();
		line.addProperty("type", "tab_header_footer");
		line.addProperty("header", "§bYou are playing on §e§lMC.HYPIXEL.NET§r\n§r§s");
		line.addProperty("footer", "§r\n§a§lActive Effects\n§r§7You have §e6 §7non-god effects.\n§r§aChilled Pristine Potato I §f45m\n§r§s\n"
				+ "§d§lCookie Buff\n§r§f4 days, 2 hours");
		JsonObject kept = slim.keep(line);
		assertEquals("", kept.get("header").getAsString());
		assertEquals("§a§lActive Effects\n§r§7You have §e6 §7non-god effects.\n§r§aChilled Pristine Potato I §f45m", kept.get("footer").getAsString());
	}

	@Test
	void blocksWithoutTheirPlace() {
		assertEquals("{\"t\":2,\"type\":\"block_hit\"}", slim.keep(json("{\"t\":2,\"type\":\"block_hit\",\"x\":-15,\"y\":140,\"z\":394}")).toString());
		assertEquals("{\"t\":2,\"type\":\"block_break\",\"block\":\"blue_stained_glass_pane\",\"ticks\":3}", slim.keep(json(
				"{\"t\":2,\"type\":\"block_break\",\"x\":-16,\"y\":136,\"z\":395,\"block\":\"blue_stained_glass_pane\",\"ticks\":3}")).toString());
	}

	@Test
	void neverThese() {
		for (String type : List.of("position", "armor_stand", "armor_stand_gone", "held_item", "screen", "screen_close", "sound", "particle",
				"bossbar", "block_crack", "something_new")) {
			assertNull(slim.keep(json("{\"t\":1,\"type\":\"" + type + "\"}")), type);
		}
		for (String type : List.of("live", "live_entry", "mark", "settings", "gear_seen", "start", "stop")) {
			assertNotNull(slim.keep(json("{\"t\":1,\"type\":\"" + type + "\"}")), type);
		}
	}

	@Test
	void newPatternsCountAtOnce() {
		TextPatterns patterns = TextPatterns.builtInWith(List.of());
		SlimLog log = new SlimLog(patterns);
		assertNull(log.keep(lines("scoreboard", "§fPurse: §61")));
		patterns.replaceOverrides(List.of("log.keep ^Purse: "));
		log.keep(json("{\"t\":1,\"type\":\"patterns\"}"));
		assertNotNull(log.keep(lines("scoreboard", "§fPurse: §61")));
	}

	private static JsonObject lines(String type, String... lines) {
		JsonObject json = new JsonObject();
		json.addProperty("type", type);
		JsonArray array = new JsonArray();
		for (String line : lines) array.add(line);
		json.add("lines", array);
		return json;
	}

	private static List<String> strings(JsonObject json) {
		return json.getAsJsonArray("lines").asList().stream().map(e -> e.getAsString()).toList();
	}

	private static JsonObject json(String line) {
		return JsonParser.parseString(line).getAsJsonObject();
	}

	@Test
	void aLandingKeepsNoPosition() {
		JsonObject landing = JsonParser.parseString("{\"type\":\"leap_landing\",\"x\":1.5,\"y\":120.0,\"z\":-30.2,\"ring_off\":0.12}").getAsJsonObject();
		assertEquals("{\"type\":\"leap_landing\",\"ring_off\":0.12}", slim.keep(landing).toString());
	}
}
