package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.Archived;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.settings.LooksSettings;
import dev.skysurveyor.settings.LooksSettings.Highlight;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.gametest.ShotKit.*;

final class SurveyorShots {
	private SurveyorShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		byDay(context, false);
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		shot(context, "ui-sessions" + end);
		hoverLabel(context, clock(sessions().get(3).start()));
		shot(context, "ui-sessions-row" + end);
		parkCursor(context);
		clickButton(context, "?");
		shot(context, "ui-sessions-help" + end);
		clickButton(context, "?");
		looks(context, end);
		picking(context, scale, end);
		layout(context, end);
		manyGems(context, scale, end);
		openSession(context, scale, end);
		if (scale > 2) keptDetails(context);
		else archivedInStats(context);
		newPlayer(context, end);
		ReviewShots.perScale(context, scale);
		if (scale == 2) {
			SessionWalk.run(context, end);
			byDay(context, false);
			context.setScreen(SurveyorScreen::new);
			context.waitTicks(5);
		}
		if (scale == 4) {
			clickButton(context, "");
			shot(context, "ui-sessions-folded" + end);
			clickButton(context, "Sessions");
		}
	}

	private static void looks(ClientGameTestContext context, String end) {
		looks(context, LooksSettings.DEFAULTS.withPanels(LooksSettings.MIN_PANELS).withHighlight(Highlight.AQUA));
		shot(context, "ui-look-clear" + end);
		looks(context, LooksSettings.DEFAULTS.withPanels(100).withHighlight(Highlight.PINK));
		shot(context, "ui-look-solid" + end);
		looks(context, LooksSettings.DEFAULTS);
	}

	private static void looks(ClientGameTestContext context, LooksSettings looks) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(looks)));
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
	}

	private static void picking(ClientGameTestContext context, int scale, String end) {
		drag(context, label(clock(sessions().get(1).start())), label(clock(sessions().get(3).start())));
		if (scale > 2) clickButton(context, "Details");
		shot(context, "ui-sessions-picked" + end);
		if (scale == 2) {
			clickButton(context, "Layout");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(3);
			shown(context, button("Archive 3"), "the picked sessions after Esc on Layout");
		}
		clickButton(context, "Group");
		context.getInput().typeChars("Peridot evening");
		shot(context, "ui-sessions-group" + end);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		shot(context, "ui-sessions-grouped" + end);
		clickButton(context, "Archive 3");
		context.waitTicks(3);
		shot(context, "ui-sessions-undo" + end);
		clickButton(context, "Undo");
		context.waitTicks(3);
		rightClick(context, label(clock(sessions().get(4).start())));
		context.waitTicks(3);
		if (scale > 2) clickButton(context, "Details");
		shot(context, "ui-sessions-one" + end);
		if (scale > 2) clickButton(context, "Details");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.runOnClient(mc -> Surveyor.sessionBook(Surveyor.JOURNAL.sessionBook().withoutGroup(sessions().get(1).id())));
		context.waitTicks(3);
	}

	private static void layout(ClientGameTestContext context, String end) {
		clickButton(context, "Layout");
		shot(context, "ui-sessions-layout" + end);
		clickButton(context, "Day");
		context.waitTicks(3);
		UIComponent built = context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().getFirst());
		context.waitTicks(3);
		if (context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().getFirst()) != built) throw new AssertionError("Layout keeps rebuilding the screen");
		clickButton(context, "Done");
		shot(context, "ui-sessions-day" + end);
		clickLabel(context, "4 sessions");
		shot(context, "ui-sessions-day-open" + end);
		byDay(context, false);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournalLayout(s.journalLayout().withSessions(List.of("gems", "length", "coleweight", "coins")))));
		context.waitTicks(3);
		shown(context, label("Coleweight"), "the Coleweight column");
		shot(context, "ui-sessions-coleweight" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournalLayout(s.journalLayout().withSessions(null))));
		context.waitTicks(3);
	}

	private static void manyGems(ClientGameTestContext context, int scale, String end) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		JournalEntry mined = before.stream().filter(e -> e.gems() != null && e.gems().fineEquivalent() > 100).findFirst().orElseThrow();
		List<JournalEntry> shafts = new ArrayList<>(before);
		long session = before.getLast().enteredAt() + 86_400_000L;
		for (String gem : List.of("Jasper", "Ruby", "Opal", "Topaz", "Aquamarine")) {
			shafts.add(TestJournal.ofGem(mined, gem, session, session + (shafts.size() - before.size() + 1) * 900_000L));
		}
		context.runOnClient(mc -> TestJournal.showShafts(shafts));
		context.waitTicks(10);
		shown(context, label("+3"), "the count of the other gems");
		if (scale == 2) for (String column : List.of("Time", "Shafts", "Coins", "Coins / h")) shown(context, label(column), column);
		shot(context, "ui-sessions-gems" + end);
		context.runOnClient(mc -> TestJournal.showShafts(before));
		context.waitTicks(10);
	}

	private static void openSession(ClientGameTestContext context, int scale, String end) {
		SessionSummary biggest = biggestSession(context);
		int at = sessions().indexOf(biggest);
		for (int i = 0; i < 30; i++) context.getInput().pressKey(InputConstants.KEY_UP);
		for (int i = 0; i < at; i++) context.getInput().pressKey(InputConstants.KEY_DOWN);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		shot(context, "ui-session" + end);
		if (scale > 2) {
			clickButton(context, "Details");
			shot(context, "ui-session-details" + end);
			clickButton(context, "Details");
		}
		clickLabel(context, "Jasper crystal");
		shot(context, "ui-session-shaft" + end);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		clickLabel(context, "26 not mined");
		shot(context, "ui-session-fold" + end);
		rightClick(context, label("Topaz 1"));
		shot(context, "ui-session-left-out" + end);
		rightClick(context, label("Topaz 1"));
		drag(context, nthLabel("Jasper crystal", 0), nthLabel("Jasper crystal", 1));
		if (scale > 2) clickButton(context, "Details");
		shot(context, "ui-session-picked" + end);
		if (scale > 2) clickButton(context, "Details");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		clickLabel(context, "26 not mined");
		if (scale == 2) {
			clickButton(context, "Layout");
			shot(context, "ui-session-layout" + end);
			clickButton(context, "Done");
			clickLabel(context, "Coins");
			hoverLabel(context, "Mined gems");
			shot(context, "ui-session-sorted" + end);
			parkCursor(context);
			clickLabel(context, "▼ Coins");
			clickLabel(context, "▲ Coins");
		}
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		shot(context, "ui-sessions-back" + end);
	}

	// Details open from the last session take the list's place, so this session's list was never built
	private static void keptDetails(ClientGameTestContext context) {
		SessionSummary biggest = biggestSession(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withScreen(s.screen().withDetails(true))));
		clickLabel(context, clock(sessions().get(2).start()));
		context.waitTicks(5);
		context.getInput().holdControl();
		context.getInput().pressKey(InputConstants.KEY_A);
		context.getInput().releaseControl();
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen)) throw new AssertionError("Ctrl+A in Details closed the screen");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withScreen(s.screen().withDetails(false))));
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		shown(context, label(clock(biggest.start())), "the list");
	}

	private static void archivedInStats(ClientGameTestContext context) {
		StatsRange range = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journal().statsRange());
		String usual = context.computeOnClient(mc -> {
			Surveyor.archive(Surveyor.JOURNAL.archived().with(sessions().stream().skip(10).map(SessionSummary::id).toList()));
			Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withStatsRange(StatsRange.LAST_5_SESSIONS)));
			return Format.duration(JournalStats.averageSearch(Surveyor.JOURNAL.entries()));
		});
		context.waitTicks(5);
		clickButton(context, "Layout");
		click(context, sibling(label("Archived sessions…"), 2), "archived switch");
		clickButton(context, "Done");
		clickButton(context, "Stats");
		context.waitTicks(5);
		String shown = context.computeOnClient(mc -> ((LabelComponent) sibling(label("All-time average"), 2).find(root(mc))).text().getString());
		if (!shown.replaceAll("§.", "").equals(usual)) throw new AssertionError("All-time average is " + shown + " with archived sessions shown, was " + usual);
		context.runOnClient(mc -> {
			Surveyor.archive(Archived.NONE);
			Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withStatsRange(range)));
		});
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
	}

	private static void newPlayer(ClientGameTestContext context, String end) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		context.runOnClient(mc -> TestJournal.showShafts(List.of()));
		context.waitTicks(5);
		shown(context, label("No shafts yet"), "the empty list");
		if (has(context, button("Layout"))) throw new AssertionError("Layout with nothing to lay out");
		shot(context, "ui-sessions-empty" + end);
		context.runOnClient(mc -> TestJournal.showShafts(before));
		context.waitTicks(5);
	}

	static void byDay(ClientGameTestContext context, boolean on) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withByDay(on))));
		context.waitTicks(3);
	}

	static void smallWindow(ClientGameTestContext context) {
		if (cantResize("journal at 720p")) return;
		context.getInput().resizeWindow(1280, 720);
		setScale(context, 2);
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		shot(context, "ui-sessions-720p");
		context.getInput().resizeWindow(1920, 1080);
		setScale(context, 2);
	}
}
