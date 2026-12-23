package dev.skysurveyor.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.clickButton;
import static dev.skysurveyor.gametest.ShotKit.clock;
import static dev.skysurveyor.gametest.ShotKit.hoverLabel;
import static dev.skysurveyor.gametest.ShotKit.parkCursor;
import static dev.skysurveyor.gametest.ShotKit.sessions;
import static dev.skysurveyor.gametest.ShotKit.setScale;
import static dev.skysurveyor.gametest.ShotKit.shot;

final class SurveyorShots {
	private SurveyorShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		shot(context, "ui-sessions" + end);
		hoverLabel(context, clock(sessions().get(3).start()));
		shot(context, "ui-sessions-row" + end);
		parkCursor(context);
		clickButton(context, "?");
		shot(context, "ui-sessions-help" + end);
		clickButton(context, "?");
		if (scale > 2) {
			clickButton(context, "Details");
			shot(context, "ui-sessions-details" + end);
			clickButton(context, "Details");
		}
		if (scale == 4) {
			clickButton(context, "");
			shot(context, "ui-sessions-folded" + end);
			clickButton(context, "Sessions");
		}
	}

	static void smallWindow(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		setScale(context, 2);
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		shot(context, "ui-sessions-720p");
		context.getInput().resizeWindow(1920, 1080);
		setScale(context, 2);
	}
}
