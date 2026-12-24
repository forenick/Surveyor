package dev.skysurveyor.settings;

import java.util.UUID;

import dev.skysurveyor.cosmetics.Title;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

// unsent = picked here and not on the server yet. player = whose title it is, two accounts can share this file
// sentAt = when we last logged in for it, or took it over from the server
public record CosmeticSettings(Boolean online, Title title, Boolean unsent, UUID player, Long sentAt, Boolean ownTag) {
	public static final CosmeticSettings DEFAULTS = new CosmeticSettings(null, null, null, null, null, null);

	public CosmeticSettings {
		online = or(online, false);
		title = or(title, Title.NONE);
		unsent = or(unsent, false);
		ownTag = or(ownTag, false);
	}

	public boolean isOnline() {
		return online;
	}

	public boolean isUnsent() {
		return unsent;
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
		return value == title ? this : new CosmeticSettings(online, value, true, null, sentAt, ownTag);
	}

	public CosmeticSettings pickedBy(UUID player) {
		return new CosmeticSettings(online, title, unsent, player, sentAt, ownTag);
	}

	public CosmeticSettings onServer(Title value, UUID player, long now) {
		return new CosmeticSettings(online, value, false, player, now, ownTag);
	}
}
