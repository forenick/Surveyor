package dev.skysurveyor.gametest;

import java.util.Arrays;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.looks.LiveLooks;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.settings.WearSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

public class ScreenShots implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		LiveLooks.today = () -> NOT_DECEMBER;
		context.getInput().resizeWindow(1920, 1080);
		if (wants("journal") && !mode("fresh")) BeforeWorldShots.run(context);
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
			if (wants("journal")) SurveyorShots.perScale(context, scale);
			if (wants("stats")) StatsPageShots.perScale(context, scale);
			if (wants("guide")) {
				CalculatorShots.perScale(context, scale);
				MathShots.perScale(context, scale);
			}
			if (wants("progression")) {
				UpgradeShots.perScale(context, scale);
				MenuShots.perScale(context, scale);
				GoalShots.perScale(context, scale);
			}
			if (wants("hotm")) HotmShots.perScale(context, scale);
			if (wants("settings")) {
				SettingsPageShots.perScale(context, scale);
				CoinRuleShots.perScale(context, scale);
			}
			if (wants("card")) CardShots.perScale(context, scale);
			if (wants("players")) PlayersShots.perScale(context, scale);
			if (wants("changelog")) ChangelogShots.perScale(context, scale);
			if (wants("hud")) HudShots.perScale(context, scale);
			if (wants("looks")) LooksShots.perScale(context, world, scale);
		}
		if (Arrays.stream(SCALES).anyMatch(scale -> scale == 2)) {
			setScale(context, 2);
			if (wants("journal")) {
				SurveyorShots.smallWindow(context);
				LeftOutShots.run(context);
			}
			if (wants("stats")) StatsPageShots.lowWindow(context);
			if (wants("guide")) {
				CalculatorShots.lowWindow(context);
				MathShots.states(context);
			}
			if (wants("settings")) EntryTitleShots.run(context);
			if (wants("hud")) HudShots.extras(context);
			if (wants("cooldown")) CooldownShots.run(context);
			if (wants("xp")) XpShots.run(context);
			if (wants("gemprice")) GemPriceShots.run(context);
			if (wants("overlays")) {
				OverlayShots.run(context);
				MeterShots.perScale(context, 2);
			}
			if (wants("badges")) BadgeShots.run(context);
			if (wants("cosmetics") && CosmeticSettings.NAMES) CosmeticsShots.run(context);
			if (wants("wear") && WearSettings.ON) WearShots.run(context);
			if (wants("pets") && WearSettings.ON) PetShots.run(context, world);
			if (wants("locker") && WearSettings.ON) LockerShots.run(context);
		}
		if (wants("sell")) SellShots.shots(context, SCALES);
		if (wants("portal")) PortalShots.inWorld(context, world);
		if (wants("leap")) LeapShots.run(context, world);
		if (wants("rune")) RuneShots.run(context, world);
		if (wants("cracks")) CrackShots.run(context, world);
		if (wants("chat")) CalmChatShots.run(context, world);
		if (wants("report")) {
			ReportShots.run(context);
			ReportShots.crash(context);
		}
		if (wants("controls")) ControlsShots.run(context);
		context.setScreen(() -> null);
		if (wants("guard")) {
			GuardShots.run(context);
			LogChecks.run(context, world);
		}
	}
}
