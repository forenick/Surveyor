package dev.skysurveyor.settings;

import java.util.Locale;
import java.util.function.Consumer;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.util.Format;

// "portal" in config.json, names never rename. since 0.30.0-alpha.7. boxColor "#RRGGBB", other colours "#AARRGGBB"
public record PortalSettings(Boolean show, Boolean line, String lineColor, Integer lineWidth, LineStyle lineStyle, From lineFrom,
		Boolean box, String boxColor, String boxFill, Integer boxWidth, Boolean beam, String beamColor, Integer beamHeight,
		Boolean label, String labelText, LabelSize labelSize, String labelBacking, Whose whose, HideAfter hideAfter) {
	public static final int MIN_WIDTH = 1;
	public static final int MAX_WIDTH = 5;
	public static final int MIN_BEAM = 10;
	public static final int MAX_BEAM = 60;
	public static final int MAX_TEXT = 64;
	public static final String TEXT = "&bPortal &f{distance}";

	// on like the fossil one, clear look (design 12-09)
	public static final PortalSettings DEFAULTS = Preset.CLEAR.look(new PortalSettings(true, null, null, null, null, From.EYES, null, null,
			null, null, null, null, null, null, TEXT, null, null, Whose.YOURS, HideAfter.ENTERING));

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

	public enum From {
		@SerializedName("eyes")
		EYES("Eyes"),
		@SerializedName("feet")
		FEET("Feet");

		public final String label;

		From(String label) {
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
		YOURS("Your portal"),
		@SerializedName("any")
		ANY("Any");

		public final String label;

		Whose(String label) {
			this.label = label;
		}
	}

	// -1 = no time limit
	public enum HideAfter {
		@SerializedName("entering")
		ENTERING("Entering", -1),
		@SerializedName("30s")
		S30("30s", 30_000),
		@SerializedName("60s")
		S60("60s", 60_000),
		@SerializedName("never")
		NEVER("Never", -1);

		public final String label;
		public final long millis;

		HideAfter(String label, long millis) {
			this.label = label;
			this.millis = millis;
		}
	}

	// sets line, box, beam + label looks. text, from + show stay. display choices from mockup v2
	public enum Preset {
		SUBTLE("Subtle", true, 0x80FFFFFF, 1, LineStyle.DOTTED, true, 0xFFFFFF, 0x00FFFFFF, 1, false, 0x40FFFFFF, 30, true, LabelSize.NORMAL,
				0x00000000),
		CLEAR("Clear", true, 0xD955FFFF, 2, LineStyle.SOLID, true, 0x55FFFF, 0x3355FFFF, 2, false, 0x4055FFFF, 30, true, LabelSize.NORMAL,
				0x80000000),
		LOUD("Loud", true, 0xFFFFAA00, 4, LineStyle.DASHED, true, 0xFFAA00, 0x59FFAA00, 4, true, 0x66FFAA00, 40, true, LabelSize.LARGE,
				0x80000000);

		public final String label;
		private final boolean line;
		private final int lineColor;
		private final int lineWidth;
		private final LineStyle lineStyle;
		private final boolean box;
		private final int boxColor;
		private final int boxFill;
		private final int boxWidth;
		private final boolean beam;
		private final int beamColor;
		private final int beamHeight;
		private final boolean labelOn;
		private final LabelSize labelSize;
		private final int labelBacking;

		Preset(String label, boolean line, int lineColor, int lineWidth, LineStyle lineStyle, boolean box, int boxColor, int boxFill, int boxWidth,
				boolean beam, int beamColor, int beamHeight, boolean labelOn, LabelSize labelSize, int labelBacking) {
			this.label = label;
			this.line = line;
			this.lineColor = lineColor;
			this.lineWidth = lineWidth;
			this.lineStyle = lineStyle;
			this.box = box;
			this.boxColor = boxColor;
			this.boxFill = boxFill;
			this.boxWidth = boxWidth;
			this.beam = beam;
			this.beamColor = beamColor;
			this.beamHeight = beamHeight;
			this.labelOn = labelOn;
			this.labelSize = labelSize;
			this.labelBacking = labelBacking;
		}

		public PortalSettings look(PortalSettings settings) {
			return new PortalSettings(settings.show, line, Format.hexArgb(lineColor), lineWidth, lineStyle, settings.lineFrom, box,
					Format.hex(boxColor), Format.hexArgb(boxFill), boxWidth, beam, Format.hexArgb(beamColor), beamHeight, labelOn,
					settings.labelText, labelSize, Format.hexArgb(labelBacking), settings.whose, settings.hideAfter);
		}
	}

	// missing or weird = default
	public PortalSettings repaired() {
		PortalSettings d = DEFAULTS;
		return new PortalSettings(show == null ? d.show : show, line == null ? d.line : line, argbOr(lineColor, d.lineColor),
				clamp(lineWidth, d.lineWidth, MIN_WIDTH, MAX_WIDTH), lineStyle == null ? d.lineStyle : lineStyle,
				lineFrom == null ? d.lineFrom : lineFrom, box == null ? d.box : box, Format.rgb(boxColor) == null ? d.boxColor : boxColor.toUpperCase(Locale.ROOT),
				argbOr(boxFill, d.boxFill), clamp(boxWidth, d.boxWidth, MIN_WIDTH, MAX_WIDTH), beam == null ? d.beam : beam,
				argbOr(beamColor, d.beamColor), clamp(beamHeight, d.beamHeight, MIN_BEAM, MAX_BEAM), label == null ? d.label : label,
				labelText == null ? d.labelText : labelText.length() > MAX_TEXT ? labelText.substring(0, MAX_TEXT) : labelText,
				labelSize == null ? d.labelSize : labelSize, argbOr(labelBacking, d.labelBacking), whose == null ? d.whose : whose,
				hideAfter == null ? d.hideAfter : hideAfter);
	}

	// upper case, so a hand edit still matches its preset
	private static String argbOr(String value, String fallback) {
		return Format.argb(value) == null ? fallback : value.toUpperCase(Locale.ROOT);
	}

	private static int clamp(Integer value, int fallback, int min, int max) {
		return value == null ? fallback : Math.clamp(value, min, max);
	}

	// null = own look
	public Preset preset() {
		for (Preset preset : Preset.values()) {
			if (preset.look(this).equals(this)) return preset;
		}
		return null;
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

	// one field at a time from the panel
	public static final class Edit {
		public boolean show;
		public boolean line;
		public int lineColor;
		public int lineWidth;
		public LineStyle lineStyle;
		public From lineFrom;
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
		public HideAfter hideAfter;

		private Edit(PortalSettings s) {
			show = s.show;
			line = s.line;
			lineColor = s.lineArgb();
			lineWidth = s.lineWidth;
			lineStyle = s.lineStyle;
			lineFrom = s.lineFrom;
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
			hideAfter = s.hideAfter;
		}

		private PortalSettings done() {
			return new PortalSettings(show, line, Format.hexArgb(lineColor), lineWidth, lineStyle, lineFrom, box, Format.hex(boxColor),
					Format.hexArgb(boxFill), boxWidth, beam, Format.hexArgb(beamColor), beamHeight, label, labelText, labelSize,
					Format.hexArgb(labelBacking), whose, hideAfter).repaired();
		}
	}
}
