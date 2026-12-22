package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.screen.HoverFlow;
import dev.skysurveyor.screen.JournalScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class StatsShots {
	static void perScale(ClientGameTestContext context, int scale) {
		openJournal(context);
		clickButton(context, "Stats");
		context.waitTicks(10);
		context.takeScreenshot("stats-scale" + scale);
		pageBar(context, "stats", scale);
		helpShot(context, "stats-help-scale" + scale);
		if (has(context, label("Vanguard drystreak"))) {
			reveal(context, label("Vanguard drystreak"), "last pb row");
			parkCursor(context);
			context.waitTicks(5);
			context.takeScreenshot("stats-pb-list-scale" + scale);
		} else {
			skip("stats-pb-list-scale" + scale);
		}
		click(context, button("Edit"), "Edit");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-edit-scale" + scale);
		click(context, button("+ Add PB"), "+ Add PB");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-new-scale" + scale);
		clickButton(context, "Cancel");
		context.waitTicks(5);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
	}

	static void extras(ClientGameTestContext context) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		clickButton(context, "Stats");
		context.waitTicks(10);
		hover(context, label("Coins"), "Coins total");
		shot(context, "stats-coins-tip-scale2");
		context.getInput().holdShift();
		context.waitTicks(5);
		shot(context, "stats-coins-shift-scale2");
		context.getInput().releaseShift();
		hover(context, label("Time shafting"), "Time shafting");
		shot(context, "stats-time-tip-scale2");
		maybeHover(context, label("Coins / h"), "stats-per-hour-tip-scale2");
		maybeHover(context, label("Mined gems"), "stats-source-tip-scale2");
		maybeHover(context, label("Keys"), "stats-source-cost-tip-scale2");
		maybeHover(context, label("Campfires"), "stats-campfires-hover-scale2");
		maybeHover(context, label("Efficiency"), "stats-efficiency-tip-scale2");
		hover(context, label("Lapis"), "Lapis corpses");
		shot(context, "stats-corpse-tip-scale2");
		maybeHover(context, label("Corpses looted"), "stats-corpse-share-tip-scale2");
		maybeHover(context, label("Pristine"), "stats-pristine-tip-scale2");
		maybeHover(context, sibling(up(label("Time shafting"), 1), 1), "stats-time-split-tip-scale2");
		maybeHover(context, nthLabel("Jade", 0), "stats-type-efficiency-tip-scale2");
		maybeHover(context, nthLabel("Jade", 1), "stats-type-coins-tip-scale2");
		maybeHover(context, nthLabel("Jade", 2), "stats-type-tip-scale2");
		maybeHover(context, nthLabel("Peridot", 0), "stats-type-layouts-efficiency-tip-scale2");
		maybeHover(context, nthLabel("Peridot", 1), "stats-type-layouts-coins-tip-scale2");
		maybeHover(context, nthLabel("Peridot", 2), "stats-type-layouts-tip-scale2");
		hover(context, label("Gems / shaft"), "Gems PB");
		shot(context, "stats-pb-hover-scale2");

		hover(context, label("Range"), "range word");
		shot(context, "stats-range-tip-scale2");
		hover(context, button("Since patch 0.27.3"), "since patch chip");
		shot(context, "stats-range-chip-tip-scale2");
		click(context, button("Last 7 days"), "Last 7 days chip");
		context.waitTicks(10);
		context.takeScreenshot("stats-range-next-scale2");
		click(context, button("All-time"), "All-time chip");
		context.waitTicks(10);

		hover(context, tallestBar(), "chart bar");
		shot(context, "stats-chart-bar-scale2");
		hover(context, label("Avg spawn per session"), "chart title");
		shot(context, "stats-chart-legend-scale2");
		hover(context, child(child(up(label("Avg spawn per session"), 1), 1), 1), "line chip");
		shot(context, "stats-chart-cycler-tip-scale2");
		click(context, child(child(up(label("Avg spawn per session"), 1), 1), 1), "line chip");
		context.waitTicks(10);
		context.takeScreenshot("stats-chart-line-scale2");
		hover(context, tallestBar(), "line chart point");
		shot(context, "stats-chart-line-hover-scale2");
		click(context, child(child(up(label("Avg spawn per session"), 1), 1), 0), "bars chip");
		context.waitTicks(10);

		click(context, label("Gems / shaft"), "Gems PB");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-open-scale2");
		clickButton(context, "‹ Stats");
		context.waitTicks(10);

		click(context, button("Edit"), "Edit");
		context.waitTicks(10);
		hover(context, label("Gems / shaft"), "pb edit row");
		shot(context, "stats-pb-edit-hover-scale2");
		hover(context, label("×"), "pb remove");
		shot(context, "stats-pb-remove-tip-scale2");
		if (has(context, button("Reset"))) {
			click(context, button("Reset"), "pb reset");
			context.waitTicks(10);
			maybeHover(context, button("Really reset?"), "stats-pb-reset-armed-scale2");
		} else {
			skip("stats-pb-reset-armed (default pb list)");
		}
		click(context, label("Gems / shaft"), "pb edit row");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-builder-edit-scale2");
		click(context, button("Gems / shaft ▾"), "value dropdown");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-dropdown-value-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		click(context, button("Any ▾"), "shaft dropdown");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-dropdown-shaft-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		click(context, first(TextBoxComponent.class), "pb name field");
		context.getInput().typeChars("My best gems");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-builder-named-scale2");
		clickButton(context, "Cancel");
		context.waitTicks(5);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
	}

	private static Finder tallestBar() {
		return r -> {
			List<UIComponent> bars = new ArrayList<>();
			allOf(r, HoverFlow.Box.class, bars);
			return bars.stream().max(Comparator.comparingInt(UIComponent::height)).orElse(null);
		};
	}
}
