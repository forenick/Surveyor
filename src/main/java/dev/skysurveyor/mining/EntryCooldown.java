package dev.skysurveyor.mining;

import java.util.function.LongSupplier;

import dev.skysurveyor.detection.TextPatterns;

public final class EntryCooldown {
	// unconfirmed, the game never shows this cooldown
	public static final int DEFAULT_SECONDS = 30;
	public static final int MIN_SECONDS = 1;
	public static final int MAX_SECONDS = 60;
	public static final long GO_MILLIS = 1_000;
	static final long QUEUE_MILLIS = 3_000;
	// clicks this long after the end are still logged, in case the real cooldown is longer
	static final long AFTER_MILLIS = 30_000;
	private static final long NONE = Long.MIN_VALUE;

	public record Cover(String time, boolean go) {
	}

	private final TextPatterns patterns;
	private final LongSupplier length;
	private long enteredAt = NONE;
	private long clickAt = NONE;
	private boolean ended;

	public EntryCooldown(TextPatterns patterns, LongSupplier length) {
		this.patterns = patterns;
		this.length = length;
	}

	public void onEntered(long at) {
		enteredAt = at;
		clickAt = NONE;
		ended = false;
	}

	public Long left(long now) {
		if (enteredAt == NONE) return null;
		long left = enteredAt + length.getAsLong() - now;
		return left > 0 ? left : null;
	}

	public Long sinceEntry(long now) {
		return enteredAt == NONE ? null : now - enteredAt;
	}

	public boolean running(long now) {
		return left(now) != null;
	}

	public boolean overAlert(long now, boolean portalUp) {
		if (ended || enteredAt == NONE || running(now)) return false;
		ended = true;
		return portalUp;
	}

	public Long onPortalSpawned(long now) {
		return left(now);
	}

	public Cover cover(long now) {
		Long left = left(now);
		if (left != null) return new Cover(seconds(left), false);
		if (enteredAt != NONE && now - (enteredAt + length.getAsLong()) < GO_MILLIS) return new Cover("Go", true);
		return null;
	}

	public static String seconds(long millis) {
		return (Math.max(0, millis) + 999) / 1000 + "s";
	}

	public boolean block(boolean on, long now) {
		return on && running(now);
	}

	// exact text, not from patterns: players can override those, and that must never block another click
	public boolean enterClick(String legacyTitle, String legacySlotName) {
		return legacyTitle != null && legacySlotName != null && TextPatterns.clean(legacyTitle).equals("Glacite Mineshaft")
				&& TextPatterns.clean(legacySlotName).equals("Enter Mineshaft");
	}

	public boolean menu(String legacyTitle) {
		return legacyTitle != null && patterns.match("entry.menu", TextPatterns.clean(legacyTitle)) != null;
	}

	public boolean enter(String legacySlotName) {
		return legacySlotName != null && patterns.match("entry.enter", TextPatterns.clean(legacySlotName)) != null;
	}

	public void onEnterClick(long now) {
		if (enteredAt == NONE || clickAt != NONE) return;
		if (now - (enteredAt + length.getAsLong()) <= AFTER_MILLIS) clickAt = now;
	}

	public void onChat(String legacy) {
		if (clickAt != NONE && patterns.match("entry.queuing", TextPatterns.clean(legacy)) != null) clickAt = NONE;
	}

	public Long failed(long now) {
		if (clickAt == NONE || now - clickAt < QUEUE_MILLIS) return null;
		long since = clickAt - enteredAt;
		clickAt = NONE;
		return since;
	}
}
