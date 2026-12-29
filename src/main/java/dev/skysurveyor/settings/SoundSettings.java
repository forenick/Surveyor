package dev.skysurveyor.settings;

import dev.skysurveyor.sound.AlertSound;

import static dev.skysurveyor.settings.Records.or;

public record SoundSettings(String ready, Integer readyVolume, String hold, Integer holdVolume, String pity, Integer pityVolume,
		String effect, Integer effectVolume, String deployable, Integer deployableVolume, String swapDrill, Integer swapDrillVolume, String goal,
		Integer goalVolume, String cooldown, Integer cooldownVolume, String levelUp, Integer levelUpVolume, String countdown,
		Integer countdownVolume, String meter, Integer meterVolume) {
	public static final SoundSettings DEFAULTS = new SoundSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null,
			null, null, null, null, null, null, null, null);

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
		meter = or(meter, AlertSound.METER.fallback().id());
		meterVolume = or(meterVolume, AlertSound.DEFAULT_VOLUME);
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
			case METER -> meter;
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
			case METER -> meterVolume;
		};
		return Math.clamp(volume, 0, 100);
	}

	public SoundSettings with(AlertSound sound, String pick) {
		return Records.with(this, key(sound), pick);
	}

	public SoundSettings withVolume(AlertSound sound, int volume) {
		return Records.with(this, key(sound) + "Volume", volume);
	}

	private static String key(AlertSound sound) {
		return switch (sound) {
			case READY -> "ready";
			case HOLD -> "hold";
			case PITY -> "pity";
			case EFFECT -> "effect";
			case DEPLOYABLE -> "deployable";
			case SWAP_DRILL -> "swapDrill";
			case GOAL -> "goal";
			case COOLDOWN -> "cooldown";
			case LEVEL_UP -> "levelUp";
			case COUNTDOWN -> "countdown";
			case METER -> "meter";
		};
	}
}
