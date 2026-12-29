package dev.skysurveyor.gametest;

import java.util.List;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.HotmPlans;
import dev.skysurveyor.progression.HotmTree;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.screen.MenuGuideOverlay;
import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

// what is drawn next to Hypixel's own menus
final class MenuShots {
	private MenuShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		Supplier<Screen> back = SurveyorScreen::new;
		context.runOnClient(mc -> MenuGuideOverlay.started(Menu.PETS, back));
		context.setScreen(() -> TestMenus.pages("(1/3) Pets"));
		context.waitTicks(10);
		context.setScreen(() -> TestMenus.pages("(2/3) Pets"));
		context.waitTicks(10);
		parkCursor(context);
		context.takeScreenshot("progression-menu-panel-scale" + scale);
		context.setScreen(() -> null);
		context.waitTicks(20);
		boolean came = context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen);
		if (!came) throw new AssertionError("closing the menu didnt bring the screen back");
		if (scale == 2) {
			parkCursor(context);
			context.takeScreenshot("progression-menu-back-scale2");
			context.runOnClient(mc -> MenuGuideOverlay.started(Menu.LEVELS, back));
			context.setScreen(TestMenus::leveling);
			context.waitTicks(10);
			parkCursor(context);
			context.takeScreenshot("progression-menu-levels-scale2");
			context.setScreen(() -> null);
			context.waitTicks(20);
			context.runOnClient(mc -> MenuGuideOverlay.started(Menu.PETS, back));
			context.setScreen(() -> TestMenus.pages("Pets"));
			context.waitTicks(10);
			parkCursor(context);
			context.takeScreenshot("progression-menu-one-page-scale2");
			context.setScreen(() -> null);
			context.waitTicks(20);
			int reads = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().reads());
			for (int page = 9; page <= 12; page++) {
				String title = "(" + page + "/12) Attribute Menu";
				context.setScreen(() -> TestMenus.pages(title));
				context.waitTicks(2);
			}
			context.setScreen(() -> null);
			int read = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().reads()) - reads;
			if (read < 4) throw new AssertionError("only " + read + " of 4 fast pages read");
			context.waitTicks(5);
		}
		if (HotmPlans.ON) hotm(context, scale);
	}

	private static void hotm(ClientGameTestContext context, int scale) {
		LiveHotmPlans plans = Surveyor.HOTM_PLANS;
		String gear = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().toJson().toString());
		context.runOnClient(mc -> {
			Surveyor.PROGRESSION.gear().hotm(10, 0, TestMenus.AT);
			TestMenus.feed("crystaline", false, TestMenus.TUNNEL, List.of(), TestMenus.AT);
			Surveyor.PROGRESSION.upgradesChanged();
		});
		context.waitTicks(20);
		context.runOnClient(mc -> {
			plans.startOver();
			plans.show(true);
		});
		hotmMenu(context, 5, "hotm-menu-reset-scale" + scale);
		context.runOnClient(mc -> {
			plans.startOver();
			plans.change(plans.plan().up(HotmTree.defaults().perk("Professional"), 5));
		});
		hotmMenu(context, 5, "hotm-menu-perk-scale" + scale);
		hotmMenu(context, 10, "hotm-menu-arrow-scale" + scale);
		context.runOnClient(mc -> plans.show(false));
		hotmMenu(context, 5, "hotm-menu-off-scale" + scale);
		context.runOnClient(mc -> {
			plans.show(true);
			plans.startOver();
		});
		// an open menu would be read into the gear that comes back
		context.setScreen(() -> null);
		UpgradeShots.gear(context, Gear.fromJson(gear));
	}

	private static void hotmMenu(ClientGameTestContext context, int top, String name) {
		context.setScreen(() -> TestMenus.hotm(top));
		context.waitTicks(20);
		parkCursor(context);
		context.waitTicks(2);
		context.takeScreenshot(name);
	}
}
