package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

public record DevSettings(AutoRecord autoRecord, KeepRecordings keepRecordings, Boolean recordScreens, Boolean anonymize,
		Boolean debugOverlay, Boolean fullLog) {
	public static final DevSettings DEFAULTS = new DevSettings(null, null, null, null, null, null);
	public static final long MAX_AUTO_BYTES = 50L * 1024 * 1024;

	public DevSettings {
		autoRecord = or(autoRecord, AutoRecord.MINING_AREAS);
		keepRecordings = or(keepRecordings, KeepRecordings.DAYS_7);
		recordScreens = or(recordScreens, true);
		anonymize = or(anonymize, true);
		debugOverlay = or(debugOverlay, false);
		fullLog = or(fullLog, false);
	}

	public enum AutoRecord {
		@SerializedName("off")
		OFF,
		@SerializedName("mining_areas")
		MINING_AREAS
	}

	public enum KeepRecordings {
		@SerializedName("7_days")
		DAYS_7(7),
		@SerializedName("30_days")
		DAYS_30(30),
		@SerializedName("90_days")
		DAYS_90(90),
		@SerializedName("forever")
		FOREVER(-1);

		private final int days;

		KeepRecordings(int days) {
			this.days = days;
		}

		public int days() {
			return days;
		}
	}

	public boolean isRecordScreens() {
		return recordScreens;
	}

	public boolean isAnonymize() {
		return anonymize;
	}

	public boolean isDebugOverlay() {
		return debugOverlay;
	}

	public boolean isFullLog() {
		return fullLog;
	}

	public DevSettings withAutoRecord(AutoRecord value) {
		return with(this, "autoRecord", value);
	}

	public DevSettings withKeepRecordings(KeepRecordings value) {
		return with(this, "keepRecordings", value);
	}

	public DevSettings withRecordScreens(boolean value) {
		return with(this, "recordScreens", value);
	}

	public DevSettings withAnonymize(boolean value) {
		return with(this, "anonymize", value);
	}

	public DevSettings withDebugOverlay(boolean value) {
		return with(this, "debugOverlay", value);
	}

	public DevSettings withFullLog(boolean value) {
		return with(this, "fullLog", value);
	}
}
