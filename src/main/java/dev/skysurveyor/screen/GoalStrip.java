package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.UpgradeRow;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ProgressionCells.BUTTON_PAD;
import static dev.skysurveyor.screen.ProgressionCells.ICON;
import static dev.skysurveyor.screen.ProgressionCells.PAD;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;

// the goal over the upgrade list: its bar, coins and time left
final class GoalStrip {
	@FunctionalInterface
	interface Icons {
		UIComponent icon(String id, String name, int size);
	}

	private static final int STRIP = 23;
	private static final int STRIP_GAP = 7;
	private static final int BAR_WIDE = 180;
	private static final int BAR_MIN = 30;
	private static final int BAR_HEIGHT = 6;
	private static final int BAR_TRACK = 0x1CFFFFFF;
	private static final int BAR_FILL = 0xFFFFAA00;

	private GoalStrip() {
	}

	static String key() {
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal == null) return "";
		Goal.Status status = Surveyor.HUD.goal();
		return goal + " " + (status == null ? "" : String.join(" ", numbers(status)));
	}

	static FlowLayout of(Goal goal, ProgressionList.Result result, int width, Font font, Icons icons, Runnable cleared) {
		FlowLayout strip = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(STRIP));
		strip.surface(PANEL);
		strip.padding(Insets.horizontal(PAD));
		strip.gap(STRIP_GAP);
		strip.verticalAlignment(VerticalAlignment.CENTER);
		UpgradeRow row = result.row(goal.id());
		if (row == null) row = result.plain(goal.id());
		String name = row == null ? goal.id() : row.name();
		String icon = row == null ? null : row.icon();
		String iconName = row == null ? name : row.iconName();
		Goal.Status status = Surveyor.HUD.goal();
		String[] numbers = status == null ? null : numbers(status);
		String have = numbers == null ? ProgressionText.NONE : numbers[0];
		String time = numbers == null ? "" : numbers[1];
		String word = "§7Goal";
		String clear = "Clear goal";
		int kids = time.isEmpty() ? 6 : 7;
		int fixed = 2 * PAD + font.width(word) + ICON + font.width(have) + font.width(time) + 1 + font.width(clear) + BUTTON_PAD;
		int room = width - fixed - STRIP_GAP * (kids - 1);
		int bar = Math.min(BAR_WIDE, room - font.width("§f" + name) - STRIP_GAP);
		if (bar < BAR_MIN) bar = room - STRIP_GAP - 40 >= BAR_MIN ? BAR_MIN : 0;
		int nameRoom = room - (bar > 0 ? bar + STRIP_GAP : 0);
		strip.child(label(word));
		strip.child(icons.icon(icon, iconName, ICON));
		strip.child(label(ScreenParts.clip(font, "§f" + name, nameRoom)));
		if (bar > 0) strip.child(bar(bar, status == null || status.fraction() == null ? 0 : status.fraction()));
		strip.child(label(have));
		if (!time.isEmpty()) strip.child(label(time));
		strip.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		strip.child(PackButton.sized(clear, BUTTON_PAD, b -> Guard.run("progression clear goal", () -> {
			Surveyor.PROGRESSION.clearGoal();
			cleared.run();
		})));
		return strip;
	}

	private static String[] numbers(Goal.Status status) {
		if (status.price() == null) return new String[] {ProgressionText.NONE, ""};
		String have = ProgressionText.GOLD + ProgressionText.price(status.have()) + "§7 / " + ProgressionText.price(status.price());
		Long millis = status.timeLeftMillis();
		String time = status.reached() ? "§aReached" : millis == null ? "" : "§f" + ProgressionText.hours(millis / 3_600_000.0) + "§7 left";
		return new String[] {have, time};
	}

	private static FlowLayout bar(int width, double fill) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(BAR_HEIGHT));
		bar.surface((graphics, c) -> {
			graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), BAR_TRACK);
			graphics.fill(c.x(), c.y(), c.x() + (int) Math.round(c.width() * fill), c.y() + c.height(), BAR_FILL);
		});
		return bar;
	}
}
