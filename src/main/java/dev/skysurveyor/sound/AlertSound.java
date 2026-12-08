package dev.skysurveyor.sound;

// ids permanent (config.json keys). defaults = the sounds before 0.29
public enum AlertSound {
	READY("ready", "Ready sound", BuiltInSound.PLING),
	HOLD("hold", "Hold your boost", BuiltInSound.BASS),
	PITY("pity", "Pity stuck alert", BuiltInSound.BASS),
	EFFECT("effect", "Effect ran out alert", BuiltInSound.BASS),
	DEPLOYABLE("deployable", "Deployable alert", BuiltInSound.BASS);

	// 0.8 before 0.29
	public static final int DEFAULT_VOLUME = 80;

	private final String id;
	private final String setting;
	private final BuiltInSound fallback;

	AlertSound(String id, String setting, BuiltInSound fallback) {
		this.id = id;
		this.setting = setting;
		this.fallback = fallback;
	}

	public String id() {
		return id;
	}

	// the settings row it sits on
	public String setting() {
		return setting;
	}

	public BuiltInSound fallback() {
		return fallback;
	}

	// null = no sound on that row
	public static AlertSound ofSetting(String name) {
		for (AlertSound sound : values()) {
			if (sound.setting.equals(name)) return sound;
		}
		return null;
	}
}
