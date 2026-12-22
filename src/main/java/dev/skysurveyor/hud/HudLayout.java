package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import dev.skysurveyor.hud.HudValue.Range;

public final class HudLayout {
	public static final int VERSION = 3;
	public static final int MARGIN = 4;
	public static final float MIN_SCALE = 0.5f;
	public static final float MAX_SCALE = 2;
	public static final String TOAST_ID = "toast";
	public static final String ALERTS_ID = "alerts";
	public static final String ENTRY_TITLE_ID = "entryTitle";
	public static final String SHAFT_COLOR = "shaft";
	public static final int DEFAULT_ROWS = 5;
	static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	static final int MAX_BOXES = 100;
	static final int MAX_LINES = 100;
	static final int MAX_RULES = 100;
	static final int MAX_TEXT = 1000;
	public static final String COLOR_CODES = HudColor.CODES;
	public static final int[] COLOR_RGB = HudColor.RGB;

	enum Visibility {
		ALWAYS, MINES, IN_SHAFT, OUTSIDE_SHAFT
	}

	public enum Anchor {
		START, MIDDLE, END;

		public static Anchor ofEdge(double edge) {
			return edge == 0 ? START : edge == 1 ? END : MIDDLE;
		}

		public static Anchor forPosition(int start, int size, int screen) {
			double middle = start + size / 2.0;
			return middle < screen / 3.0 ? START : middle > screen * 2 / 3.0 ? END : MIDDLE;
		}

		public int start(int offset, int size, int screen) {
			return clamp(startIn(offset, size, MARGIN, screen - 2 * MARGIN), size, screen);
		}

		public int offset(int start, int size, int screen) {
			return offsetIn(start, size, MARGIN, screen - 2 * MARGIN);
		}

		public int startIn(int offset, int size, int spanStart, int spanLength) {
			return switch (this) {
				case START -> spanStart + offset;
				case MIDDLE -> spanStart + centred(size, spanLength) + offset;
				case END -> spanStart + spanLength - size - offset;
			};
		}

		public int offsetIn(int start, int size, int spanStart, int spanLength) {
			return switch (this) {
				case START -> start - spanStart;
				case MIDDLE -> start - spanStart - centred(size, spanLength);
				case END -> spanStart + spanLength - size - start;
			};
		}

		public static int clamp(int start, int size, int screen) {
			return Math.max(MARGIN, Math.min(start, screen - MARGIN - size));
		}

		private static int centred(int size, int span) {
			return (int) Math.round((span - size) / 2.0);
		}
	}

	public enum Background {
		NONE, DARK, FRAME
	}

	public enum Align {
		LEFT, CENTER, RIGHT
	}

	public static final class Line {
		public String value;
		public String prefix;
		public String labelColor;
		public String valueColor;
		public boolean shown = true;
		public int format;
		public Range range;
		public boolean advanced;
		public String text;
		public boolean readyRule;
		public List<ColorRule> rules;
		public Boolean dashOutside;
		public List<String> colorRules;
		public String target;
		public String showAs;
		public Integer rows;
		public Boolean hideAmounts;
		// not used any more, kept so a hud.json that has it loads unchanged
		public Boolean hideBars;
		public Boolean hideSpent;
		public String view;

		public Line() {
		}

		public Line(HudValue value) {
			this(value, null, true, value.defaultFormat());
		}

		Line(HudValue value, String prefix, boolean shown, int format) {
			this.value = value.id();
			this.range = value.defaultRange();
			this.prefix = prefix == null ? value.defaultPrefix(range) : prefix;
			this.shown = shown;
			this.format = format;
			// not in Line(): gson starts from there, so old lines without a colour would get this one
			this.valueColor = value.defaultColor();
			if (value.pinsTarget()) this.target = value.defaultTarget();
		}

		public static Line of(HudValue.Period period) {
			Line line = new Line(period.value());
			if (period.range() != null) line.setRange(period.range());
			return line;
		}

		public HudValue.Period period() {
			HudValue value = hudValue();
			return value == null ? null : value.period(range());
		}

		public void setPeriod(HudValue.Period period) {
			HudValue old = hudValue();
			if (old == null) return;
			HudValue now = period.value();
			if (now == old) {
				if (period.range() != null) setRange(period.range());
				return;
			}
			if (old.isDefaultPrefix(prefix)) prefix = now.defaultPrefix(period.range(), target);
			if (now.kind() != old.kind()) format = 0;
			if (Objects.equals(valueColor, old.defaultColor(target()))) valueColor = now.defaultColor(target);
			value = now.id();
			range = period.range();
		}

		// lines from before ranges have null, left like that so loading does not change the file
		public Range range() {
			HudValue value = hudValue();
			if (value == null) return range;
			return value.hasRange(range) ? range : value.defaultRange();
		}

		public String target() {
			HudValue value = hudValue();
			return value == null ? target : value.targetOrDefault(target);
		}

		public void setTarget(String target) {
			HudValue value = hudValue();
			if (value == null) return;
			if (value.isDefaultPrefix(prefix)) prefix = value.defaultPrefix(range(), target);
			if (Objects.equals(valueColor, value.defaultColor(target()))) valueColor = value.defaultColor(target);
			this.target = !value.pinsTarget() && target.equals(value.defaultTarget()) ? null : target;
		}

		public int rowsOrDefault() {
			return rows == null ? DEFAULT_ROWS : Math.max(0, rows);
		}

		public DropsView dropsView() {
			for (DropsView v : DropsView.values()) {
				if (v.saved != null && v.saved.equals(view)) return v;
			}
			return DropsView.ITEMS;
		}

		public void dropsView(DropsView v) {
			view = v.saved;
		}

		public boolean dash() {
			return Boolean.TRUE.equals(dashOutside);
		}

		public void setRange(Range range) {
			HudValue value = hudValue();
			if (value != null && value.isDefaultPrefix(prefix)) {
				prefix = value.defaultPrefix(range, target());
			}
			this.range = range;
		}

		public HudValue hudValue() {
			return HudValue.byId(value);
		}

		public ShowAs showAs() {
			HudValue value = hudValue();
			if (value == null || value.graph(range()) == HudValue.Graph.NONE) return ShowAs.TEXT;
			for (ShowAs as : ShowAs.values()) {
				if (as.saved != null && as.saved.equals(showAs)) return as;
			}
			return ShowAs.TEXT;
		}

		public void showAs(ShowAs as) {
			showAs = as.saved;
		}

		public boolean advancedMode() {
			return advanced || oldRules();
		}

		private boolean oldRules() {
			return !advanced && colorRules == null && (rules != null || readyRule);
		}

		public String advancedText(Box box) {
			return oldRules() || text == null ? HudBoxText.basicText(box, this) : text;
		}

		public List<String> advancedRules() {
			if (colorRules != null) return colorRules;
			if (rules == null && !readyRule) return List.of();
			return HudRules.fromOld(hudValue(), HudBoxText.ruleRange(this), rules, readyRule);
		}

		public void settle(Box box) {
			boolean old = oldRules();
			String start = advancedText(box);
			List<String> typed = colorRules != null || rules != null || readyRule ? advancedRules()
					: advancedMode() ? List.of() : HudRules.preset(hudValue());
			text = start;
			colorRules = new ArrayList<>(typed);
			rules = null;
			readyRule = false;
			if (old) advanced = true;
		}

		public void resetAdvanced(Box box) {
			text = HudBoxText.basicText(box, this);
			colorRules = new ArrayList<>(HudRules.preset(hudValue()));
			rules = null;
			readyRule = false;
		}
	}

	public enum ShowAs {
		TEXT(null),
		BOTH("both"),
		GRAPH("graph");

		// what hud.json has, never rename one
		private final String saved;

		ShowAs(String saved) {
			this.saved = saved;
		}
	}

	public enum DropsView {
		ITEMS(null),
		SOURCES("sources"),
		BOTH("both");

		// what hud.json has, never rename one
		private final String saved;

		DropsView(String saved) {
			this.saved = saved;
		}
	}

	public static final class ColorRule {
		public enum When {
			OVER, UNDER
		}

		public When when = When.OVER;
		public double value; // seconds for times
		public String than;
		public String color = "c";
	}

	public static final class Box {
		public String id;
		public String title = "";
		public boolean showTitle;
		public boolean showInShaft = true;
		public boolean showInMines = true;
		public boolean showElsewhere;
		public Background background = Background.DARK;
		public float scale = 1;
		public Align align = Align.LEFT;
		public String labelColor = "7";
		public String valueColor = "f";
		public boolean labelBold;
		public boolean valueBold;
		public Anchor anchorX = Anchor.START;
		public Anchor anchorY = Anchor.START;
		// inwards from the edge for START and END, right or down from the centre for MIDDLE
		public int offsetX;
		public int offsetY;
		public List<Line> lines = new ArrayList<>();
		// only read from older files, HudRepair converts them and nulls them so they are never written
		Float x;
		Float y;
		Visibility visibility;
		public String titleColor;
		public Boolean titleBold;
		public Boolean hint;
		public String stickTo;
		public HudPlace.Side stickSide;
		// the own spot on the axis that follows the other box, for when that box is gone
		public Anchor freeAnchor;
		public Integer freeOffset;

		public String titleColorOrDefault() {
			return titleColor != null ? titleColor : "e";
		}

		public boolean hint() {
			return hint != null && hint;
		}

		public boolean titleBoldOrDefault() {
			return titleBold != null && titleBold;
		}

		public boolean visible(boolean inMines, boolean inShaft) {
			return inShaft ? showInShaft : inMines ? showInMines : showElsewhere;
		}

		public void moveLine(int from, int gap) {
			if (from < 0 || from >= lines.size() || gap < 0 || gap > lines.size()) return;
			Line line = lines.remove(from);
			lines.add(gap > from ? gap - 1 : gap, line);
		}
	}

	public record Preset(String name, String description, Supplier<Box> box) {
	}

	public int version = VERSION;
	public List<Box> boxes = new ArrayList<>();
	public Box toast;
	public Box alerts;
	public Box entryTitle;
	transient int cutParts;

	public boolean isFirstStart() {
		String json = toJson();
		HudLayout first = firstStart();
		if (json.equals(first.toJson())) return true;
		// opening the editor drops the hints, that alone is no change by the player
		first.dropHints();
		return json.equals(first.toJson());
	}

	public boolean dropHints() {
		boolean had = false;
		for (Box box : boxes) {
			had |= box.hint();
			box.hint = null;
		}
		return had;
	}

	public Box toastOrDefault() {
		return toast != null ? toast : HudDefaults.toast();
	}

	public static boolean isSpot(Box box) {
		return box != null && (TOAST_ID.equals(box.id) || ALERTS_ID.equals(box.id) || ENTRY_TITLE_ID.equals(box.id));
	}

	public String toJson() {
		return GSON.toJson(this);
	}

	public int cutParts() {
		return cutParts;
	}

	public static HudLayout fromJson(String json) {
		return HudRepair.read(json);
	}

	public static HudLayout defaults() {
		return HudDefaults.layout();
	}

	public static HudLayout firstStart() {
		return HudDefaults.firstStart();
	}

	public static Box defaultToast() {
		return HudDefaults.toast();
	}

	public static List<Preset> presets() {
		return HudDefaults.presets();
	}

	public static int colorIndex(String code) {
		return HudColor.index(code);
	}

	public static int argb(String code) {
		return HudColor.argb(code);
	}
}
