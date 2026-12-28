package dev.skysurveyor.cosmetics;

import com.google.gson.annotations.SerializedName;

// the saved name and the id are the server's, a renamed one takes the title away from everyone who has it
public enum Title {
	@SerializedName("none")
	NONE(null, "None"),
	@SerializedName("surveyor")
	SURVEYOR("surveyor", "Surveyor");

	public final String id;
	public final String text;

	Title(String id, String text) {
		this.id = id;
		this.text = text;
	}

	static Title of(String id) {
		for (Title title : values()) {
			if (title.id != null && title.id.equals(id)) return title;
		}
		return NONE;
	}
}
