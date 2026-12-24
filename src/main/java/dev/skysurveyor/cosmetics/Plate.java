package dev.skysurveyor.cosmetics;

import com.google.gson.annotations.SerializedName;

// the saved name and the id are the server's, a renamed one takes the plate away from everyone who has it
// its picture is the font skysurveyor:plate/<id>
public enum Plate {
	@SerializedName("none")
	NONE(null, "None"),
	@SerializedName("glacite")
	GLACITE("glacite", "Glacite");

	public final String id;
	public final String text;

	Plate(String id, String text) {
		this.id = id;
		this.text = text;
	}

	static Plate of(String id) {
		for (Plate plate : values()) {
			if (plate.id != null && plate.id.equals(id)) return plate;
		}
		return NONE;
	}
}
