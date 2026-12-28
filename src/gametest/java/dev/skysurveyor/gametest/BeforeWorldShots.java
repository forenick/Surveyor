package dev.skysurveyor.gametest;

import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.HotmPlans;
import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

// Mod Menu opens the settings from the title screen, where the game can't make items yet
final class BeforeWorldShots {
	private BeforeWorldShots() {}

	static void run(ClientGameTestContext context) {
		setScale(context, 2);
		String gear = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().toJson().toString());
		context.runOnClient(mc -> TestMenus.feed("crystaline", false, TestMenus.TUNNEL, List.of(), TestMenus.AT));
		context.setScreen(() -> SurveyorScreen.settings(null, null));
		context.waitTicks(20);
		for (String page : List.of("Sessions", "Stats", "Calculator", "Upgrades", "HOTM", "Settings")) {
			if (page.equals("HOTM") && !HotmPlans.ON) continue;
			clickButton(context, page);
			context.waitTicks(20);
			shot(context, "title-screen-" + page.toLowerCase(java.util.Locale.ROOT));
		}
		clickButton(context, "Sessions");
		context.waitTicks(5);
		context.runOnClient(mc -> ((SurveyorScreen) mc.gui.screen()).openSession(sessions().getFirst()));
		context.waitTicks(10);
		shot(context, "title-screen-session");
		context.setScreen(() -> null);
		UpgradeShots.gear(context, Gear.fromJson(gear));
	}
}
