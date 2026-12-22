package dev.skysurveyor.gametest;


import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.screen.PortalScreen;
import dev.skysurveyor.screen.SettingsScreen;
import dev.skysurveyor.settings.PortalSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class PortalShots {
	static void flat(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
			openPortal(context, "portal-flat-default-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(changedPortal(s.portal()))));
			openPortal(context, "portal-flat-changed-scale" + scale);
		}
		setScale(context, 2);
		context.setScreen(() -> new PortalScreen(null));
		context.waitTicks(10);
		click(context, swatchOf("Colour"), "line colour");
		context.waitTicks(5);
		hover(context, r -> {
			UIComponent name = findLabel(r, "Width");
			return name == null ? null : ((ParentUIComponent) name.parent()).children().get(2);
		}, "width reset");
		shot(context, "portal-flat-picker-scale2");
		context.setScreen(() -> new PortalScreen(null));
		context.waitTicks(10);
		hover(context, first(TextBoxComponent.class), "label text");
		shot(context, "portal-flat-tags-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
		context.setScreen(() -> null);
	}

	static void inWorld(ClientGameTestContext context, TestSingleplayerContext world) {
		setScale(context, 2);
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hover(context, label("Portal waypoint"), "Portal waypoint row");
		shot(context, "settings-portal-help-scale2");
		parkCursor(context);
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 10");
		context.waitTicks(10);
		for (int scale : SCALES) {
			setScale(context, scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
			openPortal(context, "portal-world-default-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(changedPortal(s.portal()))));
			openPortal(context, "portal-world-changed-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
		context.setScreen(() -> null);
		setScale(context, 2);
	}

	private static PortalSettings changedPortal(PortalSettings s) {
		return s.edit(e -> {
			e.lineWidth = 3;
			e.lineStyle = PortalSettings.LineStyle.DASHED;
			e.lineColor = 0xE0FFAA00;
			e.box = false;
			e.beam = true;
			e.labelText = "&e{owner} &7{age} &f{despawn}";
			e.whose = PortalSettings.Whose.ANY;
		});
	}

	private static void openPortal(ClientGameTestContext context, String name) {
		context.setScreen(() -> new PortalScreen(null));
		context.waitTicks(10);
		parkCursor(context);
		shot(context, name);
	}

	private static Finder swatchOf(String key) {
		return r -> {
			UIComponent name = findLabel(r, key);
			return name == null ? null : ((ParentUIComponent) name.parent()).children().get(1);
		};
	}
}
