package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.screen.JournalScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class SessionShots {
	static void run(ClientGameTestContext context) {
		long grouped = 1795284742981L;
		String named = "Jade & Amber run";
		String groupedClock = context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0),
				Surveyor.JOURNAL.breaks()).stream().filter(s -> s.id() == grouped).map(s -> clock(s.start())).findFirst().orElseThrow());
		SessionBook seeded = context.computeOnClient(mc -> Surveyor.JOURNAL.sessionBook());
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			shown(context, label(named), "named session row");
			context.takeScreenshot("sessions-scale" + scale);
			click(context, groupBar(groupedClock), "group bar");
			context.waitTicks(10);
			shown(context, label("Flask week"), "group title on the panel");
			context.takeScreenshot("sessions-group-scale" + scale);
			rightClick(context, groupBar(groupedClock));
			context.waitTicks(10);
			shown(context, button("Ungroup"), "group popup");
			context.takeScreenshot("sessions-popup-scale" + scale);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
			if (has(context, button("Ungroup"))) throw new AssertionError("Esc left the group popup open");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
			rightClick(context, label(named));
			context.waitTicks(10);
			shown(context, label("Note"), "note box");
			context.takeScreenshot("sessions-one-scale" + scale);
			if (scale == 2) {
				hover(context, label(named), "named row");
				context.waitTicks(5);
				context.takeScreenshot("sessions-hover-scale2");
				double[] name = context.computeOnClient(mc -> center(mc, need(mc, r -> findBox(r, named), "name box")));
				context.getInput().setCursorPos(name[0], name[1]);
				context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
				context.waitTicks(2);
				context.getInput().pressKey(InputConstants.KEY_END);
				for (int i = 0; i < named.length(); i++) context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
				context.getInput().typeChars("Renamed");
				context.getInput().pressKey(InputConstants.KEY_RETURN);
				context.waitTicks(10);
				String saved = context.computeOnClient(mc -> Surveyor.JOURNAL.sessionBook().name(1795287371827L));
				if (!"Renamed".equals(saved)) throw new AssertionError("Name after Enter: " + saved);
				shown(context, label("Renamed"), "renamed row");
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
				drag(context, label("Renamed"), label(groupedClock));
				context.waitTicks(10);
				click(context, button("Group"), "Group");
				context.waitTicks(10);
				context.takeScreenshot("sessions-new-group-scale2");
				context.getInput().typeChars("Test run");
				context.getInput().pressKey(InputConstants.KEY_RETURN);
				context.waitTicks(10);
				SessionBook.Group made = context.computeOnClient(mc -> Surveyor.JOURNAL.sessionBook().group(1795287371827L));
				if (made == null || !"Test run".equals(made.name()) || !made.has(grouped)) throw new AssertionError("Group after Enter: " + made);
				context.takeScreenshot("sessions-grouped-scale2");
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
				clickButton(context, "By session");
				context.waitTicks(5);
				parkCursor(context);
				context.takeScreenshot("sessions-by-session-scale2");
				clickButton(context, "By day");
				context.waitTicks(5);
				context.runOnClient(mc -> Surveyor.sessionBook(seeded));
			}
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
		}
		flaskLineShots(context);
		context.setScreen(() -> null);
	}

	private static void flaskLineShots(ClientGameTestContext context) {
		long flask = 1795287371827L;
		Finder fold = r -> findEnding(r, " not mined");
		for (int scale : List.of(2, 3)) {
			setScale(context, scale);
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			context.runOnClient(mc -> {
				List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
				((JournalScreen) mc.gui.screen()).openSession(all.stream().filter(s -> s.id() == flask).findFirst().orElseThrow());
			});
			context.waitTicks(10);
			click(context, fold, "not mined fold");
			context.waitTicks(10);
			int lines = context.computeOnClient(mc -> flaskLines(root(mc)).size());
			if (lines != 5) throw new AssertionError("Flask line pieces: " + lines);
			shot(context, "flask-lines-scale" + scale);
			hover(context, r -> flaskLines(r).getFirst(), "first flask line");
			shot(context, "flask-line-hover-scale" + scale);
			click(context, r -> flaskLines(r).getLast(), "last flask line");
			context.waitTicks(10);
			shown(context, label("3 shafts"), "picked panel after a flask line click");
			shot(context, "flask-line-picked-scale" + scale);
			if (scale == 2) {
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
				for (int i = 0; i < 3; i++) {
					click(context, label("Spawn…"), "spawn header");
					context.waitTicks(5);
					if (i == 0) {
						if (has(context, r -> flaskLines(r).isEmpty() ? null : r)) throw new AssertionError("Flask lines drawn while sorted by Spawn");
						shot(context, "flask-lines-sorted-scale2");
					}
				}
			}
			context.setScreen(() -> null);
			context.waitTicks(5);
		}
	}

	private static List<UIComponent> flaskLines(UIComponent component) {
		List<UIComponent> out = new ArrayList<>();
		if ("flask-line".equals(component.id())) out.add(component);
		if (component instanceof ParentUIComponent parent) parent.children().forEach(c -> out.addAll(flaskLines(c)));
		return out;
	}

	private static Finder groupBar(String rowText) {
		return r -> {
			UIComponent at = findLabel(r, rowText);
			while (at != null) {
				if (at instanceof ParentUIComponent parent) {
					for (UIComponent child : parent.children()) {
						if (child.positioning().get().type == Positioning.Type.ABSOLUTE && child.width() == 3) return child;
					}
				}
				at = at.parent();
			}
			return null;
		};
	}

	private static TextBoxComponent findBox(UIComponent component, String text) {
		if (component instanceof TextBoxComponent box && box.getValue().equals(text)) return box;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				TextBoxComponent found = findBox(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}
}
