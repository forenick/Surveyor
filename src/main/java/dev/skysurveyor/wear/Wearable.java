package dev.skysurveyor.wear;

import java.util.Arrays;
import java.util.List;

import dev.skysurveyor.cosmetics.Rarity;

// the id is what config.json has and what the shape and its pictures are called, so it can't change
// gem = comes in every gem colour, one picture each
// every rarity is unconfirmed: many of these milestones have no known pace
// without a rarity and milestone it is coming soon, nobody can wear it yet
public enum Wearable {
	PROPELLER_CAP(Slot.HAT, "propeller", "Propeller Cap", false, Rarity.COMMON, "25 mineshafts"),
	TUNNEL_USHANKA(Slot.HAT, "ushanka", "Tunnel Ushanka", false, Rarity.EPIC, "1,000 mineshafts"),
	SHAFT_SANTA(Slot.HAT, "santalantern", "Shaft Santa", false, Rarity.COMMON, "Free for everyone in December"),
	LAKE_DIVER(Slot.HAT, "diver", "Lake Diver", false),
	SMELTER_GOGGLES(Slot.HAT, "goggles", "Smelter Goggles", false),
	CRYSTAL_HORNS(Slot.HAT, "crystalhorns", "Crystal Horns", true, Rarity.LEGENDARY, "2 billion Gemstone collection"),
	BACKSEAT_MINER(Slot.HAT, "driverrat", "Backseat Miner", false),
	DWARVEN_HERITAGE(Slot.HAT, "dwarfbeard", "Dwarven Heritage", false, Rarity.LEGENDARY, "200 million Mithril collection"),
	FROST_ANTLERS(Slot.HAT, "iceantlers", "Frost Antlers", false, Rarity.EPIC, "A mineshaft on 50 different winter days"),
	SPLITTING_HEADACHE(Slot.HAT, "pickhead", "Splitting Headache", false, Rarity.LEGENDARY, "500 million Hard Stone collection"),
	LITTLEFOOTS_COUSIN(Slot.HAT, "rexhat", "Littlefoot's Cousin", false, Rarity.EPIC, "Hold 350k Fossil Essence"),
	GEOMANCER_HAT(Slot.HAT, "geowizard", "Geomancer Hat", false),
	GEM_CROWN(Slot.HAT, "gemcrown", "Gem Crown", true, Rarity.SPECIAL, "Top 1 Gemstone collection of Surveyor players"),
	BRAIN_FREEZE(Slot.HAT, "frozenhead", "Brain Freeze", false, Rarity.MYTHIC, "Top 5 Glacite collection of Surveyor players"),
	ICE_CROWN(Slot.HAT, "icecrown", "Ice Crown", false, Rarity.MYTHIC, "Top 5 Glacite Powder of Surveyor players"),
	CANDLE_CROWN(Slot.HAT, "candelabra", "Candle Crown", false, Rarity.MYTHIC, "Top 5 mineshafts of Surveyor players"),
	TWELVE_GEM_HALO(Slot.HAT, "gemhalo", "Twelve Gem Halo", false, Rarity.MYTHIC, "Top 5 Gemstone collection of Surveyor players"),
	LONG_SCARF(Slot.BACK, "longscarf", "Long Scarf", false),
	SHORT_FUSE(Slot.BACK, "dynamite", "Short Fuse", false),
	PROSPECTOR_PACK(Slot.BACK, "prospectorpack", "Prospector Pack", false),
	SPLIT_GEODE(Slot.BACK, "geode", "Split Geode", true),
	LANTERN_POLE(Slot.BACK, "lanternpole", "Lantern Pole", false, Rarity.LEGENDARY, "2,500 mineshafts"),
	SOMEONES_HOME(Slot.BACK, "minedoor", "Someone's Home", false),
	FOSSIL_TAIL(Slot.BACK, "bonetail", "Fossil Tail", false, Rarity.RARE, "Hold 200k Fossil Essence"),
	LONG_VIEW(Slot.BACK, "bigscope", "Long View", false),
	CANARY_CAGE(Slot.BACK, "canarycage", "Canary Cage", false),
	CRYSTAL_WINGS(Slot.BACK, "gemwings", "Crystal Wings", true, Rarity.MYTHIC, "5.55555555 billion Gemstone collection"),
	GEM_THRUSTER(Slot.BACK, "jetpack", "Gem Thruster", true, Rarity.SPECIAL, "Find a security risk in Surveyor"),
	PICKAXE_WINGS(Slot.BACK, "pickwings", "Pickaxe Wings", false, Rarity.MYTHIC, "10,000 mineshafts"),
	ICICLE_WINGS(Slot.BACK, "icewings", "Icicle Wings", false, Rarity.LEGENDARY, "150 million Glacite collection"),
	PET_ROCK(Slot.PET, "petrock", "Pet Rock", false, Rarity.LEGENDARY, "250 million Cobblestone collection"),
	THEO(Slot.PET, "theo", "Theo", false, Rarity.SPECIAL, "Only for the Surveyor team and contributors"),
	HOG_ROUGH(Slot.PET, "hog1", "Rough Gemhog", true),
	SNOW_PAL(Slot.PET, "snowpal", "Snow Pal", false, Rarity.EPIC, "A mineshaft on 25 different days in December"),
	HOG_FLAWED(Slot.PET, "hog2", "Flawed Gemhog", true),
	CANARY(Slot.PET, "canary", "Canary", false, Rarity.EPIC, "A mineshaft 30 days in a row"),
	LIL_UMBER_CORPSE(Slot.PET, "corpse_umber", "Lil Umber Corpse", false, Rarity.EPIC, "1,000 Umber corpses"),
	LIL_TUNGSTEN_CORPSE(Slot.PET, "corpse_tungsten", "Lil Tungsten Corpse", false, Rarity.EPIC, "1,000 Tungsten corpses"),
	BONE_SPINE(Slot.PET, "bonespine", "Bone Spine", false, Rarity.LEGENDARY, "Hold 500k Fossil Essence"),
	LIL_MAMMOTH(Slot.PET, "mammoth", "Lil Mammoth", false, Rarity.LEGENDARY, "50 Legendary Mammoth pets in your pets menu"),
	MOLE(Slot.PET, "mole", "Mole", false),
	HOG_FINE(Slot.PET, "hog3", "Fine Gemhog", true),
	LIL_VANGUARD_CORPSE(Slot.PET, "corpse_vanguard", "Lil Vanguard Corpse", false, Rarity.MYTHIC, "500 Vanguard corpses"),
	PENGUIN(Slot.PET, "penguin", "Penguin", false, Rarity.LEGENDARY, "50 Legendary Penguin pets in your pets menu"),
	LIL_LAPIS_CORPSE(Slot.PET, "corpse_lapis", "Lil Lapis Corpse", false, Rarity.LEGENDARY, "5,000 Lapis corpses"),
	SHAFT_RAT(Slot.PET, "shaftrat", "Shaft Rat", false),
	LANTERN_BAT(Slot.PET, "lanternbat", "Lantern Bat", false),
	HOG_FLAWLESS(Slot.PET, "gemhog", "Flawless Gemhog", true),
	SHAFT_CAT(Slot.PET, "shaftcat", "Shaft Cat", false, Rarity.LEGENDARY, "3,067 Lapis corpses"),
	NIGHT_OWL(Slot.PET, "snowowl", "Night Owl", false, Rarity.EPIC, "8 hours of active shafting"),
	HOG_PERFECT(Slot.PET, "hog5", "Perfect Gemhog", true),
	CINDER(Slot.PET, "cinder", "Cinder", false, Rarity.EPIC, "1,000 Umber corpses"),
	ICE_WHELP(Slot.PET, "icewhelp", "Ice Whelp", false, Rarity.MYTHIC, "100 million Glacite Powder"),
	THREE_LANTERNS(Slot.AROUND, "lanterns", "Three Lanterns", false, Rarity.MYTHIC, "5,000 mineshafts"),
	KEY_RING(Slot.AROUND, "keyring", "Key Ring", false, Rarity.EPIC, "1,234 corpses opened with a key"),
	GEM_SATELLITES(Slot.AROUND, "satellites", "Gem Satellites", true),
	ARMILLARY(Slot.AROUND, "armillary", "Armillary", false, Rarity.SPECIAL, "Only for the owner of Surveyor"),
	RESTLESS_TOOLS(Slot.AROUND, "toolring", "Restless Tools", false),
	COMPASS_ROSE(Slot.GROUND, "compassrose", "Compass Rose", false, Rarity.SPECIAL, "Report a bug or idea that ends up in Surveyor"),
	GEM_GARDEN(Slot.GROUND, "gemgarden", "Gem Garden", true);

	public static final String NONE = "none";

	public final Slot slot;
	public final String id;
	public final String text;
	public final boolean gem;
	public final Rarity rarity;
	public final String milestone;

	Wearable(Slot slot, String id, String text, boolean gem) {
		this(slot, id, text, gem, Rarity.SOON, "");
	}

	Wearable(Slot slot, String id, String text, boolean gem, Rarity rarity, String milestone) {
		this.slot = slot;
		this.id = id;
		this.text = text;
		this.gem = gem;
		this.rarity = rarity;
		this.milestone = milestone;
	}

	public static List<Wearable> in(Slot slot) {
		return Arrays.stream(values()).filter(w -> w.slot == slot).toList();
	}

	// null for none and for one of a newer version
	static Wearable of(Slot slot, String id) {
		return Arrays.stream(values()).filter(w -> w.slot == slot && w.id.equals(id)).findFirst().orElse(null);
	}

	String picture(Gem colour) {
		return gem ? id + "_" + colour.id() : id;
	}
}
