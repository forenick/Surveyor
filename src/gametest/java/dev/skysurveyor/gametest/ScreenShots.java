package dev.skysurveyor.gametest;

import java.util.Arrays;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.looks.LiveLooks;

import static dev.skysurveyor.gametest.ShotKit.*;

public class ScreenShots implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		LiveLooks.today = () -> NOT_DECEMBER;
		context.getInput().resizeWindow(1920, 1080);
		if (wants("portal") && !mode("fresh")) PortalShots.flat(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			parkCursor(context);
			if (!oneMode(context)) allGroups(context, world);
			logSkipped();
		}
	}

	private static boolean oneMode(ClientGameTestContext context) {
		if (mode("badges")) {
			BadgeShots.run(context);
		} else if (mode("pity")) {
			PityShots.run(context);
		} else if (mode("picked")) {
			PickedShots.run(context);
		} else if (mode("sessions")) {
			SessionShots.run(context);
		} else if (mode("howto")) {
			HowtoShots.run(context);
		} else if (mode("calc")) {
			CalcShots.run(context);
		} else if (System.getProperty("skysurveyor.report") != null) {
			ReportShots.theirs(context);
		} else if (mode("fresh")) {
			FreshShots.run(context);
			ControlsShots.run(context);
			context.setScreen(() -> null);
		} else {
			return false;
		}
		return true;
	}

	private static void allGroups(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped("spawn", 92.0).withTyped("setup", 30.0))));
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			if (wants("ui")) {
				SurveyorShots.perScale(context, scale);
				CalculatorShots.perScale(context, scale);
				StatsPageShots.perScale(context, scale);
				UpgradeShots.perScale(context, scale);
				HotmShots.perScale(context, scale);
				SettingsPageShots.perScale(context, scale);
			}
			if (wants("journal")) JournalShots.perScale(context, scale);
			if (wants("card")) CardShots.perScale(context, scale);
			if (wants("stats")) StatsShots.perScale(context, scale);
			if (wants("guide")) GuideShots.perScale(context, scale);
			if (wants("progression")) ProgressionShots.perScale(context, scale);
			if (wants("settings")) SettingsShots.perScale(context, scale);
			if (wants("hud")) HudShots.perScale(context, scale);
			if (wants("looks")) LooksShots.perScale(context, world, scale);
		}
		if (Arrays.stream(SCALES).anyMatch(scale -> scale == 2)) {
			setScale(context, 2);
			if (wants("ui")) {
				SurveyorShots.smallWindow(context);
				CalculatorShots.lowWindow(context);
				StatsPageShots.lowWindow(context);
			}
			if (wants("journal")) JournalShots.extras(context);
			if (wants("stats")) StatsShots.extras(context);
			if (wants("settings")) {
				SettingsShots.extras(context);
				SettingsShots.entryTitles(context);
			}
			if (wants("hud")) HudShots.extras(context);
			if (wants("cooldown")) CooldownShots.run(context);
			if (wants("xp")) XpShots.run(context);
			if (wants("gemprice")) GemPriceShots.run(context);
			if (wants("overlays")) OverlayShots.run(context);
			if (wants("badges")) BadgeShots.run(context);
		}
		if (wants("portal")) PortalShots.inWorld(context, world);
		if (wants("leap")) LeapShots.run(context, world);
		if (wants("report")) {
			ReportShots.run(context);
			ReportShots.crash(context);
		}
		if (wants("controls")) ControlsShots.run(context);
		context.setScreen(() -> null);
		if (wants("guard")) GuardShots.run(context);
	}
}
