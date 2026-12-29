package dev.skysurveyor.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.report.LiveReport;
import dev.skysurveyor.report.ReportOptions;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.util.DataFolder;

import static dev.skysurveyor.gametest.ShotKit.*;

// a shaft left out of the coins, in the list, on the HUD, in the file and in a report
final class LeftOutShots {
	private static final String BOX = """
			{"version":3,"boxes":[{"id":"money","title":"Money","showTitle":true,"showInShaft":true,"showInMines":true,"showElsewhere":false,
			"background":"FRAME","scale":1.0,"align":"LEFT","labelColor":"7","valueColor":"f","anchorX":"START","anchorY":"START",
			"offsetX":3,"offsetY":37,"lines":[
			{"value":"coins","prefix":"Coins: ","shown":true,"format":0,"range":"ALL_TIME"},
			{"value":"coins_per_shaft","prefix":"Coins/shaft: ","shown":true,"format":0,"range":"ALL_TIME"},
			{"value":"drops","prefix":"","shown":true,"format":0,"range":"ALL_TIME"}]}]}""";

	private LeftOutShots() {}

	static void run(ClientGameTestContext context) {
		SessionSummary session = biggestSession(context);
		JournalEntry entry = context.computeOnClient(mc -> session.entries().stream().filter(e -> Surveyor.MONEY.valuer().value(e) != null)
				.max(Comparator.comparingDouble(e -> Surveyor.MONEY.valuer().value(e).net())).orElseThrow());
		String at = context.computeOnClient(mc -> ChatFormatting.stripFormatting(CoinBreakdown.coins(Surveyor.MONEY.valuer().value(entry).net())));
		HudLayout layout = context.computeOnClient(mc -> Surveyor.HUD.layout());
		hudShot(context, "left-out-hud-before-scale2");
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		context.runOnClient(mc -> ((SurveyorScreen) mc.gui.screen()).openSession(session));
		context.waitTicks(10);
		rightClick(context, label(at));
		context.waitTicks(20);
		if (!context.computeOnClient(mc -> Surveyor.MONEY.excluded().has(entry))) throw new AssertionError("A right-click didn't leave out " + at);
		if (!saved(context).contains(String.valueOf(entry.enteredAt()))) throw new AssertionError("Not in the file: " + saved(context));
		report(context, session);
		clickButton(context, "Stats");
		shot(context, "left-out-stats-scale2");
		hudShot(context, "left-out-hud-after-scale2");
		context.runOnClient(mc -> Surveyor.MONEY.setExcluded(List.of(entry), false));
		context.waitTicks(20);
		if (saved(context).contains(String.valueOf(entry.enteredAt()))) throw new AssertionError("Still in the file: " + saved(context));
		context.runOnClient(mc -> Surveyor.HUD.setLayout(layout));
		context.setScreen(() -> null);
	}

	private static String saved(ClientGameTestContext context) {
		Path file = context.computeOnClient(mc -> DataFolder.in(mc.gameDirectory.toPath()).resolve(Excluded.FILE));
		try {
			return Files.exists(file) ? Files.readString(file) : "";
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static void report(ClientGameTestContext context, SessionSummary session) {
		Path zip = context.computeOnClient(mc -> {
			LiveReport.Gathered gathered = Surveyor.REPORT.gather(mc, LiveReport.newId(),
					new ReportOptions(null, "excluded shaft check", session.id(), false, false, false, false));
			try {
				return Surveyor.REPORT.zip(Surveyor.REPORT.build(gathered, DataFolder.in(mc.gameDirectory.toPath())), mc.gameDirectory.toPath());
			} catch (IOException e) {
				throw new AssertionError(e);
			}
		});
		System.out.println("[excluded] report " + zip.toAbsolutePath());
	}

	private static void hudShot(ClientGameTestContext context, String name) {
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			Surveyor.HUD.setLayout(HudLayout.fromJson(BOX));
			Surveyor.HUD.testPlace(true, false);
		});
		context.waitTicks(60);
		context.takeScreenshot(name);
		context.runOnClient(mc -> Surveyor.HUD.testPlace(null, null));
	}
}
