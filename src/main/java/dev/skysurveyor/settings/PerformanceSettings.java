package dev.skysurveyor.settings;

import static dev.skysurveyor.settings.Records.clamp;
import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

// the numbers are blocks away from you
public record PerformanceSettings(Boolean farDecoration, Integer decorationFrom, Boolean farPlayers, Integer playersFrom, Boolean farArmor,
		Integer armorFrom) {
	public static final int MIN = 16;
	public static final int MIN_ARMOR = 8;
	public static final int MAX = 64;
	public static final PerformanceSettings DEFAULTS = new PerformanceSettings(null, null, null, null, null, null);

	public PerformanceSettings {
		farDecoration = or(farDecoration, false);
		decorationFrom = clamp(decorationFrom, 32, MIN, MAX);
		farPlayers = or(farPlayers, false);
		playersFrom = clamp(playersFrom, 32, MIN, MAX);
		farArmor = or(farArmor, false);
		armorFrom = clamp(armorFrom, 16, MIN_ARMOR, MAX);
	}

	public PerformanceSettings withFarDecoration(boolean value) {
		return with(this, "farDecoration", value);
	}

	public PerformanceSettings withDecorationFrom(int value) {
		return with(this, "decorationFrom", value);
	}

	public PerformanceSettings withFarPlayers(boolean value) {
		return with(this, "farPlayers", value);
	}

	public PerformanceSettings withPlayersFrom(int value) {
		return with(this, "playersFrom", value);
	}

	public PerformanceSettings withFarArmor(boolean value) {
		return with(this, "farArmor", value);
	}

	public PerformanceSettings withArmorFrom(int value) {
		return with(this, "armorFrom", value);
	}
}
