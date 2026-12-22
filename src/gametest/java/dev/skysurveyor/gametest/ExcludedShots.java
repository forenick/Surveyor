package dev.skysurveyor.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.report.LiveReport;
import dev.skysurveyor.report.ReportOptions;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.util.DataFolder;

import static dev.skysurveyor.gametest.ShotKit.*;

public class ExcludedShots implements FabricClientGameTest {
	private static final String BOX = """
			{"version":3,"boxes":[{"id":"money","title":"Money","showTitle":true,"showInShaft":true,"showInMines":true,"showElsewhere":false,
			"background":"FRAME","scale":1.0,"align":"LEFT","labelColor":"7","valueColor":"f","anchorX":"START","anchorY":"START",
			"offsetX":3,"offsetY":37,"lines":[
			{"value":"coins","prefix":"Coins: ","shown":true,"format":0,"range":"ALL_TIME"},
			{"value":"coins_per_shaft","prefix":"Coins/shaft: ","shown":true,"format":0,"range":"ALL_TIME"},
			{"value":"drops","prefix":"","shown":true,"format":0,"range":"ALL_TIME"}]}]}""";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (mode("fresh") || mode("badges") || mode("pity") || mode("calc") || mode("picked") || System.getProperty("skysurveyor.report") != null || !wants("journal")) {
			return;
		}
		context.getInput().resizeWindow(1920, 1080);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			parkCursor(context);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withByDay(true))));
			for (int i = 0; i < 200 && !context.computeOnClient(mc -> Surveyor.MONEY.canExclude(Surveyor.JOURNAL.entries().getLast())); i++) {
				context.waitTicks(5);
			}
			SessionSummary session = biggestSession(context);
			JournalEntry entry = context.computeOnClient(mc -> session.entries().stream().filter(e -> Surveyor.MONEY.valuer().value(e) != null)
					.max(Comparator.comparingDouble(e -> Surveyor.MONEY.valuer().value(e).net())).orElseThrow());
			String at = context.computeOnClient(mc -> ChatFormatting.stripFormatting(CoinBreakdown.coins(Surveyor.MONEY.valuer().value(entry).net())));
			System.out.println("[excluded] shaft " + entry.shaftId() + " entered " + clock(entry.enteredAt()) + ", own coins " + at);
			HudLayout layout = context.computeOnClient(mc -> Surveyor.HUD.layout());

			setScale(context, 2);
			hudShot(context, "excluded-hud-before-scale2");
			openSession(context, session);
			pressButton(context, "Stats");
			shot(context, "excluded-stats-before-scale2");
			for (int scale : new int[] {2, 3, 4}) {
				setScale(context, scale);
				openSession(context, session);
				if (scale == 2) shot(context, "excluded-session-before-scale2");
				press(context, row(at), InputConstants.MOUSE_BUTTON_RIGHT, "row " + at);
				context.waitTicks(10);
				if (!context.computeOnClient(mc -> Surveyor.MONEY.excluded().has(entry))) throw new AssertionError("right-click didnt exclude " + at);
				shot(context, "excluded-row-scale" + scale);
				hoverStart(context, row(at), "row " + at);
				shot(context, "excluded-row-hover-scale" + scale);
				press(context, row(at), InputConstants.MOUSE_BUTTON_LEFT, "row " + at);
				context.waitTicks(10);
				reveal(context, button("Count in money"), "Count in money");
				parkCursor(context);
				shot(context, "excluded-detail-scale" + scale);
				if (scale == 2) {
					printFile(context);
					report(context, session);
					pressButton(context, "Stats");
					shot(context, "excluded-stats-after-scale2");
					hudShot(context, "excluded-hud-after-scale2");
					openSession(context, session);
					press(context, row(at), InputConstants.MOUSE_BUTTON_LEFT, "row " + at);
					context.waitTicks(10);
				}
				reveal(context, button("Count in money"), "Count in money");
				press(context, button("Count in money"), InputConstants.MOUSE_BUTTON_LEFT, "Count in money");
				context.waitTicks(10);
				if (context.computeOnClient(mc -> Surveyor.MONEY.excluded().has(entry))) throw new AssertionError("button didnt count " + at + " again");
				if (scale == 2) {
					reveal(context, button("Exclude from money"), "Exclude from money");
					parkCursor(context);
					shot(context, "excluded-back-scale2");
				}
			}
			printFile(context);
			context.runOnClient(mc -> Surveyor.HUD.setLayout(layout));
			context.setScreen(() -> null);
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

	private static void printFile(ClientGameTestContext context) {
		context.waitTicks(20);
		Path file = context.computeOnClient(mc -> DataFolder.in(mc.gameDirectory.toPath()).resolve(Excluded.FILE));
		try {
			System.out.println("[excluded] " + file.getFileName() + ": " + (Files.exists(file) ? Files.readString(file) : "missing"));
		} catch (IOException e) {
			throw new AssertionError(e);
		}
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

	private static void openSession(ClientGameTestContext context, SessionSummary session) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		press(context, label(clock(session.start())), InputConstants.MOUSE_BUTTON_LEFT, "session " + clock(session.start()));
		context.waitTicks(10);
	}

	private static void pressButton(ClientGameTestContext context, String text) {
		press(context, button(text), InputConstants.MOUSE_BUTTON_LEFT, text);
		context.waitTicks(10);
	}

	private static void press(ClientGameTestContext context, Finder finder, int mouse, String what) {
		hoverStart(context, finder, what);
		context.getInput().pressMouse(mouse);
		parkCursor(context);
	}

	private static void hoverStart(ClientGameTestContext context, Finder finder, String what) {
		reveal(context, finder, what);
		double[] at = context.computeOnClient(mc -> {
			UIComponent c = need(mc, finder, what);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(c.x() + Math.min(c.width(), 20) / 2.0) * scale, (c.y() + c.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(3);
	}

	private static Finder row(String cell) {
		return r -> {
			List<LabelComponent> all = new ArrayList<>();
			allLabels(r, cell, all);
			List<LabelComponent> inRows = all.stream().filter(l -> l.parent() instanceof ParentUIComponent row && row.children().size() >= 3).toList();
			if (inRows.size() > 1) throw new AssertionError(inRows.size() + " rows show " + cell);
			return inRows.isEmpty() ? null : inRows.getFirst();
		};
	}
}
