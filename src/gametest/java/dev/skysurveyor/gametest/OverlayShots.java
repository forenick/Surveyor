package dev.skysurveyor.gametest;

import java.util.Locale;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.ShaftToast;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.ToastText;
import dev.skysurveyor.settings.SummarySettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class OverlayShots {
	static void run(ClientGameTestContext context) {
		context.setScreen(() -> null);
		context.waitTicks(10);
		for (SummarySettings.Style style : SummarySettings.Style.values()) {
			context.runOnClient(mc -> {
				mc.gui.toastManager().clear();
				JournalEntry last = Surveyor.JOURNAL.entries().getLast();
				ToastText text = ToastText.of(last, null, Surveyor.MONEY.valuer().value(last), false);
				mc.gui.toastManager().addToast(new ShaftToast(mc.font, text, style, 20));
			});
			context.waitTicks(25);
			context.takeScreenshot("toast-" + style.name().toLowerCase(Locale.ROOT) + "-scale2");
		}
		context.runOnClient(mc -> mc.gui.toastManager().clear());
		context.runOnClient(mc -> {
			HudLayout layout = Surveyor.HUD.layout();
			layout.boxes.forEach(box -> box.showElsewhere = true);
			Surveyor.HUD.setLayout(layout);
		});
		context.waitTicks(20);
		context.takeScreenshot("world-hud-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withDev(s.dev().withDebugOverlay(true))));
		context.waitTicks(20);
		context.takeScreenshot("world-debug-overlay-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withDev(s.dev().withDebugOverlay(false))));
	}
}
