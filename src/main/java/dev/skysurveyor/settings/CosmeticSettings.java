package dev.skysurveyor.settings;

import java.util.UUID;

import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.util.Unreleased;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

// unsent = picked here and not on the server yet. player = whose look it is, two accounts can share this file
// sentAt = when we last logged in for it, or took it over from the server
public record CosmeticSettings(Boolean online, Title title, Boolean unsent, UUID player, Long sentAt, Boolean ownTag, Plate plate) {
	// off until titles and nameplates come out: out of the Locker and Settings, nothing drawn or sent
	public static final boolean NAMES = Unreleased.isOn("names");
	public static final CosmeticSettings DEFAULTS = new CosmeticSettings(null, null, null, null, null, null, null);

	public CosmeticSettings {
		online = or(online, false);
		title = or(title, Title.NONE);
		unsent = or(unsent, false);
		ownTag = or(ownTag, false);
		plate = or(plate, Plate.NONE);
	}

	public boolean isOnline() {
		return online;
	}

	public boolean isUnsent() {
		return unsent;
	}

	public Look look() {
		return new Look(title, plate);
	}

	public boolean isOwnTag() {
		return ownTag;
	}

	public boolean sentWithin(long millis, long now) {
		return sentAt != null && now - sentAt < millis;
	}

	public CosmeticSettings withOnline(boolean value) {
		return with(this, "online", value);
	}

	public CosmeticSettings withOwnTag(boolean value) {
		return with(this, "ownTag", value);
	}

	// the player is filled in right after, a pick without one is never sent
	public CosmeticSettings withTitle(Title value) {
		return picked(new Look(value, plate));
	}

	public CosmeticSettings withPlate(Plate value) {
		return picked(new Look(title, value));
	}

	private CosmeticSettings picked(Look value) {
		return value.equals(look()) ? this : new CosmeticSettings(online, value.title(), true, null, sentAt, ownTag, value.plate());
	}

	public CosmeticSettings pickedBy(UUID player) {
		return new CosmeticSettings(online, title, unsent, player, sentAt, ownTag, plate);
	}

	public CosmeticSettings onServer(Look value, UUID player, long now) {
		return new CosmeticSettings(online, value.title(), false, player, now, ownTag, value.plate());
	}
}
