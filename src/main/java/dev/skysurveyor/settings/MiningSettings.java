package dev.skysurveyor.settings;

import java.util.List;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.mining.EntryCooldown;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;
import static dev.skysurveyor.settings.Records.within;

public record MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert,
		Boolean swapDrillAlert, Integer swapDrillCold, Boolean goalAlert, Boolean cooldownAlert, Integer cooldownSeconds,
		Boolean blockEarlyEntry, Boolean levelUpAlert, Boolean countdownAlert, Integer countdownSeconds, Boolean meterAlert, MeterTiming meterTiming,
		Boolean smoothCracks, BreakStyle breakStyle, Integer breakOpacity) {
	public static final int MIN_COLD = 1;
	public static final List<Integer> COUNTDOWN_SECONDS = List.of(3, 5, 10);
	public static final int MAX_COLD = 100;
	public static final int MIN_OPACITY = 10;

	public static final MiningSettings DEFAULTS = new MiningSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null,
			null, null, null, null, null);

	public MiningSettings {
		readySound = or(readySound, true);
		pityAlert = or(pityAlert, true);
		effectAlert = or(effectAlert, true);
		deployableAlert = or(deployableAlert, true);
		holdBoostAlert = or(holdBoostAlert, true);
		swapDrillAlert = or(swapDrillAlert, false);
		swapDrillCold = within(swapDrillCold, MIN_COLD, MAX_COLD, 50);
		goalAlert = or(goalAlert, true);
		cooldownAlert = or(cooldownAlert, true);
		cooldownSeconds = within(cooldownSeconds, EntryCooldown.MIN_SECONDS, EntryCooldown.MAX_SECONDS, EntryCooldown.DEFAULT_SECONDS);
		blockEarlyEntry = or(blockEarlyEntry, false);
		levelUpAlert = or(levelUpAlert, true);
		countdownAlert = or(countdownAlert, false);
		countdownSeconds = countdownSeconds == null || !COUNTDOWN_SECONDS.contains(countdownSeconds) ? 5 : countdownSeconds;
		meterAlert = or(meterAlert, true);
		meterTiming = or(meterTiming, MeterTiming.FULL);
		smoothCracks = or(smoothCracks, true);
		breakStyle = or(breakStyle, BreakStyle.CRACKS);
		breakOpacity = within(breakOpacity, MIN_OPACITY, 100, 45);
	}

	public enum BreakStyle {
		@SerializedName("cracks")
		CRACKS,
		@SerializedName("middle")
		MIDDLE,
		@SerializedName("ring")
		RING,
		@SerializedName("rising")
		RISING
	}

	public enum MeterTiming {
		@SerializedName("full")
		FULL,
		@SerializedName("best")
		BEST
	}

	// saved as readySound since it was only a sound, now it's the title too
	public boolean isReadyAlert() {
		return readySound;
	}

	public boolean isPityAlert() {
		return pityAlert;
	}

	public boolean isEffectAlert() {
		return effectAlert;
	}

	public boolean isDeployableAlert() {
		return deployableAlert;
	}

	public boolean isHoldBoostAlert() {
		return holdBoostAlert;
	}

	public MiningSettings withReadyAlert(boolean value) {
		return with(this, "readySound", value);
	}

	public MiningSettings withPityAlert(boolean value) {
		return with(this, "pityAlert", value);
	}

	public MiningSettings withEffectAlert(boolean value) {
		return with(this, "effectAlert", value);
	}

	public MiningSettings withDeployableAlert(boolean value) {
		return with(this, "deployableAlert", value);
	}

	public MiningSettings withHoldBoostAlert(boolean value) {
		return with(this, "holdBoostAlert", value);
	}

	public boolean isSwapDrillAlert() {
		return swapDrillAlert;
	}

	public MiningSettings withSwapDrillAlert(boolean value) {
		return with(this, "swapDrillAlert", value);
	}

	public MiningSettings withSwapDrillCold(int value) {
		return with(this, "swapDrillCold", value);
	}

	public boolean isGoalAlert() {
		return goalAlert;
	}

	public MiningSettings withGoalAlert(boolean value) {
		return with(this, "goalAlert", value);
	}

	public boolean isCooldownAlert() {
		return cooldownAlert;
	}

	public boolean isBlockEarlyEntry() {
		return blockEarlyEntry;
	}

	public MiningSettings withCooldownAlert(boolean value) {
		return with(this, "cooldownAlert", value);
	}

	public MiningSettings withCooldownSeconds(int value) {
		return with(this, "cooldownSeconds", value);
	}

	public MiningSettings withBlockEarlyEntry(boolean value) {
		return with(this, "blockEarlyEntry", value);
	}

	public boolean isCountdownAlert() {
		return countdownAlert;
	}

	public MiningSettings withCountdownAlert(boolean value) {
		return with(this, "countdownAlert", value);
	}

	public MiningSettings withCountdownSeconds(int value) {
		return with(this, "countdownSeconds", value);
	}

	public boolean isMeterAlert() {
		return meterAlert;
	}

	public boolean isBestMeterTiming() {
		return meterTiming == MeterTiming.BEST;
	}

	public MiningSettings withMeterAlert(boolean value) {
		return with(this, "meterAlert", value);
	}

	public MiningSettings withMeterTiming(MeterTiming value) {
		return with(this, "meterTiming", value);
	}

	public boolean isSmoothCracks() {
		return smoothCracks;
	}

	public MiningSettings withSmoothCracks(boolean value) {
		return with(this, "smoothCracks", value);
	}

	public MiningSettings withBreakStyle(BreakStyle value) {
		return with(this, "breakStyle", value);
	}

	public MiningSettings withBreakOpacity(int value) {
		return with(this, "breakOpacity", value);
	}

	public boolean isLevelUpAlert() {
		return levelUpAlert;
	}

	public MiningSettings withLevelUpAlert(boolean value) {
		return with(this, "levelUpAlert", value);
	}
}
