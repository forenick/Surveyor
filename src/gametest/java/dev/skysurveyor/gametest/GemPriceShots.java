package dev.skysurveyor.gametest;


import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class GemPriceShots {
	static void run(ClientGameTestContext context) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickButton(context, "+ New box");
		context.waitTicks(10);
		parkCursor(context);
		context.getInput().typeChars("gem");
		context.waitTicks(5);
		context.takeScreenshot("hud-gem-price-search-scale2");
		click(context, label("Gem price"), "Gem price");
		context.waitTicks(10);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-gem-price-box-scale2");
		hover(context, sibling(button("+ New box"), -2), "undo");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		context.setScreen(() -> null);
	}
}
