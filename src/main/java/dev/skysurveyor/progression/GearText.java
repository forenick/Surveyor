package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

import com.google.gson.JsonObject;

import dev.skysurveyor.detection.TextPatterns;

// the four menus, the tab Pet widget and a block hit into Gear (design s6). slots + formats from the game logs
// returns the keys that changed, for gear_seen + the save
public final class GearText {
	// Stats & Equipment, logs 11-22 + 12-01 + 12-10
	private static final Map<Integer, String> EQUIPMENT = Map.of(10, "necklace", 19, "cloak", 28, "belt", 37, "gloves", 11, "helmet", 20,
			"chestplate", 29, "leggings", 38, "boots", 47, "pet");
	public static final List<String> ARMOR = List.of("helmet", "chestplate", "leggings", "boots");
	public static final String MENU = "menu";
	public static final String HOTM = "hotm";
	public static final String TREES = "trees";

	// custom = the items custom data as json, null = none
	public record Slot(int index, String name, List<String> lore, JsonObject custom) {
	}

	private final TextPatterns patterns;
	private final Set<String> drills = new HashSet<>();

	public GearText(TextPatterns patterns, Upgrades upgrades) {
		this.patterns = patterns;
		for (Upgrades.Upgrade u : upgrades.list()) {
			if (!"drill".equals(u.on().slot())) continue;
			drills.addAll(u.on().items());
			for (Upgrades.Tier t : u.tiers()) {
				if (u.on().item()) drills.addAll(t.items());
			}
		}
	}

	public List<String> screen(Gear gear, String title, List<Slot> slots, long now) {
		return screen(gear, title, slots, null, now);
	}

	// title legacy. place = where the menu was opened, null = neither. empty = not a menu we read, or its contents arent in yet
	public List<String> screen(Gear gear, String title, List<Slot> slots, Owned.Place place, long now) {
		String clean = TextPatterns.clean(title);
		if (!patterns.matches("gear.equipment_screen", clean) && !patterns.matches("gear.pets_screen", clean)
				&& !patterns.matches("gear.bag_screen", clean) && !patterns.matches("gear.bag_search", clean) && !patterns.matches("gear.hotm_screen", clean)) {
			return List.of();
		}
		if (slots.stream().noneMatch(s -> patterns.matches("gear.close", TextPatterns.clean(s.name())))) return List.of();
		List<String> changed = new ArrayList<>();
		if (patterns.matches("gear.equipment_screen", clean)) {
			for (Slot s : slots) {
				String slot = EQUIPMENT.get(s.index());
				if (slot == null) continue;
				String key = MENU + "." + slot;
				// empty = a pane "Empty Helmet Slot" w/o custom data
				if (gear.slot(key, item(s), now)) changed.add(key);
			}
			return changed;
		}
		Matcher pets = patterns.match("gear.pets_screen", clean);
		if (pets != null) {
			List<Gear.Item> items = new ArrayList<>();
			for (Slot s : slots) {
				Gear.Item i = item(s);
				if (i != null && i.data().has("petInfo")) items.add(i);
			}
			int page = Integer.parseInt(pets.group("page"));
			if (gear.page(Gear.PETS, page, Integer.parseInt(pets.group("of")), items, now)) changed.add(Gear.PETS + "." + page);
			return changed;
		}
		Matcher bag = patterns.match("gear.bag_screen", clean);
		if (bag != null || patterns.matches("gear.bag_search", clean)) {
			List<Gear.Item> items = new ArrayList<>();
			for (Slot s : slots) {
				Gear.Item i = item(s);
				if (i != null) items.add(i);
			}
			int page = bag == null ? 0 : Integer.parseInt(bag.group("page"));
			int of = bag == null ? 0 : Integer.parseInt(bag.group("of"));
			if (gear.page(Gear.ACCESSORIES, page, of, items, now)) changed.add(Gear.ACCESSORIES + "." + page);
			return changed;
		}
		// hotm: the menu scrolls, a perk counts once it was on screen
		String tree = null;
		Map<String, Gear.Perk> shown = new LinkedHashMap<>();
		for (Slot s : slots) {
			if (s.lore().isEmpty()) continue;
			if (patterns.matches("gear.hotm_slot", TextPatterns.clean(s.name()).strip())) {
				for (String line : s.lore()) {
					Matcher t = patterns.match("gear.hotm_tree", TextPatterns.clean(line).strip());
					if (t != null) tree = t.group("tree").strip();
				}
				continue;
			}
			Matcher level = patterns.match("gear.perk_level", TextPatterns.clean(s.lore().getFirst()));
			if (level == null) continue;
			boolean enabled = false;
			boolean owned = false;
			int next = 0;
			boolean upgrade = false;
			for (String line : s.lore()) {
				String l = TextPatterns.clean(line);
				if (upgrade) {
					Matcher m = patterns.match("gear.perk_level", l.strip());
					if (m != null) next = (int) TextPatterns.number(m.group("level"));
					upgrade = false;
				}
				if (patterns.matches("gear.perk_upgrade", l.strip())) {
					upgrade = true;
				} else if (patterns.matches("gear.perk_enabled", l) || patterns.matches("gear.perk_unlocked", l)) {
					owned = true;
					enabled = true;
				} else if (patterns.matches("gear.perk_disabled", l)) {
					owned = true;
				}
			}
			int n = (int) TextPatterns.number(level.group("level"));
			// "Level 51" = maxed, 0
			int max = level.group("max") == null ? 0 : (int) TextPatterns.number(level.group("max"));
			String name = TextPatterns.clean(s.name()).strip();
			// locked shows "Level 1/45" too
			Gear.Perk p = new Gear.Perk(now, owned ? n : 0, max, enabled, owned ? next : 0);
			shown.put(name, p);
			if (gear.perk(name, p)) changed.add(HOTM + "." + name);
		}
		// no tree slot = contents not all in, the flat set still has them
		if (tree != null && !shown.isEmpty() && gear.tree(tree, place == Owned.Place.SHAFT, shown, now)) changed.add(TREES + "." + tree);
		return changed;
	}

	// tab lines legacy, null = no Pet widget
	public Gear.Pet tabPet(List<String> tab, long now) {
		for (int i = 0; i + 1 < tab.size(); i++) {
			if (!patterns.matches("gear.tab_pet", TextPatterns.clean(tab.get(i)).strip())) continue;
			Matcher m = patterns.match("gear.pet_name", TextPatterns.clean(tab.get(i + 1)));
			return m == null ? null : new Gear.Pet(now, m.group("name").strip(), Integer.parseInt(m.group("level")));
		}
		return null;
	}

	// at a block hit. held + armor head to feet, pet from the last tab look (null = none)
	public List<String> blockHit(Gear gear, String place, Slot held, List<Slot> armor, Gear.Pet pet, long now) {
		List<String> changed = new ArrayList<>();
		Gear.Item tool = held == null ? null : item(held);
		// aotv, gauntlet, a wisp: not a drill, the last drill stays
		if (tool != null && drill(held)) {
			String key = place + ".drill";
			if (gear.slot(key, tool, now)) changed.add(key);
		}
		for (int i = 0; i < ARMOR.size() && i < armor.size(); i++) {
			String key = place + "." + ARMOR.get(i);
			if (gear.slot(key, armor.get(i) == null ? null : item(armor.get(i)), now)) changed.add(key);
		}
		if (pet != null && gear.activePet(place, pet.name(), pet.level(), now)) changed.add(place + ".pet");
		return changed;
	}

	// a drill in upgrades.json, or anything w/ drill fuel (divan's has it, log 12-01)
	boolean drill(Slot held) {
		return drills.contains(held.custom().get("id").getAsString()) || held.custom().has("drill_fuel");
	}

	// null = no skyblock id (panes, menu buttons)
	public Gear.Item item(Slot s) {
		if (s.custom() == null || !s.custom().has("id")) return null;
		Integer level = null;
		if (s.custom().has("petInfo")) {
			Matcher m = patterns.match("gear.pet_name", TextPatterns.clean(s.name()));
			if (m != null) level = Integer.parseInt(m.group("level"));
		}
		return new Gear.Item(TextPatterns.clean(s.name()).strip(), Gear.trim(s.custom(), level));
	}
}
