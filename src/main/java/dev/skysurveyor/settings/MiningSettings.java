package dev.skysurveyor.settings;

import java.util.List;

import dev.skysurveyor.mining.EntryCooldown;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.within;

public record MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert,
		Boolean readyTitle, Boolean swapDrillAlert, Integer swapDrillCold, Boolean goalAlert, Boolean cooldownAlert, Integer cooldownSeconds,
		Boolean blockEarlyEntry, Boolean levelUpAlert, Boolean countdownAlert, Integer countdownSeconds) {
	public static final int MIN_COLD = 1;
	// before DEFAULTS, constructor reads it
	public static final List<Integer> COUNTDOWN_SECONDS = List.of(3, 5, 10);
	public static final int MAX_COLD = 100;

	public static final MiningSettings DEFAULTS = new MiningSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null,
			null);

	public MiningSettings {
		readySound = or(readySound, true);
		pityAlert = or(pityAlert, true);
		effectAlert = or(effectAlert, true);
		deployableAlert = or(deployableAlert, true);
		holdBoostAlert = or(holdBoostAlert, true);
		readyTitle = or(readyTitle, true);
		swapDrillAlert = or(swapDrillAlert, false);
		swapDrillCold = within(swapDrillCold, MIN_COLD, MAX_COLD, 50);
		goalAlert = or(goalAlert, true);
		cooldownAlert = or(cooldownAlert, true);
		cooldownSeconds = within(cooldownSeconds, EntryCooldown.MIN_SECONDS, EntryCooldown.MAX_SECONDS, EntryCooldown.DEFAULT_SECONDS);
		blockEarlyEntry = or(blockEarlyEntry, false);
		levelUpAlert = or(levelUpAlert, true);
		countdownAlert = or(countdownAlert, false);
		countdownSeconds = countdownSeconds == null || !COUNTDOWN_SECONDS.contains(countdownSeconds) ? 5 : countdownSeconds;
	}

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
		return new MiningSettings(value, pityAlert, effectAlert, deployableAlert, holdBoostAlert, value, swapDrillAlert, swapDrillCold, goalAlert, cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public MiningSettings withPityAlert(boolean value) {
		return new MiningSettings(readySound, value, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert, cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public MiningSettings withEffectAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, value, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert, cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public MiningSettings withDeployableAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, value, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert, cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public MiningSettings withHoldBoostAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, value, readyTitle, swapDrillAlert, swapDrillCold, goalAlert, cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public boolean isSwapDrillAlert() {
		return swapDrillAlert;
	}

	public MiningSettings withSwapDrillAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, value, swapDrillCold, goalAlert, cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public MiningSettings withSwapDrillCold(int value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, value, goalAlert, cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public boolean isGoalAlert() {
		return goalAlert;
	}

	public MiningSettings withGoalAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, value,
				cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public boolean isCooldownAlert() {
		return cooldownAlert;
	}

	public boolean isBlockEarlyEntry() {
		return blockEarlyEntry;
	}

	public MiningSettings withCooldownAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert, value,
				cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public MiningSettings withCooldownSeconds(int value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert,
				cooldownAlert, value, blockEarlyEntry, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public MiningSettings withBlockEarlyEntry(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert,
				cooldownAlert, cooldownSeconds, value, levelUpAlert, countdownAlert, countdownSeconds);
	}

	public boolean isCountdownAlert() {
		return countdownAlert;
	}

	public MiningSettings withCountdownAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert,
				cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, value, countdownSeconds);
	}

	public MiningSettings withCountdownSeconds(int value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert,
				cooldownAlert, cooldownSeconds, blockEarlyEntry, levelUpAlert, countdownAlert, value);
	}

	public boolean isLevelUpAlert() {
		return levelUpAlert;
	}

	public MiningSettings withLevelUpAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert,
				cooldownAlert, cooldownSeconds, blockEarlyEntry, value, countdownAlert, countdownSeconds);
	}
}
