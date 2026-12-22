package dev.skysurveyor.gametest;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.screen.QuickCalcScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CalcShots {
	static void run(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			context.takeScreenshot("calc-empty-scale" + scale);
			context.getInput().typeChars("\"Fine Jade Gemstone\" * 64");
			context.waitTicks(5);
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitTicks(5);
			context.takeScreenshot("calc-price-scale" + scale);
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			context.getInput().typeChars("shaft_type * 2");
			context.waitTicks(5);
			context.takeScreenshot("calc-text-scale" + scale);
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			context.getInput().typeChars("\"jade\" + 1");
			context.waitTicks(5);
			context.takeScreenshot("calc-two-items-scale" + scale);
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			for (String key : List.of("1", "2", "×", "3", "=", "+", "4")) click(context, button(key), key);
			context.waitTicks(5);
			context.takeScreenshot("calc-pad-scale" + scale);
		}
		context.setScreen(() -> null);
	}
}
