package dev.skysurveyor.gametest;


import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.screen.SettingsScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class XpShots {
	static void run(ClientGameTestContext context) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSkills(s.skills().withMiningTotal(622_721_426L))));
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		reveal(context, label("Mining level up"), "Mining level up row");
		hoverLabel(context, "Mining level up");
		shot(context, "settings-level-up-scale2");
		parkCursor(context);

		String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
		context.runOnClient(mc -> {
			HudLayout layout = HudLayout.fromJson(before);
			HudLayout.Box box = HudLayout.presets().stream().filter(p -> p.name().equals("Consumables")).findFirst().orElseThrow().box().get();
			box.id = "mining_xp_test";
			box.title = "Mining";
			box.showTitle = true;
			box.lines.clear();
			box.lines.add(new HudLayout.Line(HudValue.MINING_XP));
			HudLayout.Line perHour = new HudLayout.Line(HudValue.MINING_XP);
			perHour.setRange(HudValue.Range.PER_HOUR);
			box.lines.add(perHour);
			HudLayout.Line level = new HudLayout.Line(HudValue.MINING_LEVEL);
			level.format = 1;
			level.showAs = "both";
			box.lines.add(level);
			box.lines.add(new HudLayout.Line(HudValue.NEXT_LEVEL));
			layout.boxes.add(box);
			Surveyor.HUD.setLayout(layout);
		});
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-mining-xp-scale2");
		clickButton(context, "+ New box");
		context.waitTicks(10);
		parkCursor(context);
		context.getInput().typeChars("mining");
		context.waitTicks(5);
		context.takeScreenshot("hud-mining-xp-search-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));

		context.runOnClient(mc -> Surveyor.SKILLS.show(84, System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("mining-level-up-title-scale2");

		openJournal(context);
		clickButton(context, "Stats");
		context.waitTicks(10);
		hoverLabel(context, "Mining XP");
		context.takeScreenshot("stats-mining-xp-scale2");
		parkCursor(context);
		context.setScreen(() -> null);
	}
}
