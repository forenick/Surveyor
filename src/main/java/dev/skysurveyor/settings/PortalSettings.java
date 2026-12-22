package dev.skysurveyor.settings;

import java.util.Locale;
import java.util.function.Consumer;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.util.Format;

import static dev.skysurveyor.settings.Records.or;

public record PortalSettings(Boolean show, Boolean line, String lineColor, Integer lineWidth, LineStyle lineStyle, Boolean box,
		String boxColor, String boxFill, Integer boxWidth, Boolean beam, String beamColor, Integer beamHeight, Boolean label,
		String labelText, LabelSize labelSize, String labelBacking, Whose whose) {
	public static final int MIN_WIDTH = 1;
	public static final int MAX_WIDTH = 5;
	public static final int MIN_BEAM = 10;
	public static final int MAX_BEAM = 60;
	public static final int MAX_TEXT = 64;
	public static final String TEXT = "&bPortal &f{distance}";

	public static final PortalSettings DEFAULTS = new PortalSettings(null, null, null, null, null, null, null, null, null, null, null, null,
			null, null, null, null, null);

	public enum LineStyle {
		@SerializedName("solid")
		SOLID("Solid"),
		@SerializedName("dashed")
		DASHED("Dashed"),
		@SerializedName("dotted")
		DOTTED("Dotted");

		public final String label;

		LineStyle(String label) {
			this.label = label;
		}
	}

	public enum LabelSize {
		@SerializedName("1x")
		NORMAL("1x", 1f),
		@SerializedName("1.5x")
		LARGE("1.5x", 1.5f),
		@SerializedName("2x")
		HUGE("2x", 2f);

		public final String label;
		public final float scale;

		LabelSize(String label, float scale) {
			this.label = label;
			this.scale = scale;
		}
	}

	public enum Whose {
		@SerializedName("yours")
		YOURS("Yours"),
		@SerializedName("any")
		ANY("Anyone's");

		public final String label;

		Whose(String label) {
			this.label = label;
		}
	}

	public PortalSettings {
		show = or(show, true);
		line = or(line, true);
		lineColor = argbOr(lineColor, "#D955FFFF");
		lineWidth = clamp(lineWidth, 2, MIN_WIDTH, MAX_WIDTH);
		lineStyle = or(lineStyle, LineStyle.SOLID);
		box = or(box, true);
		boxColor = Format.rgb(boxColor) == null ? "#55FFFF" : boxColor.toUpperCase(Locale.ROOT);
		boxFill = argbOr(boxFill, "#3355FFFF");
		boxWidth = clamp(boxWidth, 2, MIN_WIDTH, MAX_WIDTH);
		beam = or(beam, false);
		beamColor = argbOr(beamColor, "#4055FFFF");
		beamHeight = clamp(beamHeight, 30, MIN_BEAM, MAX_BEAM);
		label = or(label, true);
		labelText = labelText == null ? TEXT : labelText.length() > MAX_TEXT ? labelText.substring(0, MAX_TEXT) : labelText;
		labelSize = or(labelSize, LabelSize.NORMAL);
		labelBacking = argbOr(labelBacking, "#80000000");
		whose = or(whose, Whose.YOURS);
	}

	private static String argbOr(String value, String fallback) {
		return Format.argb(value) == null ? fallback : value.toUpperCase(Locale.ROOT);
	}

	private static int clamp(Integer value, int fallback, int min, int max) {
		return value == null ? fallback : Math.clamp(value, min, max);
	}

	public boolean isShow() {
		return show;
	}

	public int lineArgb() {
		return Format.argb(lineColor);
	}

	public int boxRgb() {
		return Format.rgb(boxColor);
	}

	public int fillArgb() {
		return Format.argb(boxFill);
	}

	public int beamArgb() {
		return Format.argb(beamColor);
	}

	public int backingArgb() {
		return Format.argb(labelBacking);
	}

	public PortalSettings withShow(boolean value) {
		return edit(e -> e.show = value);
	}

	public PortalSettings edit(Consumer<Edit> change) {
		Edit edit = new Edit(this);
		change.accept(edit);
		return edit.done();
	}

	public static final class Edit {
		public boolean show;
		public boolean line;
		public int lineColor;
		public int lineWidth;
		public LineStyle lineStyle;
		public boolean box;
		public int boxColor;
		public int boxFill;
		public int boxWidth;
		public boolean beam;
		public int beamColor;
		public int beamHeight;
		public boolean label;
		public String labelText;
		public LabelSize labelSize;
		public int labelBacking;
		public Whose whose;

		private Edit(PortalSettings s) {
			show = s.show;
			line = s.line;
			lineColor = s.lineArgb();
			lineWidth = s.lineWidth;
			lineStyle = s.lineStyle;
			box = s.box;
			boxColor = s.boxRgb();
			boxFill = s.fillArgb();
			boxWidth = s.boxWidth;
			beam = s.beam;
			beamColor = s.beamArgb();
			beamHeight = s.beamHeight;
			label = s.label;
			labelText = s.labelText;
			labelSize = s.labelSize;
			labelBacking = s.backingArgb();
			whose = s.whose;
		}

		private PortalSettings done() {
			return new PortalSettings(show, line, Format.hexArgb(lineColor), lineWidth, lineStyle, box, Format.hex(boxColor),
					Format.hexArgb(boxFill), boxWidth, beam, Format.hexArgb(beamColor), beamHeight, label, labelText, labelSize,
					Format.hexArgb(labelBacking), whose);
		}
	}
}
