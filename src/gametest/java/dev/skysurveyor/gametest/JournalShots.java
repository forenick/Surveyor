package dev.skysurveyor.gametest;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ItemComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.settings.JournalLayout;

import static dev.skysurveyor.gametest.ShotKit.*;

final class JournalShots {
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
	private static String biggest;

	static void perScale(ClientGameTestContext context, int scale) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("journal-scale" + scale);
		pageBar(context, "overview", scale);
		helpShot(context, "journal-help-scale" + scale);
		clickButton(context, "By session");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("journal-by-session-scale" + scale);
		clickButton(context, "By day");
		context.waitTicks(5);
		parkCursor(context);
		flaskShot(context, scale);

		if (biggest == null) biggest = clock(biggestSession(context).start());
		overviewShots(context, scale, biggest);
		click(context, label(biggest), "session " + biggest);
		context.waitTicks(10);
		context.takeScreenshot("session-scale" + scale);
		helpShot(context, "session-help-scale" + scale);
		foldShots(context, scale);
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("session-shaft-scale" + scale);
		layoutShots(context, scale);
		cardShots(context, scale);
	}

	static void extras(ClientGameTestContext context) {
		overviewExtras(context, biggest);
		sessionExtras(context, biggest);
		rareDropShot(context);
	}

	private static void overviewExtras(ClientGameTestContext context, String biggest) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		if (has(context, label("Lapis"))) {
			hover(context, label("Lapis"), "Lapis header");
			shot(context, "overview-header-tip-scale2");
		} else {
			skip("overview-header-tip (no Lapis column)");
		}
		maybeHover(context, label("Avg spawn"), "overview-spawn-tip-scale2");
		maybeHover(context, label("Coins / h"), "overview-coinrate-tip-scale2");
		hover(context, label(biggest), "session row");
		shot(context, "overview-row-hover-scale2");
		hover(context, sibling(label(biggest), 1), "session length");
		shot(context, "overview-length-tip-scale2");
		String day = DAY.format(Instant.ofEpochMilli(biggestSession(context).start()).atZone(ZoneId.systemDefault()));
		if (has(context, label(day))) {
			hover(context, label(day), "day row");
			shot(context, "overview-day-hover-scale2");
			hover(context, sibling(label(day), 1), "day length");
			shot(context, "overview-day-length-tip-scale2");
		} else {
			skip("overview-day-hover (no " + day + " day row)");
		}
		hover(context, button("Settings"), "Settings button");
		shot(context, "topbar-hover-scale2");
		hover(context, button("Calculator (WIP)"), "Calculator tab");
		shot(context, "topbar-calculator-tip-scale2");
		parkCursor(context);
	}

	private static void layoutShots(ClientGameTestContext context, int scale) {
		hover(context, label("Shaft"), "Shaft header");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel after a right-click");
		context.takeScreenshot("layout-scale" + scale);

		for (String add : List.of("Exit", "Pristine")) {
			click(context, lastLabel(add), add + " row");
			context.waitTicks(5);
		}
		click(context, lastLabel("Powder"), "Powder row");
		context.waitTicks(5);
		List<String> picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (!picked.equals(List.of("number", "shaft", "time", "spawn", "inside", "corpses", "mined", "eff", "exit", "pristine", "right", "coins"))) {
			throw new AssertionError("Layout after 3 clicks: " + picked);
		}
		context.takeScreenshot("layout-changed-scale" + scale);

		hover(context, lastLabel("Pristine"), "Pristine row");
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] to = context.computeOnClient(mc -> {
			UIComponent target = need(mc, lastLabel("Corpses"), "Corpses row");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(target.x() + 20) * guiScale, (target.y() + 2) * guiScale};
		});
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-row-drag-scale" + scale);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("pristine") != picked.indexOf("corpses") - 1) throw new AssertionError("Pristine not before Corpses: " + picked);
		double[] free = context.computeOnClient(mc -> {
			UIComponent coins = need(mc, label("Coins"), "Coins header");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(coins.x() + 1) * guiScale, (coins.y() + 4) * guiScale};
		});
		hover(context, label("Corpses"), "Corpses header");
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(free[0], free[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-title-side-scale" + scale);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("corpses") != picked.indexOf("right") + 1) throw new AssertionError("Corpses not on the right: " + picked);
		reveal(context, label("Right"), "Right heading");
		hover(context, lastLabel("Inside"), "Inside row");
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] under = context.computeOnClient(mc -> {
			UIComponent heading = need(mc, label("Right"), "Right heading").parent();
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(heading.x() + 20) * guiScale, (heading.y() + heading.height() - 2) * guiScale};
		});
		context.getInput().setCursorPos(under[0], under[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-row-side-scale" + scale);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("inside") != picked.indexOf("right") + 1) throw new AssertionError("Inside not first on the right: " + picked);
		context.takeScreenshot("layout-sides-scale" + scale);

		for (String add : List.of("Mayhem", "Cold", "Scrap", "Blocks", "In boost", "Campfire")) {
			click(context, lastLabel(add), add + " row");
			context.waitTicks(5);
		}
		context.takeScreenshot("layout-full-scale" + scale);
		if (has(context, label("no room"))) {
			reveal(context, label("no room"), "no room row");
			parkCursor(context);
			context.waitTicks(5);
			context.takeScreenshot("layout-no-room-scale" + scale);
		} else {
			skip("layout-no-room-scale" + scale);
		}
		double[] shaft = context.computeOnClient(mc -> {
			UIComponent target = need(mc, label("Shaft"), "Shaft header");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(target.x() + 1) * guiScale, (target.y() + 4) * guiScale};
		});
		hover(context, label("Coins"), "Coins header");
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(shaft[0], shaft[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-title-drag-scale" + scale);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("coins") != picked.indexOf("shaft") - 1) throw new AssertionError("Coins not before Shaft: " + picked);
		double[] mined = context.computeOnClient(mc -> center(mc, need(mc, label("Mined"), "Mined header")));
		context.getInput().setCursorPos(mined[0], mined[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(mined[0] + 10, mined[1] + 40 * scale);
		context.waitTicks(5);
		context.takeScreenshot("layout-title-hide-scale" + scale);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.contains("mined")) throw new AssertionError("Mined still shown: " + picked);
		click(context, label("Shaft"), "Shaft header in edit mode");
		context.waitTicks(5);
		if (scale == 2) context.takeScreenshot("layout-sorted-scale2");
		click(context, label("Shaft…"), "Shaft header");
		context.waitTicks(5);
		click(context, label("Shaft…"), "Shaft header");
		context.waitTicks(5);

		click(context, button("Done"), "Done");
		context.waitTicks(10);
		context.takeScreenshot("layout-done-scale" + scale);

		click(context, button("Edit layout"), "Edit layout button");
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel from the Edit layout button");
		context.takeScreenshot("layout-link-scale" + scale);
		helpShot(context, "layout-help-scale" + scale);
		click(context, button("Reset"), "Reset");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout()).equals(JournalLayout.DEFAULTS)) {
			throw new AssertionError("Reset left a layout");
		}
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		shown(context, button("< Session"), "shaft details after esc");
	}

	private static void flaskShot(ClientGameTestContext context, int scale) {
		if (!has(context, label("19:03"))) {
			skip("overview-flask (no 19:03 row)");
			return;
		}
		hover(context, sibling(label("19:03"), 1), "fiesta mark");
		shot(context, "overview-fiesta-scale" + scale);
		hover(context, sibling(label("19:03"), 2), "flask mark");
		shot(context, "overview-flask-scale" + scale);
		parkCursor(context);
	}

	private static void overviewShots(ClientGameTestContext context, int scale, String session) {
		reveal(context, label(session), "session " + session);
		rightClick(context, label(session));
		context.waitTicks(10);
		shown(context, button("Stats for these"), "picked panel after a right-click on a session");
		hover(context, label("Shafts"), "Shafts header");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel on the overview");
		if (has(context, button("Stats for these"))) throw new AssertionError("Picked panel next to the layout panel");
		reveal(context, label(session), "session " + session);
		rightClick(context, label(session));
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel after a right-click on a row");
		if (has(context, button("Stats for these"))) throw new AssertionError("A right-click picked in edit mode");
		context.takeScreenshot("layout-overview-scale" + scale);
		for (String add : List.of("Mined", "Coins / shaft")) {
			click(context, lastLabel(add), add + " row");
			context.waitTicks(5);
		}
		click(context, lastLabel("Lapis"), "Lapis row");
		context.waitTicks(5);
		List<String> picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().sessionList());
		if (!picked.equals(List.of("date", "start", "length", "shafts", "spawn", "rate", "powder", "mined", "perShaft", "right", "coins", "coinRate"))) {
			throw new AssertionError("Overview layout after 3 clicks: " + picked);
		}
		click(context, label(session), "session " + session + " in edit mode");
		context.waitTicks(5);
		shown(context, label("Not shown"), "still the overview after a row click");
		context.takeScreenshot("layout-overview-changed-scale" + scale);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
		context.takeScreenshot("journal-layout-changed-scale" + scale);

		hover(context, label("Shafts"), "Shafts header");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		click(context, button("Reset"), "Reset");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout()).equals(JournalLayout.DEFAULTS)) {
			throw new AssertionError("Reset left a layout");
		}
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		if (has(context, label("Not shown"))) throw new AssertionError("Esc left the layout panel open");
	}

	private static void cardShots(ClientGameTestContext context, int scale) {
		click(context, button("< Session"), "back to the session card");
		context.waitTicks(5);
		hover(context, label("Avg spawn"), "Avg spawn on the card");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Session card"), "card part after a right-click on the card");
		context.takeScreenshot("layout-card-scale" + scale);

		for (String flip : List.of("Coins / shaft", "Fastest spawn", "Shafts / h")) {
			click(context, label(flip), flip + " row");
			context.waitTicks(5);
		}
		hover(context, label("Coins / h"), "Coins / h row");
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		reveal(context, label("Length"), "Length row");
		double[] to = context.computeOnClient(mc -> {
			UIComponent target = need(mc, label("Length"), "Length row");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(target.x() + 20) * guiScale, (target.y() + 2) * guiScale};
		});
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(5);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		List<String> card = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().cardList());
		if (!card.equals(List.of("coinRate", "length", "shafts", "spawn", "corpses", "powder", "eff", "coins", "perShaft", "fastest"))) {
			throw new AssertionError("Card after 3 clicks and a drag: " + card);
		}
		context.takeScreenshot("layout-card-changed-scale" + scale);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
		shown(context, label("Fastest spawn"), "new number on the card");
		context.takeScreenshot("session-card-changed-scale" + scale);
		if (scale == 2) {
			hover(context, label("Coins / shaft"), "Coins / shaft on the card");
			shot(context, "session-card-per-shaft-tip-scale2");
		}

		hover(context, label("Shaft"), "Shaft header");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		context.takeScreenshot("layout-both-scale" + scale);
		click(context, button("Reset"), "Reset");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout()).equals(JournalLayout.DEFAULTS)) {
			throw new AssertionError("Reset left a layout");
		}
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		shown(context, label("Avg spawn"), "session card after esc");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
	}

	private static void rareDropShot(ClientGameTestContext context) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		context.runOnClient(mc -> {
			List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
			((JournalScreen) mc.gui.screen()).openSession(all.stream().filter(s -> s.id() == 1794776185033L).findFirst().orElseThrow());
		});
		context.waitTicks(10);
		hover(context, label("Coins / h"), "card Coins / h line");
		shot(context, "session-rare-drops-tip-scale2");
		parkCursor(context);
		context.setScreen(() -> null);
	}

	private static void sessionExtras(ClientGameTestContext context, String biggest) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		click(context, label(biggest), "session " + biggest);
		context.waitTicks(10);
		SessionSummary session = biggestSession(context);
		String other = session.entries().size() > 2 ? ShaftNames.defaults().shaftName(session.entries().get(2).shaftId()) : null;
		if (other != null && has(context, label(other))) {
			hover(context, label(other), "shaft row");
			shot(context, "session-row-hover-scale2");
		} else {
			skip("session-row-hover (no 3rd shaft id)");
		}
		hover(context, label("Corpses"), "Corpses header");
		shot(context, "session-header-tip-scale2");
		hover(context, label("Mined"), "Mined header");
		shot(context, "session-mined-header-tip-scale2");
		maybeHover(context, label("Shaft"), "session-shaft-header-tip-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withVanguardSales(true))));
		context.waitTicks(20);
		hover(context, lastLabel("Coins"), "card Coins line");
		shot(context, "session-coins-tip-scale2");
		context.getInput().holdShift();
		context.waitTicks(5);
		shot(context, "session-coins-shift-scale2");
		context.getInput().releaseShift();
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withVanguardSales(false))));
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE
				.withCount(ItemRules.part(ShaftValue.Part.SCRAP), false).withCount(ItemRules.gem("Amethyst"), false)))));
		context.waitTicks(10);
		hover(context, label("Shafts / h"), "card Shafts / h line");
		hover(context, lastLabel("Coins"), "card Coins line");
		shot(context, "session-coins-not-counted-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE))));
		context.waitTicks(10);
		hover(context, label("Shafts / h"), "card Shafts / h line");
		shot(context, "session-rate-tip-scale2");
		maybeHover(context, label("Efficiency"), "session-card-efficiency-tip-scale2");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		hover(context, button("< Session"), "< Session button");
		shot(context, "session-to-card-hover-scale2");
		click(context, button("< Session"), "< Session button");
		context.waitTicks(5);
		shown(context, label("Shafts / h"), "card after < Session");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		click(context, label(lastShaftName(context)), "last shaft row again");
		context.waitTicks(5);
		shown(context, label("Shafts / h"), "card after a 2nd click");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		shown(context, label("Shafts / h"), "card after esc");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		maybeHover(context, label("Coins …"), "session-detail-coins-tip-scale2");
		maybeHover(context, label("Mined gems"), "session-detail-part-tip-scale2");
		maybeHover(context, label("Efficiency"), "session-detail-efficiency-tip-scale2");
		maybeHover(context, first(ItemComponent.class), "session-loot-tip-scale2");
		maybeHover(context, label("Outside shafts"), "session-outside-tip-scale2");
		click(context, label("Spawn"), "Spawn header");
		context.waitTicks(10);
		context.takeScreenshot("session-sorted-scale2");
		click(context, label("Spawn…"), "Spawn header");
		context.waitTicks(5);
		click(context, label("Spawn…"), "Spawn header");
		context.waitTicks(10);
		scrollIn(context, label(other != null ? other : "Corpses"), -60);
		context.takeScreenshot("session-table-scrolled-scale2");
		scrollIn(context, label("Spawned in"), -60);
		context.takeScreenshot("session-detail-scrolled-scale2");
		hover(context, button("‹ All sessions"), "back button");
		shot(context, "session-back-hover-scale2");
		parkCursor(context);

		setScale(context, 4);
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		click(context, label(biggest), "session " + biggest);
		context.waitTicks(10);
		if (has(context, label("S"))) {
			click(context, label("S"), "Sessions strip");
			context.waitTicks(10);
			context.takeScreenshot("session-strip-open-scale4");
		} else {
			skip("session-strip-open (no strip)");
		}
		setScale(context, 2);
	}

	private static void foldShots(ClientGameTestContext context, int scale) {
		Finder fold = r -> findEnding(r, " not mined");
		if (!has(context, fold)) {
			skip("session-fold-open-scale" + scale + " (no not mined row)");
			return;
		}
		click(context, fold, "not mined row");
		shot(context, "session-fold-open-scale" + scale);
		if (scale == 2) {
			Finder inside = r -> findEnding(r, "Inside");
			click(context, inside, "Inside header");
			shot(context, "session-fold-sorted-scale2");
			click(context, inside, "Inside header");
			click(context, inside, "Inside header");
			context.waitTicks(5);
		}
		click(context, fold, "not mined row");
		context.waitTicks(5);
		if (scale != 2) return;
		drag(context, fold, lastLabel(lastShaftName(context)));
		shot(context, "session-fold-picked-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		rightClick(context, fold);
		shot(context, "session-fold-excluded-scale2");
		rightClick(context, fold);
		context.waitTicks(5);
	}
}
