package dev.skysurveyor.gametest;

import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class FreshShots {
	static void run(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(SurveyorScreen::new);
			context.waitTicks(20);
			context.takeScreenshot("journal-scale" + scale);
			clickButton(context, "Stats");
			context.waitTicks(10);
			context.takeScreenshot("stats-scale" + scale);
			clickButton(context, "Calculator");
			context.waitTicks(20);
			context.takeScreenshot("guide-fresh-scale" + scale);
			clickButton(context, "Upgrades");
			UpgradeShots.rowsBuilt(context);
			context.takeScreenshot("progression-fresh-scale" + scale);
			clickButton(context, "HOTM");
			context.waitTicks(10);
			context.takeScreenshot("hotm-fresh-scale" + scale);
		}
		firstTimeShots(context);
		for (int scale : SCALES) {
			setScale(context, scale);
			openHudEditor(context);
			context.takeScreenshot("hud-editor-scale" + scale);
			placeShots(context, "hud-editor", scale);
		}
		setScale(context, 2);
		openHudEditor(context);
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
		openHudEditor(context);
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
		openSettings(context, "Coins");
		context.takeScreenshot("settings-scale2");
		openSettings(context, "In a shaft");
		context.takeScreenshot("settings-shaft-scale2");
		openHudEditor(context);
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
		openUpgrades(context);
		UpgradeShots.rowsBuilt(context);
		parkCursor(context);
		context.takeScreenshot("progression-fresh-some-scale2");
		if (has(context, label("Pays back"))) throw new AssertionError("the list shows w/ menus left to read");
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
		openUpgrades(context);
		UpgradeShots.rowsBuilt(context);
		parkCursor(context);
		context.takeScreenshot("progression-fresh-done-scale2");
		if (!has(context, label("Pays back"))) throw new AssertionError("every menu read and still no list");
		if (!context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().synced())) throw new AssertionError("not saved as synced");
		context.setScreen(() -> null);
	}

	private static void openUpgrades(ClientGameTestContext context) {
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		clickButton(context, "Upgrades");
	}
}
