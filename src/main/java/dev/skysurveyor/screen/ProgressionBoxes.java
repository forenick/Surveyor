package dev.skysurveyor.screen;

import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.util.FocusHandler;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudFormat;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.Upgrades;

// what a player types about an upgrade: its level, or the coins saved for the goal
final class ProgressionBoxes {
	private static final int HEIGHT = 16;
	private static final int LEVEL = 30;
	private static final int SAVED = 48;

	private TextBoxComponent levelBox;
	private String levelFor;
	private String levelCommitted;
	private boolean refocusLevel;
	private TextBoxComponent savedBox;
	private String savedCommitted;

	void reset() {
		levelBox = null;
		levelFor = null;
		savedBox = null;
	}

	TextBoxComponent level(String id, long now) {
		levelBox = UIComponents.textBox(Sizing.fixed(LEVEL));
		levelBox.verticalSizing(Sizing.fixed(HEIGHT));
		levelBox.setMaxLength(3);
		Integer level = Owned.of(Upgrades.current(), Surveyor.PROGRESSION.gear()).level(id, now);
		levelCommitted = level == null ? "" : Integer.toString(level);
		levelBox.text(levelCommitted);
		levelFor = id;
		return levelBox;
	}

	TextBoxComponent saved(Goal goal) {
		savedBox = UIComponents.textBox(Sizing.fixed(SAVED));
		savedBox.verticalSizing(Sizing.fixed(HEIGHT));
		savedBox.setMaxLength(14);
		savedCommitted = goal.saved() > 0 ? HudFormat.thresholdText(HudValue.Kind.COINS, goal.saved()) : "";
		savedBox.text(savedCommitted);
		return savedBox;
	}

	boolean typing() {
		return levelBox != null && levelBox.isFocused() || savedBox != null && savedBox.isFocused();
	}

	// Caxton cancels onValueChange, so owo's onChanged never fires: poll the text
	void poll() {
		pollSaved();
		if (levelBox == null || levelFor == null) return;
		String text = levelBox.getValue().strip();
		if (text.equals(levelCommitted)) return;
		ProgressionList.Result result = Surveyor.PROGRESSION_ROWS.result();
		Integer tiers = tiers(result, levelFor);
		Integer level = parseLevel(text, tiers);
		if (level == null) return;
		levelCommitted = text;
		Surveyor.PROGRESSION.mark(levelFor, level - 1);
	}

	private void pollSaved() {
		if (savedBox == null) return;
		String text = savedBox.getValue().strip();
		if (text.equals(savedCommitted)) return;
		Double coins = parseCoins(text);
		if (coins == null) return;
		savedCommitted = text;
		Surveyor.PROGRESSION.goalSaved(coins);
	}

	static Double parseCoins(String text) {
		if (text.isEmpty()) return 0.0;
		Double coins = HudFormat.parseThreshold(HudValue.Kind.COINS, text);
		return coins == null || coins < 0 ? null : coins;
	}

	static Integer parseLevel(String text, Integer tiers) {
		if (tiers == null || text.isEmpty()) return null;
		try {
			int level = Integer.parseInt(text);
			return level < 0 || level > tiers ? null : level;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Integer tiers(ProgressionList.Result result, String id) {
		Row row = result.row(id);
		if (row != null) return row.upgrade().tiers().size();
		Plain plain = result.plain(id);
		return plain == null ? null : plain.upgrade().tiers().size();
	}

	void focusLevel() {
		refocusLevel = true;
	}

	void refocus(FocusHandler focus) {
		if (!refocusLevel || levelBox == null || focus == null) return;
		refocusLevel = false;
		focus.focus(levelBox, UIComponent.FocusSource.KEYBOARD_CYCLE);
	}
}
