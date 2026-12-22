package dev.skysurveyor.gametest;

import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.screen.SettingsScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class FreshShots {
	static void run(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			context.takeScreenshot("journal-scale" + scale);
			clickButton(context, "Stats");
			context.waitTicks(10);
			context.takeScreenshot("stats-scale" + scale);
			clickCalculator(context);
			context.waitTicks(20);
			context.takeScreenshot("guide-fresh-scale" + scale);
			hoverLabel(context, STARTING);
			context.waitTicks(5);
			context.takeScreenshot("guide-fresh-tip-scale" + scale);
			parkCursor(context);
			if (scale == 2) {
				clickButton(context, "Your numbers");
				context.waitTicks(5);
				clickButton(context, "Tracked ▾");
				context.waitTicks(5);
				context.takeScreenshot("guide-gem-list-scale" + scale);
				click(context, inList("Peridot"), "Peridot");
				context.waitTicks(20);
				hoverLabel(context, "Shafts of your spawn gem");
				context.waitTicks(5);
				context.takeScreenshot("guide-fresh-gem-scale" + scale);
				clickButton(context, "Peridot ▾");
				context.waitTicks(5);
				click(context, inList("Tracked"), "Tracked");
				context.waitTicks(20);
				clickButton(context, "Shafts");
				parkCursor(context);
			}
			clickButton(context, "Progression");
			ProgressionShots.rowsBuilt(context);
			parkCursor(context);
			context.takeScreenshot("progression-fresh-scale" + scale);
			clickButton(context, "Overview");
			context.waitTicks(10);
		}
		firstTimeShots(context);
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
			context.waitTicks(10);
			context.takeScreenshot("hud-editor-scale" + scale);
			placeShots(context, "hud-editor", scale);
		}
		setScale(context, 2);
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-click-elsewhere-scale2");
		place(context, false, true);
		clickLabel(context, "HUD");
		context.waitTicks(5);
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-click-shaft-scale2");
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-click-through-scale2");
		place(context, null, null);
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		place(context, false, true);
		clickBox(context, "shaft");
		context.waitTicks(10);
		context.takeScreenshot("hud-shaft-box-scale2");
		clickButton(context, "+ Add line");
		context.waitTicks(10);
		reveal(context, label("Shaft name"), "Shaft name");
		hoverLabel(context, "Shaft name");
		context.waitTicks(5);
		context.takeScreenshot("hud-add-line-shaft-name-scale2");
		parkCursor(context);
		reveal(context, label("Pickaxe ability"), "Pickaxe ability");
		hoverLabel(context, "Pickaxe ability");
		context.waitTicks(5);
		context.takeScreenshot("hud-add-line-ability-scale2");
		clickLabel(context, "Pickaxe ability");
		context.waitTicks(10);
		parkCursor(context);
		context.takeScreenshot("hud-ability-line-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		place(context, null, null);
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		context.takeScreenshot("settings-scale2");
		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		context.takeScreenshot("settings-shaft-scale2");
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickButton(context, "+ Preset");
		context.waitTicks(5);
		context.takeScreenshot("hud-preset-scale2");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		clickBox(context, null);
		context.waitTicks(10);
		context.takeScreenshot("hud-edit-box-scale2");
	}

	private static void firstTimeShots(ClientGameTestContext context) {
		setScale(context, 2);
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			gear.slot("menu.cloak", null, now);
			gear.loadoutsRead(now);
			gear.page(Gear.PETS, 1, 3, List.of(), now);
		});
		context.setScreen(JournalScreen::onProgression);
		ProgressionShots.rowsBuilt(context);
		parkCursor(context);
		context.takeScreenshot("progression-fresh-some-scale2");
		if (has(context, ProgressionShots.menuBar())) throw new AssertionError("the list shows w/ menus left to read");
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			for (int page = 1; page <= 3; page++) gear.page(Gear.PETS, page, 3, List.of(), now);
			gear.page(Gear.ACCESSORIES, 1, 1, List.of(), now);
			gear.page(Gear.ATTRIBUTES, 1, 1, List.of(), now);
			gear.page(Gear.LEVELS, Gear.LEVELS_ESSENCE, 2, List.of(), now);
			gear.page(Gear.LEVELS, Gear.LEVELS_CONSUMED, 2, List.of(), now);
			gear.tree("test", true, Map.of(), true, true, now);
		});
		context.setScreen(JournalScreen::onProgression);
		ProgressionShots.rowsBuilt(context);
		parkCursor(context);
		context.takeScreenshot("progression-fresh-done-scale2");
		if (!has(context, ProgressionShots.menuBar())) throw new AssertionError("every menu read and still no list");
		if (!context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().synced())) throw new AssertionError("not saved as synced");
		clickButton(context, "Overview");
		context.waitTicks(10);
	}
}
