package dev.skysurveyor.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextBoxComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.screen.MathScreen;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.settings.CalculatorSettings;
import dev.skysurveyor.settings.MoneySettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CalculatorShots {
	private static final String NAME = "ui-calculator-";

	private CalculatorShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		boolean narrow = scale > 2;
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		clickButton(context, "Calculator");
		context.waitTicks(20);
		shot(context, "ui-calculator" + end);
		cells(context, end, narrow);
		corpses(context, end, narrow);
		layouts(context, end, narrow);
		numbers(context, end, narrow);
		view(context, "Past shafts", narrow);
		shot(context, NAME + "past" + end);
		view(context, "Shafts", narrow);
		clickButton(context, "?");
		shot(context, NAME + "help" + end);
		escape(context);
		need(context, label("0 Lapis"), "Esc kept the help open");
		clickButton(context, rangeButton(context));
		shot(context, NAME + "range" + end);
		escape(context);
		TestJournal.withLuckySession(context, shafts -> checks(context, end, narrow));
		states(context, end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		context.waitTicks(20);
	}

	static void lowWindow(ClientGameTestContext context) {
		if (cantResize("Calculator at 840p")) return;
		context.getInput().resizeWindow(1920, 840);
		setScale(context, 2);
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		clickButton(context, "Calculator");
		context.waitTicks(20);
		shot(context, NAME + "840p");
		context.getInput().resizeWindow(1920, 1080);
		setScale(context, 2);
	}

	private static void cells(ClientGameTestContext context, String end, boolean narrow) {
		need(context, label("Mining the green ones"), "Shafts opened with a cell picked");
		clickCell(context, "Opal", 0);
		shot(context, NAME + "skip" + end);
		need(context, label("Opal with 0 Lapis"), "A click on a cell didn't pick it");
		click(context, label("Jasper"), "Jasper row");
		context.waitTicks(5);
		need(context, label("Jasper with 0 Lapis"), "A click on a name didn't pick its row");
		clickCell(context, "Jasper", 0);
		need(context, label("Mining the green ones"), "A second click kept the cell picked");
		hover(context, label(narrow ? "4 Lapis" : "Tungsten"), "column title");
		shot(context, NAME + "title-tip" + end);
		if (!narrow) {
			hoverCell(context, "Peridot", ShaftModel.MAX_CORPSES + 1);
			shot(context, NAME + "key-tip" + end);
		}
		clickCell(context, "Peridot", 2);
		if (narrow) clickButton(context, "Details");
		clickButton(context, "Math");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof MathScreen)) throw new AssertionError("Math didn't open");
		escape(context);
		need(context, label("Peridot with 2 Lapis"), "Math didn't come back to the picked cell");
	}

	private static void corpses(ClientGameTestContext context, String end, boolean narrow) {
		if (narrow) escape(context);
		clickButton(context, "Lapis only ▾");
		context.waitTicks(5);
		hover(context, inList("All corpses"), "All corpses");
		shot(context, NAME + "corpses-list" + end);
		click(context, inList("All corpses"), "All corpses");
		context.waitTicks(20);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator().opensMetal())) throw new AssertionError("All corpses wasn't saved");
		if (!context.computeOnClient(mc -> Surveyor.GUIDE.guide().metal().opened())) throw new AssertionError("The table still counts only Lapis");
		shot(context, NAME + "corpses" + end);
		hover(context, label("2 corpses"), "2 corpses title");
		shot(context, NAME + "corpses-title-tip" + end);
		if (narrow) clickButton(context, "Details");
		clickButton(context, "Math");
		context.waitTicks(10);
		clickLabel(context, "Coins");
		shot(context, NAME + "corpses-math" + end);
		escape(context);
		if (narrow) escape(context);
		clickButton(context, "All corpses ▾");
		context.waitTicks(5);
		click(context, inList("Lapis only"), "Lapis only");
		context.waitTicks(20);
		if (context.computeOnClient(mc -> Surveyor.GUIDE.guide().metal().opened())) throw new AssertionError("The table still counts metal corpses");
		if (narrow) clickButton(context, "Details");
	}

	private static void layouts(ClientGameTestContext context, String end, boolean narrow) {
		if (narrow) shot(context, NAME + "details" + end);
		hover(context, layoutBox("Peridot 2", 1), "Peridot 2 efficiency");
		shot(context, NAME + "layout-tip" + end);
		type(context, layoutBox("Peridot 2", 1), "70");
		shot(context, NAME + "layout-typing" + end);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(20);
		if (!typed(context, "efficiency_PERI_2")) throw new AssertionError("The typed layout number is gone");
		shot(context, NAME + "layout-typed" + end);
		rightClick(context, layoutBox("Peridot 2", 1));
		context.waitTicks(20);
		if (typed(context, "efficiency_PERI_2")) throw new AssertionError("A right-click kept the layout number");
		type(context, layoutBox("Crystal", 2), "lots");
		escape(context);
		if (has(context, first(TextBoxComponent.class)) && !has(context, label("Crystal"))) throw new AssertionError("Esc in a box left the page");
		shot(context, NAME + "layout-unread" + end);
		rightClick(context, layoutBox("Crystal", 2));
		context.waitTicks(10);
		if (has(context, first(TextBoxComponent.class))) throw new AssertionError("A right-click kept the text it couldn't read");
		if (!narrow) return;
		need(context, label("Layouts"), "Esc in a box closed Details");
		escape(context);
		need(context, label("0 Lapis"), "Esc kept Details open");
	}

	private static void numbers(ClientGameTestContext context, String end, boolean narrow) {
		view(context, "Your numbers", narrow);
		shot(context, NAME + "numbers" + end);
		hover(context, label("Key corpse loot"), "Key corpse loot");
		shot(context, NAME + "key-loot-tip" + end);
		toTop(context);
		type(context, numberBox("Boost time"), "30");
		shot(context, NAME + "number-typing" + end);
		clickButton(context, "Sessions");
		context.waitTicks(5);
		if (!typed(context, "boost")) throw new AssertionError("Another page lost the typed number");
		clickButton(context, "Calculator");
		context.waitTicks(20);
		hoverLabel(context, "Boost time");
		shot(context, NAME + "number-typed" + end);
		rightClick(context, label("Boost time"));
		context.waitTicks(20);
		if (typed(context, "boost")) throw new AssertionError("A right-click kept the number");
		type(context, numberBox("Boost time"), "31");
		context.setScreen(() -> null);
		context.waitTicks(5);
		if (!typed(context, "boost")) throw new AssertionError("Closing the screen lost the typed number");
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(10);
		clickButton(context, "Calculator");
		context.waitTicks(20);
		type(context, numberBox("Setup"), "1.5 mil");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(10);
		hoverLabel(context, "Setup");
		shot(context, NAME + "number-unread" + end);
		click(context, sibling(label("Setup"), 3), "unread reset");
		lists(context, end);
		type(context, numberBox("Setup"), "lots");
		if (narrow) {
			clickButton(context, "Details");
			shot(context, NAME + "numbers-details" + end);
		}
		clickButton(context, "Reset all");
		shot(context, NAME + "reset" + end);
		clickButton(context, "Really?");
		context.waitTicks(20);
		if (typed(context, "setup") || typed(context, "boost") || has(context, button("Reset all"))) throw new AssertionError("Reset all left a typed number");
		if (has(context, r -> boxWith(r, "lots"))) throw new AssertionError("Reset all left text it couldn't read");
		if (narrow) clickButton(context, "Details");
		else pastRow(context);
	}

	private static void lists(ClientGameTestContext context, String end) {
		toTop(context);
		clickButton(context, "Average ▾");
		context.waitTicks(5);
		hover(context, inList("Middle"), "Middle");
		shot(context, NAME + "spawn-list" + end);
		click(context, inList("Middle"), "Middle");
		context.waitTicks(20);
		reveal(context, button("Peridot ▾"), "spawn gem");
		clickButton(context, "Peridot ▾");
		context.waitTicks(5);
		shot(context, NAME + "gem-list" + end);
		click(context, inList("Jade"), "Jade");
		context.waitTicks(20);
		need(context, button("Jade ▾"), "The spawn gem didn't change");
		clickButton(context, "Jade ▾");
		context.waitTicks(5);
		click(context, inList("Tracked"), "Tracked");
		context.waitTicks(20);
	}

	private static void pastRow(ClientGameTestContext context) {
		click(context, label("Your last…"), "past row");
		context.waitTicks(10);
		need(context, label("List said"), "The past row didn't open Past shafts");
	}

	private static void checks(ClientGameTestContext context, String end, boolean narrow) {
		reveal(context, label("Without…"), "without row");
		shot(context, NAME + "checks" + end);
		click(context, label("Without…"), "without row");
		shot(context, NAME + "preview" + end);
		if (narrow) scrollIn(context, label("Jasper"), -40);
		if (narrow) shot(context, NAME + "preview-changes" + end);
		escape(context);
		if (has(context, button("Leave out"))) throw new AssertionError("Esc kept the preview open");
		click(context, label("Without…"), "without row");
		context.waitTicks(5);
		clickButton(context, "Leave out");
		context.waitTicks(40);
		click(context, label("1 session left out"), "left out row");
		shot(context, NAME + "left-out" + end);
		clickButton(context, "Put back");
		context.waitTicks(40);
		if (has(context, label("1 session left out"))) throw new AssertionError("Put back left the session out");
		toTop(context);
		parkCursor(context);
	}

	private static void states(ClientGameTestContext context, String end) {
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		MoneySettings money = context.computeOnClient(mc -> Surveyor.SETTINGS.get().money());
		click(context, sibling(label("Gain over leaving"), 1), "legacy cells");
		toTop(context);
		parkCursor(context);
		shot(context, NAME + "legacy" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withRange(StatsRange.LAST_7_DAYS))));
		context.waitTicks(20);
		shot(context, NAME + "grey" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped(NumberId.TICKS_4000.key(), 0.0))));
		context.waitTicks(20);
		shot(context, NAME + "failed" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)
				.withMoney(money.withOwnMetal(MoneySettings.OwnMetal.DONT_COUNT).withCampfires(MoneySettings.OwnMetal.DONT_COUNT))));
		context.waitTicks(20);
		shot(context, NAME + "campfire" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(money)));
		context.waitTicks(20);
		Object book = context.computeOnClient(mc -> TestJournal.setBook(PriceBook.EMPTY));
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped("boost", 0.3))));
		context.waitTicks(20);
		shot(context, NAME + "no-prices" + end);
		context.runOnClient(mc -> {
			TestJournal.setBook(book);
			Surveyor.SETTINGS.change(s -> s.withCalculator(before));
		});
		context.waitTicks(20);
	}

	private static void view(ClientGameTestContext context, String name, boolean narrow) {
		if (has(context, button(name))) {
			clickButton(context, name);
		} else {
			for (String open : new String[] {"Shafts", "Your numbers", "Past shafts"}) {
				if (!has(context, button(open + " ▾"))) continue;
				clickButton(context, open + " ▾");
				context.waitTicks(5);
				click(context, inList(name), name);
				break;
			}
		}
		context.waitTicks(10);
	}

	private static String rangeButton(ClientGameTestContext context) {
		return context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator().range().displayName()) + " ▾";
	}

	private static void type(ClientGameTestContext context, Finder box, String text) {
		click(context, box, text);
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 12);
		context.getInput().typeChars(text);
		context.waitTicks(2);
	}

	private static void escape(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
	}

	private static void need(ClientGameTestContext context, Finder finder, String wrong) {
		if (!has(context, finder)) throw new AssertionError(wrong);
	}

	static Finder layoutBox(String layout, int column) {
		return child(sibling(label(layout), 1 + column), -1);
	}

	static Finder numberBox(String name) {
		return child(sibling(label(name), 1), -1);
	}

	static boolean typed(ClientGameTestContext context, String key) {
		return context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator().typed().containsKey(key));
	}
}
