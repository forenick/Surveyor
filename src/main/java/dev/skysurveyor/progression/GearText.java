package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

import com.google.gson.JsonObject;

import dev.skysurveyor.detection.TextPatterns;

public final class GearText {
	private static final Map<Integer, String> EQUIPMENT = Map.of(10, "necklace", 19, "cloak", 28, "belt", 37, "gloves", 11, "helmet", 20,
			"chestplate", 29, "leggings", 38, "boots", 47, "pet");
	private static final Map<Integer, String> LOADOUT_WORN = Map.of(10, "necklace", 19, "cloak", 28, "belt", 37, "gloves", 11, "helmet", 20,
			"chestplate", 29, "leggings", 38, "boots", 21, "pet");
	private static final Map<String, String> LOADOUT_LINES = Map.of("Necklace", "necklace", "Cloak", "cloak", "Belt", "belt", "Gloves/Bracelet",
			"gloves", "Helmet", "helmet", "Chestplate", "chestplate", "Leggings", "leggings", "Boots", "boots", "Pet", "pet");
	public static final List<String> ARMOR = List.of("helmet", "chestplate", "leggings", "boots");
	public static final List<String> EQUIPMENT_SLOTS = List.copyOf(EQUIPMENT.values());
	public static final String MENU = "menu";
	public static final String HOTM = "hotm";
	public static final String TREES = "trees";
	private static final List<String> MENUS = List.of("gear.loadouts_screen", "gear.attributes_screen", "gear.xp_essence_screen",
			"gear.xp_consumables_screen", "gear.equipment_screen", "gear.pets_screen", "gear.bag_screen", "gear.hotm_screen");
	private static final int HELD = 2;

	private static final int RESET_SLOT = 52;
	private static final int HOTM_SLOTS = 54;

	public record Slot(int index, String name, List<String> lore, JsonObject custom) {
	}

	private final TextPatterns patterns;
	private final Set<String> drills = new HashSet<>();
	private final Set<String> deployables = new HashSet<>();

	public GearText(TextPatterns patterns, Upgrades upgrades) {
		this.patterns = patterns;
		for (Upgrades.Upgrade u : upgrades.list()) {
			if (Gear.DEPLOYABLE.equals(u.on().slot())) {
				for (Upgrades.Tier t : u.tiers()) deployables.addAll(t.items());
			}
			if (!"drill".equals(u.on().slot())) continue;
			drills.addAll(u.on().items());
			for (Upgrades.Tier t : u.tiers()) {
				if (u.on().item()) drills.addAll(t.items());
			}
		}
	}

	public List<String> screen(Gear gear, String title, List<Slot> slots, Owned.Place place, String loadout, long now) {
		String menu = menu(title);
		if (menu == null) return List.of();
		String clean = TextPatterns.clean(title);
		if (menu.equals("gear.storage_screen")) return loose(gear, clean.strip(), slots, closes(slots), now);
		if (!closes(slots)) return List.of();
		List<String> changed = new ArrayList<>();
		Matcher m = patterns.match(menu, clean);
		switch (menu) {
			case "gear.loadouts_screen" -> {
				// only page 1 is known to show the worn set
				if (Integer.parseInt(m.group("page")) == 1) loadouts(gear, slots, loadout, now, changed);
			}
			case "gear.attributes_screen" -> attributes(gear, slots, Integer.parseInt(m.group("page")), Integer.parseInt(m.group("of")), now, changed);
			case "gear.xp_essence_screen" -> essence(gear, slots, now, changed);
			case "gear.xp_consumables_screen" -> consumed(gear, slots, now, changed);
			case "gear.equipment_screen" -> {
				for (Slot s : slots) {
					if (s.index() == HELD) changed.addAll(loose(gear, Gear.INVENTORY, List.of(s), false, now));
					String slot = EQUIPMENT.get(s.index());
					if (slot == null) continue;
					String key = MENU + "." + slot;
					if (gear.slot(key, item(s), now)) changed.add(key);
				}
			}
			case "gear.pets_screen" -> {
				int page = page(m, "page", slots);
				if (page == 0) break;
				List<Gear.Item> items = new ArrayList<>();
				for (Slot s : slots) {
					Gear.Item i = item(s);
					if (i != null && i.data().has("petInfo")) items.add(i);
				}
				if (gear.page(Gear.PETS, page, page(m, "of", slots), items, now)) changed.add(Gear.PETS + "." + page);
			}
			case "gear.bag_screen" -> {
				List<Gear.Item> items = new ArrayList<>();
				for (Slot s : slots) {
					Gear.Item i = item(s);
					if (i != null) items.add(i);
				}
				int page = page(m, "page", slots);
				if (gear.page(Gear.ACCESSORIES, page, page(m, "of", slots), items, now)) changed.add(Gear.ACCESSORIES + "." + page);
			}
			case "gear.hotm_screen" -> hotm(gear, slots, place, now, changed);
			default -> throw new IllegalStateException(menu);
		}
		return changed;
	}

	// no page in the title: 1 = everything fits on one page, 0 = a search
	private int page(Matcher title, String group, List<Slot> slots) {
		if (title.group(group) != null) return Integer.parseInt(title.group(group));
		return slots.stream().anyMatch(s -> says(s, "gear.search_off")) ? 1 : 0;
	}

	private boolean says(Slot s, String pattern) {
		return s.lore().stream().anyMatch(l -> patterns.matches(pattern, TextPatterns.clean(l).strip()));
	}

	boolean closes(List<Slot> slots) {
		return slots.stream().anyMatch(s -> patterns.matches("gear.close", TextPatterns.clean(s.name())));
	}

	public String menu(String title) {
		String clean = TextPatterns.clean(title);
		if (patterns.matches("gear.storage_screen", clean.strip())) return "gear.storage_screen";
		for (String key : MENUS) {
			if (patterns.matches(key, clean)) return key;
		}
		return null;
	}

	private void hotm(Gear gear, List<Slot> slots, Owned.Place place, long now, List<String> changed) {
		boolean top = slots.stream().anyMatch(s -> patterns.matches("gear.hotm_top", TextPatterns.clean(s.name()).strip()));
		boolean bottom = slots.stream().anyMatch(s -> patterns.matches("gear.hotm_bottom", TextPatterns.clean(s.name()).strip()));
		String tree = null;
		Map<String, Gear.Perk> shown = new LinkedHashMap<>();
		Map<String, Gear.Perk> singles = new LinkedHashMap<>();
		Map<String, Long> free = Map.of();
		Map<String, Long> refund = null;
		for (Slot s : slots) {
			if (s.lore().isEmpty()) continue;
			String name = TextPatterns.clean(s.name()).strip();
			if (patterns.matches("gear.hotm_tier", name)) continue;
			if (patterns.matches("gear.hotm_slot", name)) {
				tree = tree(patterns, s.lore());
				continue;
			}
			if (patterns.matches("gear.hotm_screen", name)) {
				free = counts(s, "gear.hotm_powder");
				continue;
			}
			if (patterns.matches("gear.hotm_reset", name)) {
				refund = counts(s, "gear.hotm_refund");
				if (refund.isEmpty()) refund = null;
				continue;
			}
			Gear.Perk p = perk(s, name, now);
			if (p == null) continue;
			if (single(name)) {
				singles.put(name, p);
				continue;
			}
			shown.put(name, p);
			if (gear.perk(name, p)) changed.add(HOTM + "." + name);
		}
		if (hotmTiers(gear, slots, now)) changed.add(HOTM);
		if (tree == null || shown.isEmpty()) return;
		if (cleared(slots) && locked(shown) && locked(singles)) refund = Map.of();
		GearTrees.Bar bar = refund == null || !free.containsKey(HotmTree.TOKEN) ? null : new GearTrees.Bar(now, free, refund);
		if (gear.tree(tree, place == Owned.Place.SHAFT, shown, singles, bar, top, bottom, now)) changed.add(TREES + "." + tree);
	}

	private boolean hotmTiers(Gear gear, List<Slot> slots, long now) {
		int unlocked = 0;
		int locked = 0;
		for (Slot s : slots) {
			Matcher tier = s.lore().isEmpty() ? null : patterns.match("gear.hotm_tier", TextPatterns.clean(s.name()).strip());
			if (tier == null) continue;
			int n = (int) TextPatterns.number(tier.group("tier"));
			// the text on a locked tier is unconfirmed, so anything not UNLOCKED counts as locked
			if (says(s, "gear.perk_unlocked")) unlocked = Math.max(unlocked, n);
			else locked = locked == 0 ? n : Math.min(locked, n);
		}
		return (unlocked > 0 || locked > 0) && gear.hotm(unlocked, locked, now);
	}

	// a cleared tree has a blank pane instead of the reset button, a menu that is still loading has empty slots
	private static boolean cleared(List<Slot> slots) {
		return slots.size() == HOTM_SLOTS
				&& slots.stream().anyMatch(s -> s.index() == RESET_SLOT && s.lore().isEmpty() && TextPatterns.clean(s.name()).isBlank());
	}

	private static boolean locked(Map<String, Gear.Perk> perks) {
		return perks.entrySet().stream().allMatch(e -> e.getValue().bought() == 0 || core(e.getKey()));
	}

	private static boolean core(String name) {
		HotmTree.Perk known = HotmTree.defaults().perk(name);
		return known != null && known.kind() == HotmTree.Kind.CORE;
	}

	private static boolean single(String name) {
		HotmTree.Perk known = HotmTree.defaults().perk(name);
		return known != null && known.max() == 1;
	}

	Gear.Perk perk(Slot s, String name, long now) {
		if (single(name)) {
			boolean on = says(s, "gear.perk_enabled") || says(s, "gear.perk_unlocked") || says(s, "gear.perk_selected");
			// how an ability looks that is unlocked but not selected is unconfirmed, so only its cost says it's locked
			return new Gear.Perk(now, says(s, "gear.perk_cost") ? 0 : 1, 1, on, 0);
		}
		Matcher level = s.lore().isEmpty() ? null : patterns.match("gear.perk_level", TextPatterns.clean(s.lore().getFirst()));
		if (level == null) return null;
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
		int max = level.group("max") == null ? 0 : (int) TextPatterns.number(level.group("max"));
		// a locked perk shows Level 1 too
		return new Gear.Perk(now, owned ? n : 0, max, enabled, owned ? next : 0);
	}

	static String tree(TextPatterns patterns, List<String> lore) {
		for (String line : lore) {
			Matcher m = patterns.match("gear.hotm_tree", TextPatterns.clean(line).strip());
			if (m != null) return m.group("tree").strip();
		}
		return null;
	}

	private Map<String, Long> counts(Slot s, String pattern) {
		Map<String, Long> out = new LinkedHashMap<>();
		for (String line : s.lore()) {
			Matcher m = patterns.match(pattern, TextPatterns.clean(line).strip());
			if (m != null) out.put(m.group("kind").toLowerCase(Locale.ROOT), TextPatterns.number(m.group("count")));
		}
		return out;
	}

	// the menu can show the next loadout before its chat line is in, so a set is only kept when the lore names the
	// same pieces
	private void loadouts(Gear gear, List<Slot> slots, String loadout, long now, List<String> changed) {
		Map<String, Gear.Item> worn = new LinkedHashMap<>();
		for (Slot s : slots) {
			String slot = LOADOUT_WORN.get(s.index());
			if (slot == null) continue;
			String key = MENU + "." + slot;
			Gear.Item i = item(s);
			worn.put(slot, i);
			if (gear.slot(key, i, now)) changed.add(key);
		}
		gear.loadoutsRead(now);
		if (loadout == null) return;
		for (Slot s : slots) {
			if (!loadout.equals(plain(s.name()))) continue;
			Map<String, String> lines = new LinkedHashMap<>();
			String tree = null;
			for (String line : s.lore()) {
				Matcher m = patterns.match("gear.loadout_line", plain(line));
				if (m == null) continue;
				String name = m.group("name").strip();
				if (m.group("slot").equals("HOTM")) tree = name.equals("None") ? null : name;
				else lines.put(LOADOUT_LINES.get(m.group("slot")), name.equals("None") ? null : name);
			}
			if (!lines.containsKey("helmet")) return;
			Map<String, Gear.Item> set = new LinkedHashMap<>();
			for (Map.Entry<String, Gear.Item> e : worn.entrySet()) {
				String want = lines.get(e.getKey());
				String have = e.getValue() == null ? null : plain(e.getValue().name());
				boolean same = java.util.Objects.equals(want, have);
				// Autopet swaps the pet, the rest of the set still counts
				if (e.getKey().equals("pet")) {
					if (same) set.put("pet", e.getValue());
					continue;
				}
				if (!same) return;
				set.put(e.getKey(), e.getValue());
			}
			if (gear.loadout(loadout, set, tree, now)) changed.add(Gear.LOADOUT + "." + loadout);
			return;
		}
	}

	private void attributes(Gear gear, List<Slot> slots, int page, int of, long now, List<String> changed) {
		for (Slot s : slots) {
			String shard = null;
			int level = 0;
			for (String line : s.lore()) {
				String l = TextPatterns.clean(line).strip();
				Matcher src = patterns.match("gear.attribute_source", l);
				if (src != null) shard = src.group("shard").strip();
				Matcher lvl = patterns.match("gear.attribute_level", l);
				if (lvl != null) level = Integer.parseInt(lvl.group("level"));
			}
			if (shard != null && gear.attribute(shard, level, now)) changed.add(Gear.ATTRIBUTES + "." + shard);
		}
		if (gear.page(Gear.ATTRIBUTES, page, of, List.of(), now)) changed.add(Gear.ATTRIBUTES + "." + page);
	}

	private void essence(Gear gear, List<Slot> slots, long now, List<String> changed) {
		for (Slot s : slots) {
			if (!patterns.matches("gear.xp_shop", TextPatterns.clean(s.name()).strip())) continue;
			for (String line : s.lore()) {
				Matcher m = patterns.match("gear.xp_perk", TextPatterns.clean(line).strip());
				if (m == null) continue;
				String perk = m.group("perk").strip();
				if (gear.essence(perk, Integer.parseInt(m.group("level")), now)) changed.add("essence." + perk);
			}
		}
		if (gear.page(Gear.LEVELS, Gear.LEVELS_ESSENCE, 2, List.of(), now)) changed.add(Gear.LEVELS + "." + Gear.LEVELS_ESSENCE);
	}

	private void consumed(Gear gear, List<Slot> slots, long now, List<String> changed) {
		for (Slot s : slots) {
			if (s.custom() == null || !s.custom().has("id")) continue;
			int each = 0;
			int have = -1;
			for (String line : s.lore()) {
				String l = TextPatterns.clean(line).strip();
				Matcher e = patterns.match("gear.xp_each", l);
				if (e != null) each = Integer.parseInt(e.group("xp"));
				Matcher h = patterns.match("gear.xp_have", l);
				if (h != null) have = Integer.parseInt(h.group("have").replace(",", ""));
			}
			if (each <= 0 || have < 0) continue;
			String id = s.custom().get("id").getAsString();
			if (gear.consumed(id, have / each, now)) changed.add("consumed." + id);
		}
		int page = consumablesPage(patterns, slots.stream().map(Slot::name).toList());
		if (page == 0) return;
		if (gear.page(Gear.CONSUMABLES, page, 2, List.of(), now)) changed.add(Gear.CONSUMABLES + "." + page);
		long whole = gear.wholeAt(Gear.CONSUMABLES, now);
		if (whole > 0 && gear.page(Gear.LEVELS, Gear.LEVELS_CONSUMED, 2, List.of(), whole)) {
			changed.add(Gear.LEVELS + "." + Gear.LEVELS_CONSUMED);
		}
	}

	// the title has no page number and Next Page is gone for a moment while the page turns, so 0 = can't tell
	static int consumablesPage(TextPatterns patterns, List<String> names) {
		if (names.stream().anyMatch(n -> patterns.matches("gear.previous_page", TextPatterns.clean(n).strip()))) return 2;
		return names.stream().anyMatch(n -> patterns.matches("gear.next_page", TextPatterns.clean(n).strip())) ? 1 : 0;
	}

	public List<String> inventory(Gear gear, List<Slot> slots, long now) {
		List<String> changed = loose(gear, Gear.INVENTORY, slots, true, now);
		if (gear.slot(Gear.INVENTORY, null, now)) changed.add(Gear.INVENTORY);
		return changed;
	}

	private List<String> loose(Gear gear, String where, List<Slot> slots, boolean prune, long now) {
		Map<String, Gear.Item> drillsShown = new LinkedHashMap<>();
		Map<String, Gear.Item> deployablesShown = new LinkedHashMap<>();
		for (Slot s : slots) {
			if (s.custom() == null || !s.custom().has("id")) continue;
			boolean deployable = deployables.contains(s.custom().get("id").getAsString());
			if (!deployable && !drill(s)) continue;
			Gear.Item i = item(s);
			(deployable ? deployablesShown : drillsShown).put(i.data().has("uuid") ? i.data().get("uuid").getAsString() : i.id(), i);
		}
		List<String> changed = new ArrayList<>(gear.loose(Gear.DRILL, where, drillsShown, prune, now));
		changed.addAll(gear.loose(Gear.DEPLOYABLE, where, deployablesShown, prune, now));
		return changed;
	}

	public String equipped(String legacy) {
		Matcher m = patterns.match("gear.loadout_equipped", TextPatterns.clean(legacy).strip());
		return m == null ? null : m.group("name");
	}

	static String plain(String legacy) {
		return TextPatterns.clean(legacy).replaceAll("[\\ue000-\\uf8ff]", "").replaceAll("\\s+", " ").strip();
	}

	public Gear.Pet tabPet(List<String> tab, long now) {
		for (int i = 0; i + 1 < tab.size(); i++) {
			if (!patterns.matches("gear.tab_pet", TextPatterns.clean(tab.get(i)).strip())) continue;
			Matcher m = patterns.match("gear.pet_name", TextPatterns.clean(tab.get(i + 1)));
			return m == null ? null : new Gear.Pet(now, m.group("name").strip(), Integer.parseInt(m.group("level")));
		}
		return null;
	}

	public List<String> blockHit(Gear gear, String place, Slot held, List<Slot> armor, Gear.Pet pet, String loadout, long now) {
		List<String> changed = new ArrayList<>();
		if (loadout != null && gear.loadoutAt(place, loadout, now)) changed.add(place + "." + Gear.LOADOUT);
		Gear.Item tool = held == null ? null : item(held);
		if (tool != null && drill(held)) {
			String key = place + ".drill";
			if (gear.slot(key, tool, now)) changed.add(key);
		}
		for (int i = 0; i < ARMOR.size() && i < armor.size(); i++) {
			String key = place + "." + ARMOR.get(i);
			if (gear.slot(key, gear.full(key, armor.get(i) == null ? null : item(armor.get(i)), now), now)) changed.add(key);
		}
		if (pet != null && gear.activePet(place, pet.name(), pet.level(), now)) changed.add(place + ".pet");
		return changed;
	}

	boolean drill(Slot held) {
		return drills.contains(held.custom().get("id").getAsString()) || held.custom().has("drill_fuel");
	}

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
