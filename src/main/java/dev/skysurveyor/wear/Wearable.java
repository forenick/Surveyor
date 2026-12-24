package dev.skysurveyor.wear;

import java.util.Arrays;
import java.util.List;

// the id is what config.json has and what the shape and its pictures are called, so it can't change
// gem = comes in every gem colour, one picture each
public enum Wearable {
	GEM_CROWN(Slot.HAT, "gemcrown", "Gem Crown", true),
	ICE_CROWN(Slot.HAT, "icecrown", "Ice Crown", false),
	CANDLE_CROWN(Slot.HAT, "candelabra", "Candle Crown", false),
	TWELVE_GEM_HALO(Slot.HAT, "gemhalo", "Twelve Gem Halo", false),
	BACKSEAT_MINER(Slot.HAT, "driverrat", "Backseat Miner", false),
	BRAIN_FREEZE(Slot.HAT, "frozenhead", "Brain Freeze", false),
	SPLITTING_HEADACHE(Slot.HAT, "pickhead", "Splitting Headache", false),
	LITTLEFOOTS_COUSIN(Slot.HAT, "rexhat", "Littlefoot's Cousin", false),
	GEOMANCER_HAT(Slot.HAT, "geowizard", "Geomancer Hat", false),
	DWARVEN_HERITAGE(Slot.HAT, "dwarfbeard", "Dwarven Heritage", false),
	CRYSTAL_HORNS(Slot.HAT, "crystalhorns", "Crystal Horns", true),
	LAKE_DIVER(Slot.HAT, "diver", "Lake Diver", false),
	FROST_ANTLERS(Slot.HAT, "iceantlers", "Frost Antlers", false),
	SMELTER_GOGGLES(Slot.HAT, "goggles", "Smelter Goggles", false),
	TUNNEL_USHANKA(Slot.HAT, "ushanka", "Tunnel Ushanka", false),
	PROPELLER_CAP(Slot.HAT, "propeller", "Propeller Cap", false),
	SHAFT_SANTA(Slot.HAT, "santalantern", "Shaft Santa", false),
	CRYSTAL_WINGS(Slot.BACK, "gemwings", "Crystal Wings", true),
	ICICLE_WINGS(Slot.BACK, "icewings", "Icicle Wings", false),
	PROSPECTOR_PACK(Slot.BACK, "prospectorpack", "Prospector Pack", false),
	SOMEONES_HOME(Slot.BACK, "minedoor", "Someone's Home", false),
	CANARY_CAGE(Slot.BACK, "canarycage", "Canary Cage", false),
	SPLIT_GEODE(Slot.BACK, "geode", "Split Geode", true),
	PICKAXE_WINGS(Slot.BACK, "pickwings", "Pickaxe Wings", false),
	GEM_THRUSTER(Slot.BACK, "jetpack", "Gem Thruster", true),
	FOSSIL_TAIL(Slot.BACK, "bonetail", "Fossil Tail", false),
	LONG_SCARF(Slot.BACK, "longscarf", "Long Scarf", false),
	LANTERN_POLE(Slot.BACK, "lanternpole", "Lantern Pole", false),
	LONG_VIEW(Slot.BACK, "bigscope", "Long View", false),
	SHORT_FUSE(Slot.BACK, "dynamite", "Short Fuse", false),
	THEO(Slot.PET, "theo", "Theo", false),
	LIL_LAPIS_CORPSE(Slot.PET, "corpse_lapis", "Lil Lapis Corpse", false),
	LIL_UMBER_CORPSE(Slot.PET, "corpse_umber", "Lil Umber Corpse", false),
	LIL_TUNGSTEN_CORPSE(Slot.PET, "corpse_tungsten", "Lil Tungsten Corpse", false),
	LIL_VANGUARD_CORPSE(Slot.PET, "corpse_vanguard", "Lil Vanguard Corpse", false),
	MOLE(Slot.PET, "mole", "Mole", false),
	CANARY(Slot.PET, "canary", "Canary", false),
	CINDER(Slot.PET, "cinder", "Cinder", false),
	LANTERN_BAT(Slot.PET, "lanternbat", "Lantern Bat", false),
	SHAFT_RAT(Slot.PET, "shaftrat", "Shaft Rat", false),
	ICE_WHELP(Slot.PET, "icewhelp", "Ice Whelp", false),
	BONE_SPINE(Slot.PET, "bonespine", "Bone Spine", false),
	LIL_MAMMOTH(Slot.PET, "mammoth", "Lil Mammoth", false),
	PET_ROCK(Slot.PET, "petrock", "Pet Rock", false),
	PENGUIN(Slot.PET, "penguin", "Penguin", false),
	SHAFT_CAT(Slot.PET, "shaftcat", "Shaft Cat", false),
	NIGHT_OWL(Slot.PET, "snowowl", "Night Owl", false),
	SNOW_PAL(Slot.PET, "snowpal", "Snow Pal", false),
	HOG_ROUGH(Slot.PET, "hog1", "Rough Gemhog", true),
	HOG_FLAWED(Slot.PET, "hog2", "Flawed Gemhog", true),
	HOG_FINE(Slot.PET, "hog3", "Fine Gemhog", true),
	HOG_FLAWLESS(Slot.PET, "gemhog", "Flawless Gemhog", true),
	HOG_PERFECT(Slot.PET, "hog5", "Perfect Gemhog", true),
	GEM_SATELLITES(Slot.AROUND, "satellites", "Gem Satellites", true),
	ARMILLARY(Slot.AROUND, "armillary", "Armillary", false),
	KEY_RING(Slot.AROUND, "keyring", "Key Ring", false),
	THREE_LANTERNS(Slot.AROUND, "lanterns", "Three Lanterns", false),
	RESTLESS_TOOLS(Slot.AROUND, "toolring", "Restless Tools", false),
	COMPASS_ROSE(Slot.GROUND, "compassrose", "Compass Rose", false),
	GEM_GARDEN(Slot.GROUND, "gemgarden", "Gem Garden", true);

	public static final String NONE = "none";

	public final Slot slot;
	public final String id;
	public final String text;
	final boolean gem;

	Wearable(Slot slot, String id, String text, boolean gem) {
		this.slot = slot;
		this.id = id;
		this.text = text;
		this.gem = gem;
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
