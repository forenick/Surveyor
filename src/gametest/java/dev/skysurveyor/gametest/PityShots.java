package dev.skysurveyor.gametest;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.deployable.DeployableAlert;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.screen.SettingsScreen;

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
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hoverLabel(context, "Ability ready alert");
		shot(context, "settings-ready-title-scale2");
		hoverLabel(context, "Hold your boost");
		shot(context, "settings-hold-scale2");
		hoverLabel(context, "Pity stuck alert");
		shot(context, "settings-pity-scale2");
		hover(context, sibling(nthLabel("Pity stuck alert", 1), 1), "pity info icon");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		hover(context, sibling(label("Title text"), 1), "codes info icon");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		shot(context, "settings-info-open-scale2");
		click(context, sibling(label("Title"), 1), "pity title box");
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 25);
		context.getInput().typeChars("&dPity stuck, &lswap lobby");
		context.waitTicks(15);
		shot(context, "settings-title-typed-scale2");
		hoverLabel(context, "Deployable alert");
		shot(context, "settings-title-kept-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.PITY_STALL.show(System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("pity-alert-own-text-scale2");
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hoverLabel(context, "Pity stuck alert");
		context.waitTicks(5);
		hover(context, label("Reset text"), "reset text");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(10);
		shot(context, "settings-title-reset-scale2");
		hoverLabel(context, "Effect ran out alert");
		shot(context, "settings-effect-alert-scale2");
		hoverLabel(context, "Deployable alert");
		shot(context, "settings-deployable-alert-scale2");
		context.runOnClient(mc -> ((SettingsScreen) mc.gui.screen()).openSounds("Effect ran out alert"));
		context.waitTicks(10);
		hoverLabel(context, "Effect ran out alert");
		shot(context, "settings-sounds-scale2");
		clickLabel(context, "Chime");
		context.waitTicks(5);
		shot(context, "settings-sounds-picked-scale2");
		clickLabel(context, "Coins");
		context.waitTicks(5);
		shot(context, "settings-sounds-closed-scale2");
		setScale(context, 3);
		context.waitTicks(10);
		context.runOnClient(mc -> ((SettingsScreen) mc.gui.screen()).openSounds("Deployable alert"));
		context.waitTicks(10);
		shot(context, "settings-sounds-scale3");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		setScale(context, 2);
		context.waitTicks(10);
		String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
		context.runOnClient(mc -> {
			HudLayout layout = HudLayout.fromJson(before);
			layout.boxes.add(HudLayout.presets().stream().filter(p -> p.name().equals("Consumables")).findFirst().orElseThrow().box().get());
			Surveyor.HUD.setLayout(layout);
		});
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-deployable-line-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));
	}
}
