package dev.skysurveyor.wear;

import java.util.Arrays;
import java.util.List;

import dev.skysurveyor.cosmetics.Rarity;

// the id is what config.json has and what the shape and its pictures are called, so it can't change
// gem = comes in every gem colour, one picture each
// every rarity and milestone is unconfirmed. no milestone = free for everyone
public enum Wearable {
	PROPELLER_CAP(Slot.HAT, "propeller", "Propeller Cap", false, Rarity.COMMON, ""),
	TUNNEL_USHANKA(Slot.HAT, "ushanka", "Tunnel Ushanka", false, Rarity.COMMON, "100 mineshafts"),
	SHAFT_SANTA(Slot.HAT, "santalantern", "Shaft Santa", false, Rarity.COMMON, "A mineshaft in December"),
	LAKE_DIVER(Slot.HAT, "diver", "Lake Diver", false, Rarity.UNCOMMON, "250 Lapis corpses"),
	SMELTER_GOGGLES(Slot.HAT, "goggles", "Smelter Goggles", false, Rarity.UNCOMMON, "HOTM 5"),
	CRYSTAL_HORNS(Slot.HAT, "crystalhorns", "Crystal Horns", true, Rarity.RARE, "250 million Gemstone collection"),
	BACKSEAT_MINER(Slot.HAT, "driverrat", "Backseat Miner", false, Rarity.RARE, "500 mineshafts"),
	DWARVEN_HERITAGE(Slot.HAT, "dwarfbeard", "Dwarven Heritage", false, Rarity.RARE, "1,000 commissions"),
	FROST_ANTLERS(Slot.HAT, "iceantlers", "Frost Antlers", false, Rarity.EPIC, "1,000 mineshafts"),
	SPLITTING_HEADACHE(Slot.HAT, "pickhead", "Splitting Headache", false, Rarity.EPIC, "2,500 commissions"),
	LITTLEFOOTS_COUSIN(Slot.HAT, "rexhat", "Littlefoot's Cousin", false, Rarity.EPIC, "All 8 fossils donated"),
	GEOMANCER_HAT(Slot.HAT, "geowizard", "Geomancer Hat", false, Rarity.EPIC, "HOTM 10"),
	GEM_CROWN(Slot.HAT, "gemcrown", "Gem Crown", true, Rarity.EPIC, "1 billion Gemstone collection"),
	BRAIN_FREEZE(Slot.HAT, "frozenhead", "Brain Freeze", false, Rarity.EPIC, "50 Vanguard corpses"),
	ICE_CROWN(Slot.HAT, "icecrown", "Ice Crown", false, Rarity.LEGENDARY, "2,500 mineshafts"),
	CANDLE_CROWN(Slot.HAT, "candelabra", "Candle Crown", false, Rarity.LEGENDARY, "A mineshaft on 100 different days"),
	TWELVE_GEM_HALO(Slot.HAT, "gemhalo", "Twelve Gem Halo", false, Rarity.LEGENDARY, "2.5 billion Gemstone collection"),
	LONG_SCARF(Slot.BACK, "longscarf", "Long Scarf", false, Rarity.COMMON, ""),
	SHORT_FUSE(Slot.BACK, "dynamite", "Short Fuse", false, Rarity.COMMON, "100 commissions"),
	PROSPECTOR_PACK(Slot.BACK, "prospectorpack", "Prospector Pack", false, Rarity.UNCOMMON, "250 mineshafts"),
	SPLIT_GEODE(Slot.BACK, "geode", "Split Geode", true, Rarity.UNCOMMON, "100 million Gemstone collection"),
	LANTERN_POLE(Slot.BACK, "lanternpole", "Lantern Pole", false, Rarity.UNCOMMON, "A mineshaft on 30 different days"),
	SOMEONES_HOME(Slot.BACK, "minedoor", "Someone's Home", false, Rarity.RARE, "500 corpses"),
	FOSSIL_TAIL(Slot.BACK, "bonetail", "Fossil Tail", false, Rarity.RARE, "4 fossils donated"),
	LONG_VIEW(Slot.BACK, "bigscope", "Long View", false, Rarity.RARE, "SkyBlock level 300"),
	CANARY_CAGE(Slot.BACK, "canarycage", "Canary Cage", false, Rarity.EPIC, "Mining 60"),
	CRYSTAL_WINGS(Slot.BACK, "gemwings", "Crystal Wings", true, Rarity.EPIC, "500 million Gemstone collection"),
	GEM_THRUSTER(Slot.BACK, "jetpack", "Gem Thruster", true, Rarity.EPIC, "1,500 mineshafts"),
	PICKAXE_WINGS(Slot.BACK, "pickwings", "Pickaxe Wings", false, Rarity.LEGENDARY, "5,000 commissions"),
	ICICLE_WINGS(Slot.BACK, "icewings", "Icicle Wings", false, Rarity.LEGENDARY, "100 Vanguard corpses"),
	PET_ROCK(Slot.PET, "petrock", "Pet Rock", false, Rarity.COMMON, ""),
	THEO(Slot.PET, "theo", "Theo", false, Rarity.COMMON, ""),
	HOG_ROUGH(Slot.PET, "hog1", "Rough Gemhog", true, Rarity.COMMON, "10 million Gemstone collection"),
	SNOW_PAL(Slot.PET, "snowpal", "Snow Pal", false, Rarity.COMMON, "A mineshaft in December"),
	HOG_FLAWED(Slot.PET, "hog2", "Flawed Gemhog", true, Rarity.UNCOMMON, "50 million Gemstone collection"),
	CANARY(Slot.PET, "canary", "Canary", false, Rarity.UNCOMMON, "Mining 50"),
	LIL_UMBER_CORPSE(Slot.PET, "corpse_umber", "Lil Umber Corpse", false, Rarity.UNCOMMON, "100 Umber corpses"),
	LIL_TUNGSTEN_CORPSE(Slot.PET, "corpse_tungsten", "Lil Tungsten Corpse", false, Rarity.UNCOMMON, "100 Tungsten corpses"),
	BONE_SPINE(Slot.PET, "bonespine", "Bone Spine", false, Rarity.UNCOMMON, "Spine Fossil donated"),
	LIL_MAMMOTH(Slot.PET, "mammoth", "Lil Mammoth", false, Rarity.UNCOMMON, "Tusk Fossil donated"),
	MOLE(Slot.PET, "mole", "Mole", false, Rarity.RARE, "HOTM 7"),
	HOG_FINE(Slot.PET, "hog3", "Fine Gemhog", true, Rarity.RARE, "250 million Gemstone collection"),
	LIL_VANGUARD_CORPSE(Slot.PET, "corpse_vanguard", "Lil Vanguard Corpse", false, Rarity.RARE, "20 Vanguard corpses"),
	PENGUIN(Slot.PET, "penguin", "Penguin", false, Rarity.RARE, "500 Lapis corpses"),
	LIL_LAPIS_CORPSE(Slot.PET, "corpse_lapis", "Lil Lapis Corpse", false, Rarity.EPIC, "1,000 Lapis corpses"),
	SHAFT_RAT(Slot.PET, "shaftrat", "Shaft Rat", false, Rarity.EPIC, "1,000 mineshafts"),
	LANTERN_BAT(Slot.PET, "lanternbat", "Lantern Bat", false, Rarity.EPIC, "A mineshaft on 60 different days"),
	HOG_FLAWLESS(Slot.PET, "gemhog", "Flawless Gemhog", true, Rarity.EPIC, "1 billion Gemstone collection"),
	SHAFT_CAT(Slot.PET, "shaftcat", "Shaft Cat", false, Rarity.LEGENDARY, "2,500 mineshafts"),
	NIGHT_OWL(Slot.PET, "snowowl", "Night Owl", false, Rarity.LEGENDARY, "A mineshaft on 200 different days"),
	HOG_PERFECT(Slot.PET, "hog5", "Perfect Gemhog", true, Rarity.LEGENDARY, "2.5 billion Gemstone collection"),
	CINDER(Slot.PET, "cinder", "Cinder", false, Rarity.LEGENDARY, "5,000 corpses"),
	ICE_WHELP(Slot.PET, "icewhelp", "Ice Whelp", false, Rarity.MYTHIC, "5,000 mineshafts"),
	THREE_LANTERNS(Slot.AROUND, "lanterns", "Three Lanterns", false, Rarity.RARE, "A mineshaft on 40 different days"),
	KEY_RING(Slot.AROUND, "keyring", "Key Ring", false, Rarity.EPIC, "500 corpses opened with a key"),
	GEM_SATELLITES(Slot.AROUND, "satellites", "Gem Satellites", true, Rarity.EPIC, "750 million Gemstone collection"),
	ARMILLARY(Slot.AROUND, "armillary", "Armillary", false, Rarity.LEGENDARY, "SkyBlock level 400"),
	RESTLESS_TOOLS(Slot.AROUND, "toolring", "Restless Tools", false, Rarity.MYTHIC, "10,000 commissions"),
	COMPASS_ROSE(Slot.GROUND, "compassrose", "Compass Rose", false, Rarity.EPIC, "2,500 corpses"),
	GEM_GARDEN(Slot.GROUND, "gemgarden", "Gem Garden", true, Rarity.LEGENDARY, "1.5 billion Gemstone collection");

	public static final String NONE = "none";

	public final Slot slot;
	public final String id;
	public final String text;
	public final boolean gem;
	public final Rarity rarity;
	public final String milestone;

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
