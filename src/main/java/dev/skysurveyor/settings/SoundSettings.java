package dev.skysurveyor.settings;

import dev.skysurveyor.sound.AlertSound;

import static dev.skysurveyor.settings.Records.or;

public record SoundSettings(String ready, Integer readyVolume, String hold, Integer holdVolume, String pity, Integer pityVolume,
		String effect, Integer effectVolume, String deployable, Integer deployableVolume, String swapDrill, Integer swapDrillVolume, String goal,
		Integer goalVolume, String cooldown, Integer cooldownVolume, String levelUp, Integer levelUpVolume, String countdown,
		Integer countdownVolume) {
	public static final SoundSettings DEFAULTS = new SoundSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null,
			null, null, null, null, null, null);

	public SoundSettings {
		ready = or(ready, AlertSound.READY.fallback().id());
		readyVolume = or(readyVolume, AlertSound.DEFAULT_VOLUME);
		hold = or(hold, AlertSound.HOLD.fallback().id());
		holdVolume = or(holdVolume, AlertSound.DEFAULT_VOLUME);
		pity = or(pity, AlertSound.PITY.fallback().id());
		pityVolume = or(pityVolume, AlertSound.DEFAULT_VOLUME);
		effect = or(effect, AlertSound.EFFECT.fallback().id());
		effectVolume = or(effectVolume, AlertSound.DEFAULT_VOLUME);
		deployable = or(deployable, AlertSound.DEPLOYABLE.fallback().id());
		deployableVolume = or(deployableVolume, AlertSound.DEFAULT_VOLUME);
		swapDrill = or(swapDrill, AlertSound.SWAP_DRILL.fallback().id());
		swapDrillVolume = or(swapDrillVolume, AlertSound.DEFAULT_VOLUME);
		goal = or(goal, AlertSound.GOAL.fallback().id());
		goalVolume = or(goalVolume, AlertSound.DEFAULT_VOLUME);
		cooldown = or(cooldown, AlertSound.COOLDOWN.fallback().id());
		cooldownVolume = or(cooldownVolume, AlertSound.DEFAULT_VOLUME);
		levelUp = or(levelUp, AlertSound.LEVEL_UP.fallback().id());
		levelUpVolume = or(levelUpVolume, AlertSound.DEFAULT_VOLUME);
		countdown = or(countdown, AlertSound.COUNTDOWN.fallback().id());
		countdownVolume = or(countdownVolume, AlertSound.DEFAULT_VOLUME);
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
