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
			Groups.end();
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
			Groups.run(context, "journal", scale, () -> SurveyorShots.perScale(context, scale));
			Groups.run(context, "stats", scale, () -> StatsPageShots.perScale(context, scale));
			Groups.run(context, "guide", scale, () -> {
				CalculatorShots.perScale(context, scale);
				MathShots.perScale(context, scale);
			});
			Groups.run(context, "progression", scale, () -> {
				UpgradeShots.perScale(context, scale);
				MenuShots.perScale(context, scale);
				GoalShots.perScale(context, scale);
			});
			Groups.run(context, "hotm", scale, () -> HotmShots.perScale(context, scale));
			Groups.run(context, "settings", scale, () -> {
				SettingsPageShots.perScale(context, scale);
				CoinRuleShots.perScale(context, scale);
			});
			Groups.run(context, "card", scale, () -> CardShots.perScale(context, scale));
			Groups.run(context, "players", scale, () -> PlayersShots.perScale(context, scale));
			Groups.run(context, "changelog", scale, () -> ChangelogShots.perScale(context, scale));
			Groups.run(context, "hud", scale, () -> HudShots.perScale(context, scale));
			Groups.run(context, "looks", scale, () -> LooksShots.perScale(context, world, scale));
		}
		if (Arrays.stream(SCALES).anyMatch(scale -> scale == 2)) {
			setScale(context, 2);
			Groups.run(context, "journal", 2, () -> {
				SurveyorShots.smallWindow(context);
				LeftOutShots.run(context);
			});
			Groups.run(context, "stats", 2, () -> StatsPageShots.lowWindow(context));
			Groups.run(context, "guide", 2, () -> {
				CalculatorShots.lowWindow(context);
				MathShots.states(context);
			});
			Groups.run(context, "settings", 2, () -> EntryTitleShots.run(context));
			Groups.run(context, "hud", 2, () -> HudShots.extras(context));
			Groups.run(context, "cooldown", 2, () -> CooldownShots.run(context));
			Groups.run(context, "xp", 2, () -> XpShots.run(context));
			Groups.run(context, "gemprice", 2, () -> GemPriceShots.run(context));
			Groups.run(context, "overlays", 2, () -> {
				OverlayShots.run(context);
				MeterShots.perScale(context, 2);
			});
			Groups.run(context, "badges", 2, () -> BadgeShots.run(context));
			if (CosmeticSettings.NAMES) Groups.run(context, "cosmetics", 2, () -> CosmeticsShots.run(context));
			if (WearSettings.ON) Groups.run(context, "wear", 2, () -> WearShots.run(context));
			if (WearSettings.ON) Groups.run(context, "pets", 2, () -> PetShots.run(context, world));
			if (WearSettings.ON) Groups.run(context, "locker", 2, () -> LockerShots.run(context));
		}
		Groups.run(context, "sell", 2, () -> SellShots.shots(context, SCALES));
		Groups.run(context, "orders", 2, () -> OrderShots.shots(context, SCALES));
		Groups.run(context, "portal", 2, () -> PortalShots.inWorld(context, world));
		Groups.run(context, "leap", 2, () -> LeapShots.run(context, world));
		Groups.run(context, "rune", 2, () -> RuneShots.run(context, world));
		Groups.run(context, "cracks", 2, () -> CrackShots.run(context, world));
		Groups.run(context, "report", 2, () -> {
			ReportShots.run(context);
			ReportShots.crash(context);
		});
		Groups.run(context, "controls", 2, () -> ControlsShots.run(context));
		context.setScreen(() -> null);
		Groups.run(context, "guard", 2, () -> {
			GuardShots.run(context);
			LogChecks.run(context, world);
		});
	}
}
