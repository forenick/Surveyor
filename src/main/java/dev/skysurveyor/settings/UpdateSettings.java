package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;

public record UpdateSettings(Notice notice) {
	public static final UpdateSettings DEFAULTS = new UpdateSettings(null);

	public UpdateSettings {
		notice = or(notice, Notice.AUTO);
	}

	public enum Notice {
		@SerializedName("auto")
		AUTO,
		@SerializedName("full")
		FULL,
		@SerializedName("beta")
		BETA
	}

	public boolean betas(boolean playsBeta) {
		return notice == Notice.BETA || notice == Notice.AUTO && playsBeta;
	}

	public UpdateSettings withNotice(Notice value) {
		return with(this, "notice", value);
	}
}
