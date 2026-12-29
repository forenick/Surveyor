package dev.skysurveyor.settings;

import java.util.Locale;

import dev.skysurveyor.wear.Gem;
import dev.skysurveyor.wear.Outfit;
import dev.skysurveyor.wear.Slot;
import dev.skysurveyor.wear.Wearable;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

// ids and not the enum, so one from a newer version is kept
public record WearSettings(String hat, String back, String pet, String around, String ground, Gem gem, Boolean unlocked) {
	public static final WearSettings DEFAULTS = new WearSettings(null, null, null, null, null, null, null);

	public WearSettings {
		hat = or(hat, Wearable.NONE);
		back = or(back, Wearable.NONE);
		pet = or(pet, Wearable.NONE);
		around = or(around, Wearable.NONE);
		ground = or(ground, Wearable.NONE);
		gem = or(gem, Gem.AMETHYST);
		unlocked = or(unlocked, false);
	}

	public boolean isUnlocked() {
		return unlocked;
	}

	public Outfit outfit() {
		return Outfit.of(hat, back, pet, around, ground, gem);
	}

	// a slot is named like its field here
	public WearSettings wearing(Slot slot, String id) {
		return with(this, slot.name().toLowerCase(Locale.ROOT), id);
	}

	public WearSettings withGem(Gem value) {
		return with(this, "gem", value);
	}

	public WearSettings withUnlocked(boolean value) {
		return with(this, "unlocked", value);
	}
}
