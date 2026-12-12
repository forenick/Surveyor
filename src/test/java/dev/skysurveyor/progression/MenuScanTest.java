package dev.skysurveyor.progression;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.progression.Owned.Place;
import dev.skysurveyor.progression.Owned.State;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// progression slice 8: the send path, the Menus fold, the in-menu guide, the Loadouts reader
// loadouts fixture: nicks (1/3) Loadouts, log 2026-12-10_20-12-04, uuids + timestamps out
class MenuScanTest {
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final GearText TEXT = new GearText(PATTERNS, Upgrades.defaults());
	private static final long NOW = 1_800_000_000_000L;
	private static final long HOUR = 60 * 60 * 1000L;
	private static final long DAY = 24 * HOUR;

	// send path

	// a new command must show up here first
	@Test
	void commandsArePinned() {
		Map<String, String> all = new LinkedHashMap<>();
		List<String> confirmed = new ArrayList<>();
		List<String> sendable = new ArrayList<>();
		for (Menu m : Menu.values()) {
			all.put(m.name(), m.command());
			if (m.confirmed) confirmed.add(m.command());
			if (m.confirmed && m.read) sendable.add(m.command());
		}
		assertEquals(Map.of("STATS", "stats", "PETS", "pets", "ACCESSORIES", "accessories", "HOTM", "hotm", "LOADOUTS", "loadouts", "ATTRIBUTES", "attributemenu"), all);
		// nick 12-12. attributemenu waits for a reader
		assertEquals(List.of("stats", "pets", "accessories", "hotm", "loadouts", "attributemenu"), confirmed);
		assertEquals(List.of("stats", "pets", "accessories", "hotm", "loadouts"), sendable);
		for (Menu m : Menu.values()) assertTrue(m.command().matches("[a-z]+"), m.name());
	}

	// no reader, no send, even when confirmed
	@Test
	void gateNoReaderNever() {
		MenuGate gate = new MenuGate();
		assertEquals(MenuGate.No.NO_READER, gate.check(Menu.ATTRIBUTES, true, false, NOW));
		for (Menu m : Menu.values()) {
			if (!m.read) assertEquals(MenuGate.No.NO_READER, gate.check(m, true, false, NOW), m.name());
		}
		assertNull(gate.check(Menu.HOTM, true, false, NOW));
	}

	@Test
	void gateOnlyOnSkyblock() {
		assertEquals(MenuGate.No.OFF_SKYBLOCK, new MenuGate().check(Menu.PETS, false, false, NOW));
	}

	@Test
	void gateNeverInAContainer() {
		assertEquals(MenuGate.No.CONTAINER_OPEN, new MenuGate().check(Menu.PETS, true, true, NOW));
	}

	// a double click sends once, a refused one doesnt count
	@Test
	void gateOncePerClick() {
		MenuGate gate = new MenuGate();
		assertEquals(MenuGate.No.OFF_SKYBLOCK, gate.check(Menu.PETS, false, false, NOW));
		assertNull(gate.check(Menu.PETS, true, false, NOW));
		assertEquals(MenuGate.No.TOO_SOON, gate.check(Menu.PETS, true, false, NOW + 200));
		assertEquals(MenuGate.No.TOO_SOON, gate.check(Menu.STATS, true, false, NOW + MenuGate.GAP_MILLIS - 1));
		assertNull(gate.check(Menu.STATS, true, false, NOW + MenuGate.GAP_MILLIS));
	}

	// MenuCommands is the only sender, only ProgressionPanel's Open calls it
	@Test
	void oneSender() throws IOException {
		Pattern send = Pattern.compile("sendCommand|sendChat|sendUnattendedCommand|sendUnsignedCommand|Serverbound|connection\\.send\\(|getConnection\\(\\)\\.send|handleContainerInput|handleInventoryMouseClick");
		Pattern open = Pattern.compile("MenuCommands\\.open\\(");
		List<String> senders = new ArrayList<>();
		List<String> openers = new ArrayList<>();
		try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
			for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
				for (String line : Files.readAllLines(f)) {
					if (line.strip().startsWith("//")) continue;
					if (send.matcher(line).find()) senders.add(f.getFileName().toString());
					if (open.matcher(line).find()) openers.add(f.getFileName().toString());
				}
			}
		}
		assertEquals(List.of("MenuCommands.java"), senders);
		assertEquals(List.of("ProgressionPanel.java"), openers);
	}

	// the Menus fold

	@Test
	void foldStates() {
		Gear gear = new Gear();
		List<MenuList.Row> rows = MenuList.rows(gear, NOW);
		assertEquals(List.of(Menu.STATS, Menu.PETS, Menu.ACCESSORIES, Menu.HOTM, Menu.LOADOUTS), rows.stream().map(MenuList.Row::menu).toList());
		assertTrue(rows.stream().allMatch(r -> r.read(NOW).equals("Not yet")));
		assertEquals(5, MenuList.left(rows));

		gear.slot("menu.cloak", null, NOW - 2 * HOUR);
		gear.page(Gear.PETS, 1, 3, List.of(), NOW);
		gear.loadoutsRead(NOW - 3 * DAY);
		gear.perk("Mining Speed", 50, 0, true, NOW - 40 * DAY);
		rows = MenuList.rows(gear, NOW);
		// not read, then pages missing, then the oldest
		assertEquals(List.of(Menu.ACCESSORIES, Menu.HOTM, Menu.PETS, Menu.LOADOUTS, Menu.STATS), rows.stream().map(MenuList.Row::menu).toList());
		assertEquals(List.of("Not yet", "Not yet", "1 of 3 pages", "3d ago", "2h ago"), rows.stream().map(r -> r.read(NOW)).toList());
		assertEquals(3, MenuList.left(rows));

		for (int p = 2; p <= 3; p++) gear.page(Gear.PETS, p, 3, List.of(), NOW - HOUR);
		MenuList.Row pets = MenuList.row(gear, Menu.PETS, NOW);
		// as old as its oldest page
		assertEquals(MenuList.State.READ, pets.state());
		assertEquals("1h ago", pets.read(NOW));
		// a search page never makes it whole
		Gear search = new Gear();
		search.page(Gear.ACCESSORIES, 0, 0, List.of(), NOW);
		assertEquals("Not yet", MenuList.row(search, Menu.ACCESSORIES, NOW).read(NOW));
	}

	@Test
	void hotmReadFromATree() {
		Gear gear = new Gear();
		gear.tree("crystaline", false, Map.of("Mining Speed", new Gear.Perk(NOW - HOUR, 50, 0, true)), NOW - HOUR);
		assertEquals("1h ago", MenuList.row(gear, Menu.HOTM, NOW).read(NOW));
	}

	// in the menu

	@Test
	void guideTurnsPagesAndGoesBack() {
		MenuGuide guide = new MenuGuide(PATTERNS);
		guide.start(Menu.PETS, NOW);
		// still on the tab, the menu comes a moment later
		assertEquals(MenuGuide.Step.NONE, guide.tick(null, true, NOW + 100));
		assertEquals(MenuGuide.Step.NONE, guide.tick("§r(1/3) Pets", true, NOW + 300));
		MenuGuide.View view = guide.view("§r(1/3) Pets");
		assertEquals("Pets", view.name());
		assertEquals(List.of(new MenuGuide.Page(1, true), new MenuGuide.Page(2, false), new MenuGuide.Page(3, false)), view.pages());
		assertTrue(view.outline());
		assertFalse(view.done());
		guide.tick("§r(2/3) Pets", true, NOW + 1000);
		guide.tick("§r(3/3) Pets", true, NOW + 2000);
		view = guide.view("§r(3/3) Pets");
		assertTrue(view.done());
		assertFalse(view.outline());
		// esc: a moment w/o a screen, then back
		assertEquals(MenuGuide.Step.NONE, guide.tick(null, false, NOW + 3000));
		assertEquals(MenuGuide.Step.BACK, guide.tick(null, false, NOW + 3000 + MenuGuide.CLOSED_MILLIS));
		assertNull(guide.menu());
		assertNull(guide.view("§r(3/3) Pets"));
	}

	@Test
	void guideNoPanelOnOtherMenus() {
		MenuGuide guide = new MenuGuide(PATTERNS);
		// never started = a menu opened by hand
		assertEquals(MenuGuide.Step.NONE, guide.tick("§r(1/3) Pets", true, NOW));
		assertEquals(MenuGuide.Step.NONE, guide.tick(null, false, NOW + 1000));
		assertNull(guide.view("§r(1/3) Pets"));
		guide.start(Menu.STATS, NOW);
		assertNull(guide.view("§r(1/3) Pets"));
		guide.tick("§rStats & Equipment", true, NOW + 100);
		MenuGuide.View view = guide.view("§rStats & Equipment");
		assertEquals(List.of(), view.pages());
		assertTrue(view.done());
		assertFalse(view.outline());
		// on to another menu: no way back
		assertEquals(MenuGuide.Step.NONE, guide.tick("§rSkyBlock Menu", true, NOW + 200));
		assertNull(guide.menu());
		assertEquals(MenuGuide.Step.NONE, guide.tick(null, false, NOW + 2000));
	}

	@Test
	void guideWaitsAMinute() {
		MenuGuide guide = new MenuGuide(PATTERNS);
		guide.start(Menu.PETS, NOW);
		guide.tick(null, true, NOW + MenuGuide.WAIT_MILLIS + 1);
		assertNull(guide.menu());
		assertEquals(MenuGuide.Step.NONE, guide.tick("§r(1/3) Pets", true, NOW + MenuGuide.WAIT_MILLIS + 2));
		assertEquals(MenuGuide.Step.NONE, guide.tick(null, false, NOW + MenuGuide.WAIT_MILLIS + 2000));
	}

	@Test
	void nextPageByName() {
		MenuGuide guide = new MenuGuide(PATTERNS);
		assertTrue(guide.nextPage("§aNext Page"));
		assertFalse(guide.nextPage("§aPrevious Page"));
	}

	// loadouts

	@Test
	void equippedLines() {
		assertEquals("spawning", TEXT.equipped("§aYou equipped spawning!"));
		assertEquals("shaft mine", TEXT.equipped("§aYou equipped shaft mine!"));
		assertEquals("Loadout 9", TEXT.equipped("§aYou equipped Loadout 9!"));
		assertNull(TEXT.equipped("§aAutopet §eequipped your §7[Lvl 100] §6Glacite Golem§e! §a§lVIEW RULE"));
	}

	// the worn set answers like Stats & Equipment, w/o a loadout name
	@Test
	void wornSetIsStatsAndEquipment() {
		Gear gear = new Gear();
		List<String> changed = feed(gear, null);
		assertTrue(changed.containsAll(List.of("menu.necklace", "menu.cloak", "menu.belt", "menu.gloves", "menu.helmet", "menu.chestplate", "menu.leggings", "menu.boots",
				"menu.pet")), changed.toString());
		assertEquals("SAPPHIRE_CLOAK", gear.slot("menu.cloak", NOW).item().id());
		assertEquals("PET", gear.slot("menu.pet", NOW).item().id());
		assertEquals(NOW, gear.loadoutsRead());
		assertTrue(gear.loadouts().isEmpty());
	}

	@Test
	void loadoutSetWhenItsLoreAgrees() {
		Gear gear = new Gear();
		List<String> changed = feed(gear, "spawning");
		assertTrue(changed.contains("loadout.spawning"));
		Gear.Loadout l = gear.loadout("spawning", NOW);
		assertEquals("crystaline", l.tree());
		assertEquals("DIVAN_PENDANT", l.set().get("necklace").id());
		// lore says Scatha, Scatha is out
		assertEquals("SCATHA", l.set().get("pet").data().getAsJsonObject("petInfo").get("type").getAsString());
		// same pieces, but its pet is the golem: the set counts, the pet doesnt
		feed(gear, "shaft mine");
		Gear.Loadout shaft = gear.loadout("shaft mine", NOW);
		assertEquals("Heart of the Mountain 1", shaft.tree());
		assertFalse(shaft.set().containsKey("pet"));
		assertEquals(8, shaft.set().size());
		// other pieces in its lore
		feed(gear, "Loadout 9");
		assertNull(gear.loadout("Loadout 9", NOW));
		// not on this page
		feed(gear, "Loadout 40");
		assertNull(gear.loadout("Loadout 40", NOW));
	}

	// the loadout on at a block hit answers equipment for that place
	@Test
	void loadoutPerPlace() {
		Gear gear = new Gear();
		gear.loadout("shaft mine", Map.of("cloak", item("Sapphire Cloak", "SAPPHIRE_CLOAK")), "Heart of the Mountain 1", NOW);
		gear.slot("menu.cloak", item("Titanium Cloak", "TITANIUM_CLOAK"), NOW);
		List<String> changed = TEXT.blockHit(gear, Place.SHAFT.key, null, List.of(), null, "shaft mine", NOW);
		assertEquals(List.of("shaft.loadout"), changed);
		Owned owned = Owned.of(Upgrades.defaults(), gear);
		Owned.Answer shaft = owned.answer("cloak_base", Place.SHAFT, NOW);
		assertEquals(State.HAS, shaft.state());
		assertEquals(2, shaft.have().tier());
		assertEquals("loadout.shaft mine.cloak", shaft.from());
		assertEquals("SAPPHIRE_CLOAK", gear.slot(shaft.from(), NOW).item().id());
		assertEquals(1, owned.answer("cloak_base", Place.TUNNELS, NOW).have().tier());
		// forgotten loadout: Stats & Equipment again
		gear.slot("menu.cloak", item("Titanium Cloak", "TITANIUM_CLOAK"), NOW + 31 * DAY);
		assertEquals(1, Owned.of(Upgrades.defaults(), gear).answer("cloak_base", Place.SHAFT, NOW + 31 * DAY).have().tier());
	}

	// saved

	@Test
	void savedKeysLast() {
		Gear gear = new Gear();
		feed(gear, "spawning");
		TEXT.blockHit(gear, Place.TUNNELS.key, null, List.of(), null, "spawning", NOW);
		JsonObject json = gear.toJson();
		assertEquals(List.of("version", "slots", "pages", "perks", "active_pet", "marks", "loadouts", "loadout_place", "loadouts_read"), List.copyOf(json.keySet()));
		Gear back = Gear.fromJson(json.toString());
		assertEquals(json, back.toJson());
		assertEquals("spawning", back.loadoutAt("tunnels", NOW).name());
		assertEquals("crystaline", back.loadout("spawning", NOW).tree());
		JsonObject seen = gear.seenJson("loadout.spawning").getAsJsonObject();
		assertEquals("crystaline", seen.get("tree").getAsString());
		assertEquals("Blazing Sapphire Cloak", seen.getAsJsonObject("set").getAsJsonObject("cloak").get("name").getAsString());
		assertEquals("spawning", gear.seenJson("tunnels.loadout").getAsJsonObject().get("name").getAsString());
		// /sv debug gear
		List<String> listing = GearListing.lines(gear, Upgrades.defaults(), NOW);
		assertTrue(listing.stream().anyMatch(l -> l.startsWith("§eTunnels") && l.contains("loadout spawning")), listing.toString());
		assertTrue(listing.stream().anyMatch(l -> l.startsWith("§eLoadout spawning§7 just now, crystaline: ")), listing.toString());
	}

	// a slice 7 file (the game test seed) loads + saves as it was
	@Test
	void sliceSevenFileUnchanged() throws IOException {
		String raw = Files.readString(Path.of("src/gametest/resources/seed/progression.json"));
		JsonObject file = JsonParser.parseString(raw).getAsJsonObject();
		assertEquals(file, Gear.fromJson(raw).toJson());
		assertFalse(file.has("loadouts"));
	}

	private static Gear.Item item(String name, String id) {
		JsonObject data = new JsonObject();
		data.addProperty("id", id);
		return new Gear.Item(name, data);
	}

	private static List<String> feed(Gear gear, String loadout) {
		JsonObject screen = OwnedTest.screen("(1/3) Loadouts", "2026-12-10");
		List<GearText.Slot> slots = new ArrayList<>();
		screen.getAsJsonArray("slots").forEach(e -> slots.add(OwnedTest.slot(e.getAsJsonObject(), e.getAsJsonObject().get("slot").getAsInt())));
		List<String> changed = TEXT.screen(gear, screen.get("title").getAsString(), slots, null, loadout, NOW);
		assertNotNull(changed);
		return changed;
	}
}
