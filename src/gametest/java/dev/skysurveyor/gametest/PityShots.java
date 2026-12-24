package dev.skysurveyor.gametest;

import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.deployable.DeployableAlert;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.settings.TitleSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class PityShots {
	static void run(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> null);
			context.runOnClient(mc -> Surveyor.PITY_STALL.show(System.currentTimeMillis()));
			context.waitTicks(10);
			context.takeScreenshot("pity-alert-scale" + scale);
			context.runOnClient(mc -> Surveyor.RAN_OUT.show(List.of(Consumable.PRISTINE_POTATO)));
			context.waitTicks(10);
			context.takeScreenshot("effect-alert-scale" + scale);
			context.runOnClient(mc -> Surveyor.RAN_OUT.show(List.of(Consumable.PRISTINE_POTATO, Consumable.FILET_O_FORTUNE)));
			context.waitTicks(10);
			context.takeScreenshot("effect-alert-two-scale" + scale);
			context.runOnClient(mc -> Surveyor.DEPLOYABLES.show(new DeployableAlert.Alert(DeployableAlert.Type.RAN_OUT, "Will-o'-wisp")));
			context.waitTicks(10);
			context.takeScreenshot("deployable-ran-out-scale" + scale);
			context.runOnClient(mc -> Surveyor.DEPLOYABLES.show(new DeployableAlert.Alert(DeployableAlert.Type.NONE, "Will-o'-wisp")));
			context.waitTicks(10);
			context.takeScreenshot("deployable-none-scale" + scale);
		}
		setScale(context, 2);
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.ABILITY.showHold());
		context.waitTicks(10);
		context.takeScreenshot("hold-title-scale2");
		context.runOnClient(mc -> Surveyor.ABILITY.showReady());
		context.waitTicks(10);
		context.takeScreenshot("ready-title-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withTitles(s.titles().with(AlertText.PITY, false, "&dPity stuck, &lswap lobby"))));
		context.runOnClient(mc -> Surveyor.PITY_STALL.show(System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("pity-alert-own-text-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withTitles(TitleSettings.DEFAULTS)));
		String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
		context.runOnClient(mc -> {
			HudLayout layout = HudLayout.fromJson(before);
			layout.boxes.add(HudLayout.presets().stream().filter(p -> p.name().equals("Consumables")).findFirst().orElseThrow().box().get());
			Surveyor.HUD.setLayout(layout);
		});
		openHudEditor(context);
		context.takeScreenshot("hud-deployable-line-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));
	}
}
