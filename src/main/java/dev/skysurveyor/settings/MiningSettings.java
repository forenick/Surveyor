package dev.skysurveyor.settings;

// "mining" in config.json, names never rename. since 0.28.2-alpha.2, pityAlert since 0.28.3-alpha.2, effectAlert since 0.28.4-alpha.2,
// deployableAlert since 0.28.4-alpha.3, holdBoostAlert since 0.29.0-alpha.2
public record MiningSettings(Boolean readySound, Boolean pityAlert, Boolean effectAlert, Boolean deployableAlert, Boolean holdBoostAlert) {
	// on, the point of it (nick 12-05: defaults ok, 12-07: effect + deployable alert on, 12-08: hold on)
	public static final MiningSettings DEFAULTS = new MiningSettings(true, true, true, true, true);

	// missing = default
	public MiningSettings repaired() {
		return new MiningSettings(readySound == null ? DEFAULTS.readySound : readySound, pityAlert == null ? DEFAULTS.pityAlert : pityAlert,
				effectAlert == null ? DEFAULTS.effectAlert : effectAlert, deployableAlert == null ? DEFAULTS.deployableAlert : deployableAlert,
				holdBoostAlert == null ? DEFAULTS.holdBoostAlert : holdBoostAlert);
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

	public boolean isDeployableAlert() {
		return deployableAlert;
	}

	public boolean isHoldBoostAlert() {
		return holdBoostAlert;
	}

	public MiningSettings withReadySound(boolean value) {
		return new MiningSettings(value, pityAlert, effectAlert, deployableAlert, holdBoostAlert);
	}

	public MiningSettings withPityAlert(boolean value) {
		return new MiningSettings(readySound, value, effectAlert, deployableAlert, holdBoostAlert);
	}

	public MiningSettings withEffectAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, value, deployableAlert, holdBoostAlert);
	}

	public MiningSettings withDeployableAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, value, holdBoostAlert);
	}

	public MiningSettings withHoldBoostAlert(boolean value) {
		return new MiningSettings(readySound, pityAlert, effectAlert, deployableAlert, value);
	}
}
