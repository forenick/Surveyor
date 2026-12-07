package dev.skysurveyor.settings;

// "mining" in config.json, names never rename. since 0.28.2-alpha.2, pityAlert since 0.28.3-alpha.2, effectAlert since 0.28.4-alpha.2
public record MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert) {
	// on, the point of it (nick 12-05: defaults ok, 12-07: effect alert on)
	public static final MiningSettings DEFAULTS = new MiningSettings(true, true, true);

	// missing = default
	public MiningSettings repaired() {
		return new MiningSettings(readySound == null ? DEFAULTS.readySound : readySound, pityAlert == null ? DEFAULTS.pityAlert : pityAlert,
				effectAlert == null ? DEFAULTS.effectAlert : effectAlert);
	}

	public boolean isReadySound() {
		return readySound;
	}

	public boolean isPityAlert() {
		return pityAlert;
	}

	public boolean isEffectAlert() {
		return effectAlert;
	}

	public MiningSettings withReadySound(boolean value) {
		return new MiningSettings(value, pityAlert, effectAlert);
	}

	public MiningSettings withPityAlert(boolean value) {
		return new MiningSettings(readySound, value, effectAlert);
	}

	public MiningSettings withEffectAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, value);
	}
}
