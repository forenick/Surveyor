package dev.skysurveyor.settings;

// "mining" in config.json, names never rename. since 0.28.2-alpha.2
public record MiningSettings(Boolean readySound) {
	// on, the point of it (nick 12-05: defaults ok)
	public static final MiningSettings DEFAULTS = new MiningSettings(true);

	// missing = default
	public MiningSettings repaired() {
		return new MiningSettings(readySound == null ? DEFAULTS.readySound : readySound);
	}

	public boolean isReadySound() {
		return readySound;
	}

	public MiningSettings withReadySound(boolean value) {
		return new MiningSettings(value);
	}
}
