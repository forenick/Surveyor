package dev.skysurveyor.settings;

import dev.skysurveyor.sound.AlertSound;

public record SoundSettings(String ready, Integer readyVolume, String hold, Integer holdVolume, String pity, Integer pityVolume,
		String effect, Integer effectVolume, String deployable, Integer deployableVolume, String swapDrill, Integer swapDrillVolume, String goal,
		Integer goalVolume, String cooldown, Integer cooldownVolume, String levelUp, Integer levelUpVolume, String countdown,
		Integer countdownVolume) {
	public static final SoundSettings DEFAULTS = new SoundSettings(AlertSound.READY.fallback().id(), AlertSound.DEFAULT_VOLUME,
			AlertSound.HOLD.fallback().id(), AlertSound.DEFAULT_VOLUME, AlertSound.PITY.fallback().id(), AlertSound.DEFAULT_VOLUME,
			AlertSound.EFFECT.fallback().id(), AlertSound.DEFAULT_VOLUME, AlertSound.DEPLOYABLE.fallback().id(), AlertSound.DEFAULT_VOLUME,
			AlertSound.SWAP_DRILL.fallback().id(), AlertSound.DEFAULT_VOLUME, AlertSound.GOAL.fallback().id(), AlertSound.DEFAULT_VOLUME,
			AlertSound.COOLDOWN.fallback().id(), AlertSound.DEFAULT_VOLUME, AlertSound.LEVEL_UP.fallback().id(), AlertSound.DEFAULT_VOLUME,
			AlertSound.COUNTDOWN.fallback().id(), AlertSound.DEFAULT_VOLUME);

	public SoundSettings(String ready, Integer readyVolume, String hold, Integer holdVolume, String pity, Integer pityVolume, String effect,
			Integer effectVolume, String deployable, Integer deployableVolume, String swapDrill, Integer swapDrillVolume, String goal, Integer goalVolume,
			String cooldown, Integer cooldownVolume, String levelUp, Integer levelUpVolume) {
		this(ready, readyVolume, hold, holdVolume, pity, pityVolume, effect, effectVolume, deployable, deployableVolume, swapDrill, swapDrillVolume, goal,
				goalVolume, cooldown, cooldownVolume, levelUp, levelUpVolume, null, null);
	}

	public SoundSettings(String ready, Integer readyVolume, String hold, Integer holdVolume, String pity, Integer pityVolume, String effect,
			Integer effectVolume, String deployable, Integer deployableVolume, String swapDrill, Integer swapDrillVolume) {
		this(ready, readyVolume, hold, holdVolume, pity, pityVolume, effect, effectVolume, deployable, deployableVolume, swapDrill, swapDrillVolume, null,
				null, null, null, null, null);
	}

	public SoundSettings repaired() {
		SoundSettings d = DEFAULTS;
		return new SoundSettings(ready == null ? d.ready : ready, readyVolume == null ? d.readyVolume : readyVolume, hold == null ? d.hold : hold,
				holdVolume == null ? d.holdVolume : holdVolume, pity == null ? d.pity : pity, pityVolume == null ? d.pityVolume : pityVolume,
				effect == null ? d.effect : effect, effectVolume == null ? d.effectVolume : effectVolume,
				deployable == null ? d.deployable : deployable, deployableVolume == null ? d.deployableVolume : deployableVolume,
				swapDrill == null ? d.swapDrill : swapDrill, swapDrillVolume == null ? d.swapDrillVolume : swapDrillVolume,
				goal == null ? d.goal : goal, goalVolume == null ? d.goalVolume : goalVolume,
				cooldown == null ? d.cooldown : cooldown, cooldownVolume == null ? d.cooldownVolume : cooldownVolume,
				levelUp == null ? d.levelUp : levelUp, levelUpVolume == null ? d.levelUpVolume : levelUpVolume,
				countdown == null ? d.countdown : countdown, countdownVolume == null ? d.countdownVolume : countdownVolume);
	}

	public String pick(AlertSound sound) {
		return switch (sound) {
			case READY -> ready;
			case HOLD -> hold;
			case PITY -> pity;
			case EFFECT -> effect;
			case DEPLOYABLE -> deployable;
			case SWAP_DRILL -> swapDrill;
			case GOAL -> goal;
			case COOLDOWN -> cooldown;
			case LEVEL_UP -> levelUp;
			case COUNTDOWN -> countdown;
		};
	}

	public int volume(AlertSound sound) {
		int volume = switch (sound) {
			case READY -> readyVolume;
			case HOLD -> holdVolume;
			case PITY -> pityVolume;
			case EFFECT -> effectVolume;
			case DEPLOYABLE -> deployableVolume;
			case SWAP_DRILL -> swapDrillVolume;
			case GOAL -> goalVolume;
			case COOLDOWN -> cooldownVolume;
			case LEVEL_UP -> levelUpVolume;
			case COUNTDOWN -> countdownVolume;
		};
		return Math.clamp(volume, 0, 100);
	}

	public SoundSettings with(AlertSound sound, String pick) {
		return new SoundSettings(sound == AlertSound.READY ? pick : ready, readyVolume, sound == AlertSound.HOLD ? pick : hold, holdVolume,
				sound == AlertSound.PITY ? pick : pity, pityVolume, sound == AlertSound.EFFECT ? pick : effect, effectVolume,
				sound == AlertSound.DEPLOYABLE ? pick : deployable, deployableVolume, sound == AlertSound.SWAP_DRILL ? pick : swapDrill,
				swapDrillVolume, sound == AlertSound.GOAL ? pick : goal, goalVolume, sound == AlertSound.COOLDOWN ? pick : cooldown, cooldownVolume,
				sound == AlertSound.LEVEL_UP ? pick : levelUp, levelUpVolume, sound == AlertSound.COUNTDOWN ? pick : countdown, countdownVolume);
	}

	public SoundSettings withVolume(AlertSound sound, int volume) {
		return new SoundSettings(ready, sound == AlertSound.READY ? volume : readyVolume, hold, sound == AlertSound.HOLD ? volume : holdVolume,
				pity, sound == AlertSound.PITY ? volume : pityVolume, effect, sound == AlertSound.EFFECT ? volume : effectVolume, deployable,
				sound == AlertSound.DEPLOYABLE ? volume : deployableVolume, swapDrill,
				sound == AlertSound.SWAP_DRILL ? volume : swapDrillVolume, goal, sound == AlertSound.GOAL ? volume : goalVolume, cooldown,
				sound == AlertSound.COOLDOWN ? volume : cooldownVolume, levelUp, sound == AlertSound.LEVEL_UP ? volume : levelUpVolume, countdown,
				sound == AlertSound.COUNTDOWN ? volume : countdownVolume);
	}
}
