package dev.skysurveyor.gametest;

import java.util.List;
import java.util.Locale;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.settings.MiningSettings.MeterTiming;
import dev.skysurveyor.settings.SettingsList;

import static dev.skysurveyor.gametest.ShotKit.*;

// the seeded meter is 52% full with the drop picked, past the best point of the seeded journal
final class MeterShots {
	private MeterShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		box(context, scale);
		timing(context, MeterTiming.BEST);
		context.setScreen(() -> null);
		context.waitFor(mc -> Surveyor.METER.best() != null);
		context.runOnClient(mc -> Surveyor.METER.onEvent(new ShaftEvent.CorpsesChanged(List.of(new Corpse("Vanguard", false)))));
		context.waitTicks(10);
		context.takeScreenshot("rng-meter-alert-scale" + scale);
		timing(context, MeterTiming.FULL);
	}

	private static void box(ClientGameTestContext context, int scale) {
		HudLayout.Box box = HudLayout.presets().stream().filter(p -> p.name().equals("RNG meter")).findFirst().orElseThrow().box().get();
		context.runOnClient(mc -> {
			Surveyor.HUD.layout().boxes.add(box);
			Surveyor.HUD.testPlace(true, false);
			mc.gui.setScreen(null);
		});
		for (MeterTiming timing : MeterTiming.values()) {
			timing(context, timing);
			if (timing == MeterTiming.BEST) context.waitFor(mc -> Surveyor.METER.best() != null);
			context.waitTicks(10);
			context.takeScreenshot("hud-rng-meter-" + timing.name().toLowerCase(Locale.ROOT) + "-scale" + scale);
		}
		openHudEditor(context);
		context.takeScreenshot("hud-rng-meter-editor-scale" + scale);
		context.runOnClient(mc -> {
			Surveyor.HUD.layout().boxes.remove(box);
			Surveyor.HUD.testPlace(null, null);
			mc.gui.setScreen(null);
		});
	}

	static void settings(ClientGameTestContext context, String end) {
		timing(context, MeterTiming.BEST);
		SettingsPageShots.open(context, SettingsList.METER_ALERT);
		shot(context, "ui-settings-meter-alert" + end);
		SettingsPageShots.open(context, SettingsList.COUNT_METER);
		shot(context, "ui-settings-count-meter" + end);
		timing(context, MeterTiming.FULL);
	}

	static void timing(ClientGameTestContext context, MeterTiming timing) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withMeterTiming(timing))));
	}
}
