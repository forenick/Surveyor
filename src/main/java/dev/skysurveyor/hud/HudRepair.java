package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonParseException;

import dev.skysurveyor.hud.HudLayout.Align;
import dev.skysurveyor.hud.HudLayout.Anchor;
import dev.skysurveyor.hud.HudLayout.Background;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.ColorRule;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudLayout.Visibility;

final class HudRepair {
	private HudRepair() {
	}

	static HudLayout read(String json) {
		HudLayout layout = HudLayout.GSON.fromJson(json, HudLayout.class);
		if (layout == null || layout.boxes == null) throw new JsonParseException("No boxes in the HUD file");
		layout.boxes.removeIf(box -> box == null);
		layout.cutParts += cut(layout.boxes, HudLayout.MAX_BOXES);
		Set<String> ids = new HashSet<>();
		ids.add(HudLayout.TOAST_ID);
		ids.add(HudLayout.ALERTS_ID);
		ids.add(HudLayout.ENTRY_TITLE_ID);
		layout.cutParts += repairSpot(layout.toast, HudLayout.TOAST_ID);
		layout.cutParts += repairSpot(layout.alerts, HudLayout.ALERTS_ID);
		layout.cutParts += repairSpot(layout.entryTitle, HudLayout.ENTRY_TITLE_ID);
		// a new id may not be one that a later box has, or what sticks to that box follows the wrong one
		Set<String> taken = new HashSet<>();
		for (Box box : layout.boxes) taken.add(box.id);
		for (Box box : layout.boxes) {
			layout.cutParts += repair(box);
			if (box.id == null || box.id.isBlank() || !ids.add(box.id)) {
				int n = 1;
				while (!taken.add("box" + n)) n++;
				String was = box.id;
				box.id = "box" + n;
				ids.add(box.id);
				// older versions let a box have these ids, what sticks to it has to follow the new one
				if (HudLayout.ALERTS_ID.equals(was) || HudLayout.ENTRY_TITLE_ID.equals(was)) {
					for (Box other : layout.boxes) if (was.equals(other.stickTo)) other.stickTo = box.id;
				}
			}
		}
		for (Box spot : new Box[] {layout.toast, layout.alerts, layout.entryTitle}) {
			if (spot != null) HudPlace.unlink(spot);
		}
		for (Box box : layout.boxes) {
			if (HudPlace.parent(box, layout.boxes) == null) HudPlace.unlink(box);
		}
		layout.version = HudLayout.VERSION;
		return layout;
	}

	private static int repairSpot(Box spot, String id) {
		if (spot == null) return 0;
		int cut = repair(spot);
		spot.id = id;
		return cut;
	}

	private static int repair(Box box) {
		int cut = 0;
		if (box.title == null) box.title = "";
		if (box.title.length() > HudLayout.MAX_TEXT) {
			box.title = cut(box.title);
			cut++;
		}
		if (box.visibility != null) convertVersion2(box);
		if (box.background == null) box.background = Background.DARK;
		if (box.align == null) box.align = Align.LEFT;
		if (!HudColor.isColor(box.labelColor)) box.labelColor = "7";
		if (!HudColor.isColor(box.valueColor)) box.valueColor = "f";
		if (box.titleColor != null && !HudColor.isColor(box.titleColor) && !HudLayout.SHAFT_COLOR.equals(box.titleColor)) box.titleColor = null;
		box.scale = clamp(box.scale == 0 ? 1 : box.scale, HudLayout.MIN_SCALE, HudLayout.MAX_SCALE);
		if (box.anchorX == null) box.anchorX = Anchor.START;
		if (box.anchorY == null) box.anchorY = Anchor.START;
		if (box.x != null || box.y != null) convertVersion1(box);
		if (box.lines == null) box.lines = new ArrayList<>();
		box.lines.removeIf(line -> line == null || line.hudValue() == null);
		cut += cut(box.lines, HudLayout.MAX_LINES);
		for (Line line : box.lines) cut += repair(line);
		return cut;
	}

	private static int repair(Line line) {
		int cut = 0;
		HudValue value = line.hudValue();
		if (line.prefix != null && line.prefix.length() > HudLayout.MAX_TEXT) {
			line.prefix = cut(line.prefix);
			cut++;
		}
		if (line.text != null && line.text.length() > HudLayout.MAX_TEXT) {
			line.text = cut(line.text);
			cut++;
		}
		if (!HudColor.isColor(line.labelColor)) line.labelColor = null;
		if (!HudColor.isColor(line.valueColor)) line.valueColor = null;
		int formats = HudFormat.options(value.kind()).size();
		if (line.format < 0 || line.format >= formats) line.format = 0;
		if (line.range != null && !value.hasRange(line.range)) line.range = value.defaultRange();
		if (line.target != null && !value.acceptsTarget(line.target)) line.target = null;
		if (line.prefix == null) line.prefix = value.defaultPrefix(line.range(), line.target());
		if (HudRules.preset(value).isEmpty()) line.readyRule = false;
		if (line.rules != null) {
			line.rules.removeIf(rule -> rule == null);
			cut += cut(line.rules, HudLayout.MAX_RULES);
			for (ColorRule rule : line.rules) {
				if (rule.when == null) rule.when = ColorRule.When.OVER;
				if (!HudColor.isColor(rule.color)) rule.color = "c";
				if (!Double.isFinite(rule.value)) rule.value = 0;
				if (rule.than != null && !HudBoxText.isLimitTag(rule.than, value)) rule.than = null;
			}
			if (line.rules.isEmpty() || !value.hasNumber()) line.rules = null;
		}
		if (line.advanced && line.text == null) line.advanced = false;
		if (line.colorRules != null) {
			line.colorRules.removeIf(rule -> rule == null);
			cut += cut(line.colorRules, HudLayout.MAX_RULES);
			for (int i = 0; i < line.colorRules.size(); i++) {
				if (line.colorRules.get(i).length() > HudLayout.MAX_TEXT) {
					line.colorRules.set(i, cut(line.colorRules.get(i)));
					cut++;
				}
			}
		}
		return cut;
	}

	private static int cut(List<?> list, int max) {
		if (list.size() <= max) return 0;
		int over = list.size() - max;
		list.subList(max, list.size()).clear();
		return over;
	}

	private static String cut(String text) {
		int end = Character.isHighSurrogate(text.charAt(HudLayout.MAX_TEXT - 1)) ? HudLayout.MAX_TEXT - 1 : HudLayout.MAX_TEXT;
		return text.substring(0, end);
	}

	private static void convertVersion2(Box box) {
		Visibility old = box.visibility;
		box.showInShaft = old != Visibility.OUTSIDE_SHAFT;
		box.showInMines = old != Visibility.IN_SHAFT;
		box.showElsewhere = old == Visibility.ALWAYS;
		box.visibility = null;
	}

	// x and y were fractions of any screen. 480x270 is 1080p at auto scale, others can be a few pixels off
	private static void convertVersion1(Box box) {
		float fx = clamp(box.x == null ? 0 : box.x, 0, 1);
		float fy = clamp(box.y == null ? 0 : box.y, 0, 1);
		box.anchorX = anchorOf(fx);
		box.offsetX = offsetOf(box.anchorX, fx, 480);
		box.anchorY = anchorOf(fy);
		box.offsetY = offsetOf(box.anchorY, fy, 270);
		box.x = null;
		box.y = null;
	}

	private static Anchor anchorOf(float fraction) {
		return fraction < 1 / 3f ? Anchor.START : fraction > 2 / 3f ? Anchor.END : Anchor.MIDDLE;
	}

	private static int offsetOf(Anchor anchor, float fraction, int screen) {
		int usable = screen - 2 * HudLayout.MARGIN;
		return Math.round(switch (anchor) {
			case START -> fraction * usable;
			case MIDDLE -> (fraction - 0.5f) * usable;
			case END -> (1 - fraction) * usable;
		});
	}

	private static float clamp(float value, float min, float max) {
		return Float.isNaN(value) ? min : Math.max(min, Math.min(max, value));
	}
}
