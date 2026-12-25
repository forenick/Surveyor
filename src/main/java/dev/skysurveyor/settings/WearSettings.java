package dev.skysurveyor.settings;

import dev.skysurveyor.wear.Gem;
import dev.skysurveyor.wear.Outfit;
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

	public WearSettings withHat(String value) {
		return with(this, "hat", value);
	}

	public WearSettings withBack(String value) {
		return with(this, "back", value);
	}

	public WearSettings withPet(String value) {
		return with(this, "pet", value);
	}

	public WearSettings withAround(String value) {
		return with(this, "around", value);
	}

	public WearSettings withGround(String value) {
		return with(this, "ground", value);
	}

	public WearSettings withGem(Gem value) {
		return with(this, "gem", value);
	}

	public WearSettings withUnlocked(boolean value) {
		return with(this, "unlocked", value);
	}
}
