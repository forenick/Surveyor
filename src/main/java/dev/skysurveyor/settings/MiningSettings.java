package dev.skysurveyor.settings;

// "mining" in config.json, names never rename. since 0.28.2-alpha.2, pityAlert since 0.28.3-alpha.2
public record MiningSettings(Boolean readySound, Boolean pityAlert) {
	// on, the point of it (nick 12-05: defaults ok)
	public static final MiningSettings DEFAULTS = new MiningSettings(true, true);

	// missing = default
	public MiningSettings repaired() {
		return new MiningSettings(readySound == null ? DEFAULTS.readySound : readySound, pityAlert == null ? DEFAULTS.pityAlert : pityAlert);
	}

	public boolean isReadySound() {
		return readySound;
	}

	public boolean isPityAlert() {
		return pityAlert;
	}

	public MiningSettings withReadySound(boolean value) {
		return new MiningSettings(value, pityAlert);
	}

	public MiningSettings withPityAlert(boolean value) {
		return new MiningSettings(readySound, value);
	}
}
