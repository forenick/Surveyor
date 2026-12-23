package dev.skysurveyor.gametest;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.looks.LiveLooks;
import dev.skysurveyor.settings.LooksSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class LooksShots {
	private static final LocalDate CHRISTMAS = LocalDate.of(2026, 12, 24);

	static void perScale(ClientGameTestContext context, TestSingleplayerContext world, int scale) {
		LiveLooks.today = () -> CHRISTMAS;
		sidebar(world);
		Map<String, Boolean> elsewhere = new HashMap<>();
		context.runOnClient(mc -> {
			HudLayout layout = Surveyor.HUD.layout();
			layout.boxes.forEach(box -> {
				elsewhere.put(box.id, box.showElsewhere);
				box.showElsewhere = true;
			});
			Surveyor.HUD.setLayout(layout);
		});
		context.setScreen(() -> null);
		for (LooksSettings.Style style : LooksSettings.Style.values()) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(s.looks().withStyle(style))));
			context.waitTicks(20);
			context.takeScreenshot("looks-" + style.name().toLowerCase(Locale.ROOT) + "-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(s.looks().withLook(LooksSettings.Look.OFF))));
		context.waitTicks(20);
		context.takeScreenshot("looks-off-scale" + scale);
		for (int boxes : new int[] { LooksSettings.MIN_BOXES, 100 }) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(s.looks().withBoxes(boxes))));
			context.waitTicks(5);
			context.takeScreenshot("looks-boxes-" + boxes + "-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(LooksSettings.DEFAULTS)));
		openHudEditor(context);
		context.takeScreenshot("looks-editor-scale" + scale);
		openSettings(context, "Looks");
		context.takeScreenshot("looks-settings-scale" + scale);
		hoverLabel(context, "Menu background");
		shot(context, "looks-background-scale" + scale);
		openDrop(context, "Highlight");
		shot(context, "looks-highlight-drop-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		hoverLabel(context, "Snowman moves");
		shot(context, "looks-help-scale" + scale);
		parkCursor(context);
		openDrop(context, "Colour");
		shot(context, "looks-colour-drop-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			HudLayout layout = Surveyor.HUD.layout();
			layout.boxes.forEach(box -> box.showElsewhere = elsewhere.getOrDefault(box.id, box.showElsewhere));
			Surveyor.HUD.setLayout(layout);
		});
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar");
		LiveLooks.today = () -> NOT_DECEMBER;
	}

	private static void sidebar(TestSingleplayerContext world) {
		world.getServer().runCommand("scoreboard objectives add sv dummy \"SKYBLOCK\"");
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar sv");
		String[] lines = { "Glacite_Mineshafts", "Purse:_58,213,004", "Bits:_1,204", "Cold:_-12", "Corpses:_2", "www.hypixel.net" };
		for (int i = 0; i < lines.length; i++) {
			world.getServer().runCommand("scoreboard players set " + lines[i] + " sv " + (lines.length - i));
		}
	}
}
