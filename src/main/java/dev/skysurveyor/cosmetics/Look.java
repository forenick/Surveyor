package dev.skysurveyor.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record Look(Title title, Plate plate) {
	public static final Look NONE = new Look(Title.NONE, Plate.NONE);

	static Look parse(JsonObject look) {
		return new Look(Title.of(id(look, "title")), Plate.of(id(look, "plate")));
	}

	private static String id(JsonObject look, String kind) {
		JsonElement id = look.get(kind);
		return id == null ? null : id.getAsString();
	}

	JsonObject json() {
		JsonObject look = new JsonObject();
		if (title.id != null) look.addProperty("title", title.id);
		if (plate.id != null) look.addProperty("plate", plate.id);
		return look;
	}
}
