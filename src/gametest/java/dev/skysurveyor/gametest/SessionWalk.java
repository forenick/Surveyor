package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.settings.JournalLayout;

import static dev.skysurveyor.gametest.ShotKit.*;

// what a session can hold besides plain shafts, also while it's open
final class SessionWalk {
	private static final long FLASK_SESSION = 1795111426658L;
	private static final Map<String, Long> GEMS = Map.of("Flawed Jade Gemstone", 9_000L);

	private SessionWalk() {
	}

	static void run(ClientGameTestContext context, String end) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		List<MiningEntry> mining = context.computeOnClient(mc -> List.copyOf(TestJournal.<MiningEntry>journalList("shownMining")));
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		clickLabel(context, "19:03");
		click(context, r -> findEnding(r, " not mined"), "not mined fold");
		context.waitTicks(3);
		int lines = context.computeOnClient(mc -> flaskLines(root(mc)).size());
		if (lines != 4) throw new AssertionError("Flask line pieces: " + lines);
		shot(context, "ui-walk-flask" + end);
		click(context, r -> flaskLines(r).getLast(), "last flask line");
		context.waitTicks(3);
		shown(context, label("4 shafts"), "picked shafts after a flask line click");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		whileOpen(context, before, end);
		shift(context, end);
		card(context, end);
		columnDrag(context, end);
		noShafts(context, end);
		context.runOnClient(mc -> {
			List<MiningEntry> shown = TestJournal.journalList("shownMining");
			shown.clear();
			shown.addAll(mining);
			TestJournal.showShafts(before);
		});
		context.setScreen(() -> null);
	}

	private static void whileOpen(ClientGameTestContext context, List<JournalEntry> before, String end) {
		shown(context, label("5 shafts"), "the session before a new shaft");
		int at = before.indexOf(before.stream().filter(e -> e.sessionId() == FLASK_SESSION).toList().getLast());
		JournalEntry last = before.get(at);
		List<JournalEntry> more = new ArrayList<>(before);
		more.add(at + 1, TestJournal.moved(last, FLASK_SESSION, last.enteredAt() + last.durationMillis() + 60_000));
		context.runOnClient(mc -> {
			TestJournal.<MiningEntry>journalList("shownMining").add(new MiningEntry(1, FLASK_SESSION, last.enteredAt() - 1_000, GEMS, false, Map.of()));
			TestJournal.showShafts(more);
		});
		context.waitTicks(5);
		shown(context, label("6 shafts"), "a shaft that came in while the session was open");
		shown(context, label("Outside shafts"), "outside row");
		hoverLabel(context, "Outside shafts");
		shot(context, "ui-walk-outside" + end);
		parkCursor(context);
		JournalLayout layout = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout());
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournalLayout(layout.withShafts(List.of("inside", "corpses")))));
		context.waitTicks(5);
		shown(context, label("Outside shafts"), "outside row without Mined and Coins");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournalLayout(layout)));
		context.waitTicks(5);
	}

	private static void shift(ClientGameTestContext context, String end) {
		hoverLabel(context, "Coins from");
		shot(context, "ui-walk-coins" + end);
		context.getInput().holdKey(InputConstants.KEY_LSHIFT);
		context.waitTicks(3);
		shot(context, "ui-walk-coins-shift" + end);
		context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
		parkCursor(context);
	}

	private static void card(ClientGameTestContext context, String end) {
		clickButton(context, "Copy card");
		parkCursor(context);
		CardShots.cardDone(context, "ui-walk-card" + end);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		shown(context, button("Copy card"), "the session after Esc on the card");
		shown(context, button("< Sessions"), "the session after Esc on the card");
	}

	private static void columnDrag(ClientGameTestContext context, String end) {
		clickButton(context, "Layout");
		hover(context, lastLabel("Coins"), "Coins row");
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] to = context.computeOnClient(mc -> center(mc, need(mc, lastLabel("Spawn"), "Spawn row")));
		context.getInput().setCursorPos(to[0], to[1] - 4);
		context.waitTicks(3);
		shot(context, "ui-walk-drag" + end);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(3);
		List<String> saved = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shafts());
		if (saved == null || !saved.subList(0, 3).equals(List.of("shaft", "coins", "spawn"))) throw new AssertionError("Columns after a drag: " + saved);
		clickButton(context, "Reset");
		clickButton(context, "Done");
		if (context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shafts()) != null) throw new AssertionError("Reset kept the columns");
	}

	private static void noShafts(ClientGameTestContext context, String end) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		context.runOnClient(mc -> {
			long now = System.currentTimeMillis();
			Surveyor.JOURNAL.newSession(now);
			TestJournal.<MiningEntry>journalList("shownMining").add(new MiningEntry(1, Surveyor.JOURNAL.activeSession(now).id(), now, GEMS, false, Map.of()));
		});
		context.waitTicks(5);
		shown(context, SessionWalk::findStarting, "the line of a session without a shaft");
		shot(context, "ui-walk-started" + end);
		context.runOnClient(mc -> Surveyor.JOURNAL.endSession(System.currentTimeMillis()));
		context.waitTicks(5);
		if (has(context, SessionWalk::findStarting)) throw new AssertionError("The line stayed after the session ended");
	}

	private static UIComponent findStarting(UIComponent root) {
		return search(root, c -> c instanceof LabelComponent label && label.text().getString().contains("Session started."));
	}

	private static List<UIComponent> flaskLines(UIComponent component) {
		List<UIComponent> out = new ArrayList<>();
		if ("flask-line".equals(component.id())) out.add(component);
		if (component instanceof ParentUIComponent parent) parent.children().forEach(c -> out.addAll(flaskLines(c)));
		return out;
	}
}
