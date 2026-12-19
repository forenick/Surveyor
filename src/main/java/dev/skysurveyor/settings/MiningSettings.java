package dev.skysurveyor.settings;

import java.util.List;

import dev.skysurveyor.mining.EntryCooldown;

public record MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert,
		Boolean readyTitle, Boolean swapDrillAlert, Integer swapDrillCold, Boolean goalAlert, Boolean cooldownAlert, Integer cooldownSeconds,
		Boolean blockEarlyEntry, Boolean levelUpAlert, Boolean countdownAlert, Integer countdownSeconds) {
	public static final int MIN_COLD = 1;
	public static final List<Integer> COUNTDOWN_SECONDS = List.of(3, 5, 10);
	public static final int MAX_COLD = 100;

	public static final MiningSettings DEFAULTS = new MiningSettings(true, true, true, true, true, true, false, 50, true, true,
			EntryCooldown.DEFAULT_SECONDS, false, true, false, 5);

	public MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert,
			Boolean readyTitle, Boolean swapDrillAlert, Integer swapDrillCold, Boolean goalAlert, Boolean cooldownAlert, Integer cooldownSeconds,
			Boolean blockEarlyEntry, Boolean levelUpAlert) {
		this(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert, cooldownAlert,
				cooldownSeconds, blockEarlyEntry, levelUpAlert, null, null);
	}

	public MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert,
			Boolean readyTitle, Boolean swapDrillAlert, Integer swapDrillCold) {
		this(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, null, null, null, null,
				null);
	}

	public MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert,
			Boolean readyTitle, Boolean swapDrillAlert, Integer swapDrillCold, Boolean goalAlert) {
		this(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, goalAlert, null, null,
				null, null);
	}

	public MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert,
			Boolean readyTitle, Boolean swapDrillAlert, Integer swapDrillCold, Boolean cooldownAlert, Integer cooldownSeconds, Boolean blockEarlyEntry) {
		this(readySound, pityAlert, effectAlert, deployableAlert, holdBoostAlert, readyTitle, swapDrillAlert, swapDrillCold, null, cooldownAlert,
				cooldownSeconds, blockEarlyEntry, null);
	}

	public MiningSettings repaired() {
		return new MiningSettings(readySound == null ? DEFAULTS.readySound : readySound, pityAlert == null ? DEFAULTS.pityAlert : pityAlert,
				effectAlert == null ? DEFAULTS.effectAlert : effectAlert, deployableAlert == null ? DEFAULTS.deployableAlert : deployableAlert,
				holdBoostAlert == null ? DEFAULTS.holdBoostAlert : holdBoostAlert, readyTitle == null ? DEFAULTS.readyTitle : readyTitle,
				swapDrillAlert == null ? DEFAULTS.swapDrillAlert : swapDrillAlert,
				swapDrillCold == null || swapDrillCold < MIN_COLD || swapDrillCold > MAX_COLD ? DEFAULTS.swapDrillCold : swapDrillCold,
				goalAlert == null ? DEFAULTS.goalAlert : goalAlert, cooldownAlert == null ? DEFAULTS.cooldownAlert : cooldownAlert,
				cooldownSeconds == null || cooldownSeconds < EntryCooldown.MIN_SECONDS || cooldownSeconds > EntryCooldown.MAX_SECONDS
						? DEFAULTS.cooldownSeconds : cooldownSeconds,
				blockEarlyEntry == null ? DEFAULTS.blockEarlyEntry : blockEarlyEntry, levelUpAlert == null ? DEFAULTS.levelUpAlert : levelUpAlert,
				countdownAlert == null ? DEFAULTS.countdownAlert : countdownAlert,
				countdownSeconds == null || !COUNTDOWN_SECONDS.contains(countdownSeconds) ? DEFAULTS.countdownSeconds : countdownSeconds);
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

	public Integer swapDrillCold() {
		return swapDrillCold;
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

	public Integer cooldownSeconds() {
		return cooldownSeconds;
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

	public Integer countdownSeconds() {
		return countdownSeconds;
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
