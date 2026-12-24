package dev.skysurveyor.settings;

import dev.skysurveyor.cosmetics.Title;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

// unsent = picked here and not on the server yet, sentAt = when the server last had it from us or we from it
public record CosmeticSettings(Boolean online, Title title, Boolean unsent, Long sentAt) {
	public static final CosmeticSettings DEFAULTS = new CosmeticSettings(null, null, null, null);
	// the server forgets a player after a year without a login, and saving a title is the only login there is
	private static final long SEND_AGAIN = 90L * 24 * 60 * 60 * 1000;

	public CosmeticSettings {
		online = or(online, false);
		title = or(title, Title.NONE);
		unsent = or(unsent, false);
	}

	public boolean isOnline() {
		return online;
	}

	public boolean isUnsent() {
		return unsent;
	}

	public boolean needsSaving(long now) {
		return unsent || title != Title.NONE && sentAt != null && now - sentAt > SEND_AGAIN;
	}

	public CosmeticSettings withOnline(boolean value) {
		return with(this, "online", value);
	}

	public CosmeticSettings withTitle(Title value) {
		return value == title ? this : new CosmeticSettings(online, value, true, sentAt);
	}

	public CosmeticSettings saved(long now) {
		return new CosmeticSettings(online, title, false, now);
	}

	public CosmeticSettings fromServer(Title value, long now) {
		return new CosmeticSettings(online, value, false, now);
	}
}
