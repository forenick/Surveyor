package dev.skysurveyor.cosmetics;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.cosmetics.art.Drawing;

// the saved name and the id are the server's, a renamed one takes the plate away from everyone who has it
// its picture in chat and the tab list is the font skysurveyor:plate/<id>
public enum Plate {
	@SerializedName("none")
	NONE(null, "None", Rarity.COMMON, "", 0, null),
	@SerializedName("glacite")
	GLACITE("glacite", "Glacite", Rarity.COMMON, "", 1, null),
	@SerializedName("surveyor")
	SURVEYOR("surveyor", "The Surveyor", Rarity.SPECIAL, "Only for the owner of Surveyor", 4, Drawing.SURVEYOR),
	@SerializedName("first_in")
	FIRST_IN("first_in", "First In", Rarity.MYTHIC, "250 Vanguard corpses", 4, Drawing.FIRST_IN),
	@SerializedName("grave_tide")
	GRAVE_TIDE("grave_tide", "Grave Tide", Rarity.MYTHIC, "10,000 corpses", 4, Drawing.GRAVE_TIDE),
	@SerializedName("overgrown")
	OVERGROWN("overgrown", "Overgrown", Rarity.MYTHIC, "5 billion Gemstone collection", 4, Drawing.OVERGROWN),
	@SerializedName("mountain")
	MOUNTAIN("mountain", "Heart of the Mountain", Rarity.MYTHIC, "25,000 commissions", 4, Drawing.MOUNTAIN),
	@SerializedName("crown")
	CROWN("crown", "The Crown", Rarity.SPECIAL, "The most mineshafts of all players with Surveyor", 4, Drawing.CROWN),
	@SerializedName("old_one")
	OLD_ONE("old_one", "The Old One", Rarity.SPECIAL, "All five other milestones", 4, Drawing.OLD_ONE);

	public final String id;
	public final String text;
	public final Rarity rarity;
	// what a player has to do for it, empty = free for everyone
	public final String milestone;
	// how many different pieces its middle has in the font before they come round again
	final int tiles;
	// null for a plate that is only its font
	final Drawing drawing;

	Plate(String id, String text, Rarity rarity, String milestone, int tiles, Drawing drawing) {
		this.id = id;
		this.text = text;
		this.rarity = rarity;
		this.milestone = milestone;
		this.tiles = tiles;
		this.drawing = drawing;
	}

	// how far it moves up a line above the name
	public int above() {
		return drawing == null ? 0 : drawing.raise;
	}

	static Plate of(String id) {
		for (Plate plate : values()) {
			if (plate.id != null && plate.id.equals(id)) return plate;
		}
		return NONE;
	}
}
