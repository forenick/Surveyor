package dev.skysurveyor.gametest;

import java.nio.file.Path;
import java.util.List;

import io.wispforest.owo.ui.component.TextBoxComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.debug.CrashPickup;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.screen.SettingsScreen;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.gametest.ShotKit.*;

final class ReportShots {
	static void crash(ClientGameTestContext context) {
		setScale(context, 2);
		context.setScreen(() -> null);
		context.runOnClient(mc -> Guard.run("shots test", () -> {
			throw new IllegalStateException("test");
		}));
		context.waitTicks(10);
		shot(context, "error-notice-chat");
		Path file = Path.of("crash-reports", "crash-2026-12-04_10.00.00-client.txt");
		context.runOnClient(mc -> Surveyor.lastCrash = new CrashPickup.Crash(file, true, "Ticking screen",
				List.of("java.lang.IllegalStateException: boom", "at net.minecraft.client.Minecraft.tick(Minecraft.java:3)")));
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Bug reports");
		context.waitTicks(10);
		parkCursor(context);
		shot(context, "settings-crash-scale2");
		context.runOnClient(mc -> Surveyor.lastCrash = null);
		context.setScreen(() -> null);
	}

	static void run(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.keyboardHandler.setClipboard(""));
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> new SettingsScreen(null));
			context.waitTicks(10);
			clickLabel(context, "Bug reports");
			context.waitTicks(10);
			if (scale == 2) checkShots(context);
			reveal(context, button("Make a report"), "Make a report");
			clickButton(context, "Make a report");
			context.waitTicks(40);
			parkCursor(context);
			shot(context, "report-scale" + scale);
			if (scale == 2) {
				clickLabel(context, "Wrong number");
				click(context, first(TextBoxComponent.class), "report note");
				context.getInput().typeChars("coins / h looks low");
				clickLabel(context, "PC");
				context.waitTicks(40);
				parkCursor(context);
				shot(context, "report-picked-scale2");
				clickButton(context, "Close");
				context.waitTicks(5);
				parkCursor(context);
				shot(context, "report-not-sent-scale2");
			}
			clickButton(context, "Copy text");
			for (int i = 0; i < 100 && context.computeOnClient(mc -> mc.keyboardHandler.getClipboard()).isEmpty(); i++) context.waitTicks(2);
			String copied = context.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
			if (!copied.contains("Surveyor")) throw new AssertionError("Copy text put no report on the clipboard");
			context.waitTicks(20);
			parkCursor(context);
			shot(context, "report-copied-scale" + scale);
			if (scale == 2) {
				try {
					java.nio.file.Path out = java.nio.file.Path.of("screenshots", "report.txt");
					java.nio.file.Files.createDirectories(out.getParent());
					java.nio.file.Files.writeString(out, copied);
				} catch (java.io.IOException e) {
					throw new AssertionError("Couldnt save the report", e);
				}
			}
			context.runOnClient(mc -> mc.keyboardHandler.setClipboard(""));
		}
		setScale(context, 2);
		context.setScreen(() -> null);
	}

	static void theirs(ClientGameTestContext context) {
		String[] size = System.getProperty("skysurveyor.report").split("x");
		context.getInput().resizeWindow(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
		setScale(context, Integer.getInteger("skysurveyor.report.scale", 2));
		Surveyor.MONEY.refresh();
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("their-journal");
		Long id = Long.getLong("skysurveyor.report.session");
		SessionSummary picked = id == null ? null : context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(),
				Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks()).stream().filter(s -> s.id() == id).findFirst().orElse(null));
		if (picked != null && has(context, label(clock(picked.start())))) {
			click(context, label(clock(picked.start())), "their session");
			context.waitTicks(10);
			context.takeScreenshot("their-session");
			maybeHover(context, label("Length"), "their-session-length-tip");
		} else {
			skip("their-session (not in the list)");
		}
		clickButton(context, "Stats");
		context.waitTicks(10);
		context.takeScreenshot("their-stats");
		clickCalculator(context);
		context.waitTicks(40);
		context.takeScreenshot("their-guide");
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		context.takeScreenshot("their-numbers");
		clickButton(context, "Past shafts");
		context.waitTicks(5);
		context.takeScreenshot("their-past");
		clickButton(context, "Shafts");
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("their-hud-editor");
		context.setScreen(() -> null);
	}

	private static void checkShots(ClientGameTestContext context) {
		if (context.computeOnClient(mc -> findLabel(root(mc), "Prices") != null)) {
			hoverLabel(context, "Prices");
			shot(context, "settings-checks-help-scale2");
		} else {
			skip("settings-checks-help (Prices is fine)");
		}
		for (int n = 1; n <= 12; n++) {
			String fine = n + " fine…";
			if (context.computeOnClient(mc -> findLabel(root(mc), fine) != null)) {
				clickLabel(context, fine);
				context.waitTicks(10);
				shot(context, "settings-checks-open-scale2");
				clickLabel(context, "Show less");
				context.waitTicks(10);
				return;
			}
		}
		skip("checks: no fine row");
	}
}
