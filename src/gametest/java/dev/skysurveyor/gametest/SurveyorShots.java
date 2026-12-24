package dev.skysurveyor.gametest;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.settings.LooksSettings;
import dev.skysurveyor.settings.LooksSettings.Highlight;

import static dev.skysurveyor.gametest.ShotKit.biggestSession;
import static dev.skysurveyor.gametest.ShotKit.button;
import static dev.skysurveyor.gametest.ShotKit.clickButton;
import static dev.skysurveyor.gametest.ShotKit.clickLabel;
import static dev.skysurveyor.gametest.ShotKit.clock;
import static dev.skysurveyor.gametest.ShotKit.drag;
import static dev.skysurveyor.gametest.ShotKit.has;
import static dev.skysurveyor.gametest.ShotKit.hoverLabel;
import static dev.skysurveyor.gametest.ShotKit.label;
import static dev.skysurveyor.gametest.ShotKit.nthLabel;
import static dev.skysurveyor.gametest.ShotKit.parkCursor;
import static dev.skysurveyor.gametest.ShotKit.rightClick;
import static dev.skysurveyor.gametest.ShotKit.sessions;
import static dev.skysurveyor.gametest.ShotKit.setScale;
import static dev.skysurveyor.gametest.ShotKit.shot;
import static dev.skysurveyor.gametest.ShotKit.shown;

final class SurveyorShots {
	private SurveyorShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		byDay(context, false);
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		shot(context, "ui-sessions" + end);
		hoverLabel(context, clock(sessions().get(3).start()));
		shot(context, "ui-sessions-row" + end);
		parkCursor(context);
		clickButton(context, "?");
		shot(context, "ui-sessions-help" + end);
		clickButton(context, "?");
		looks(context, end);
		picking(context, scale, end);
		layout(context, end);
		openSession(context, scale, end);
		newPlayer(context, end);
		ReviewShots.perScale(context, scale);
		if (scale == 2) {
			SessionWalk.run(context, end);
			byDay(context, false);
			context.setScreen(SurveyorScreen::new);
			context.waitTicks(5);
		}
		if (scale == 4) {
			clickButton(context, "");
			shot(context, "ui-sessions-folded" + end);
			clickButton(context, "Sessions");
		}
	}

	private static void looks(ClientGameTestContext context, String end) {
		looks(context, LooksSettings.DEFAULTS.withPanels(LooksSettings.MIN_PANELS).withHighlight(Highlight.AQUA));
		shot(context, "ui-look-clear" + end);
		looks(context, LooksSettings.DEFAULTS.withPanels(100).withHighlight(Highlight.PINK));
		shot(context, "ui-look-solid" + end);
		looks(context, LooksSettings.DEFAULTS);
	}

	private static void looks(ClientGameTestContext context, LooksSettings looks) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(looks)));
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
	}

	private static void picking(ClientGameTestContext context, int scale, String end) {
		drag(context, label(clock(sessions().get(1).start())), label(clock(sessions().get(3).start())));
		if (scale > 2) clickButton(context, "Details");
		shot(context, "ui-sessions-picked" + end);
		clickButton(context, "Group");
		context.getInput().typeChars("Peridot evening");
		shot(context, "ui-sessions-group" + end);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		shot(context, "ui-sessions-grouped" + end);
		clickButton(context, "Archive 3");
		context.waitTicks(3);
		shot(context, "ui-sessions-undo" + end);
		clickButton(context, "Undo");
		context.waitTicks(3);
		rightClick(context, label(clock(sessions().get(4).start())));
		context.waitTicks(3);
		if (scale > 2) clickButton(context, "Details");
		shot(context, "ui-sessions-one" + end);
		if (scale > 2) clickButton(context, "Details");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.runOnClient(mc -> Surveyor.sessionBook(Surveyor.JOURNAL.sessionBook().withoutGroup(sessions().get(1).id())));
		context.waitTicks(3);
	}

	private static void layout(ClientGameTestContext context, String end) {
		clickButton(context, "Layout");
		shot(context, "ui-sessions-layout" + end);
		clickButton(context, "Day");
		clickButton(context, "Done");
		shot(context, "ui-sessions-day" + end);
		clickLabel(context, "4 sessions");
		shot(context, "ui-sessions-day-open" + end);
		byDay(context, false);
	}

	private static void openSession(ClientGameTestContext context, int scale, String end) {
		SessionSummary biggest = biggestSession(context);
		int at = sessions().indexOf(biggest);
		for (int i = 0; i < 30; i++) context.getInput().pressKey(InputConstants.KEY_UP);
		for (int i = 0; i < at; i++) context.getInput().pressKey(InputConstants.KEY_DOWN);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		shot(context, "ui-session" + end);
		if (scale > 2) {
			clickButton(context, "Details");
			shot(context, "ui-session-details" + end);
			clickButton(context, "Details");
		}
		clickLabel(context, "Jasper crystal");
		shot(context, "ui-session-shaft" + end);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		clickLabel(context, "26 not mined");
		shot(context, "ui-session-fold" + end);
		rightClick(context, label("Topaz 1"));
		shot(context, "ui-session-left-out" + end);
		rightClick(context, label("Topaz 1"));
		drag(context, nthLabel("Jasper crystal", 0), nthLabel("Jasper crystal", 1));
		if (scale > 2) clickButton(context, "Details");
		shot(context, "ui-session-picked" + end);
		if (scale > 2) clickButton(context, "Details");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		clickLabel(context, "26 not mined");
		if (scale == 2) {
			clickButton(context, "Layout");
			shot(context, "ui-session-layout" + end);
			clickButton(context, "Done");
			clickLabel(context, "Coins");
			hoverLabel(context, "Mined gems");
			shot(context, "ui-session-sorted" + end);
			parkCursor(context);
			clickLabel(context, "▼ Coins");
			clickLabel(context, "▲ Coins");
		}
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		shot(context, "ui-sessions-back" + end);
	}

	private static void newPlayer(ClientGameTestContext context, String end) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		context.runOnClient(mc -> TestJournal.showShafts(List.of()));
		context.waitTicks(5);
		shown(context, label("No shafts yet"), "the empty list");
		if (has(context, button("Layout"))) throw new AssertionError("Layout with nothing to lay out");
		shot(context, "ui-sessions-empty" + end);
		context.runOnClient(mc -> TestJournal.showShafts(before));
		context.waitTicks(5);
	}

	private static void byDay(ClientGameTestContext context, boolean on) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withByDay(on))));
		context.waitTicks(3);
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
