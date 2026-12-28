package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.settings.CalculatorSettings;

import static dev.skysurveyor.gametest.ShotKit.*;
import static dev.skysurveyor.gametest.TestJournal.*;

final class MathShots {
	private MathShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		clickButton(context, "Calculator");
		context.waitTicks(20);
		clickCell(context, "Jasper", 2);
		math(context, scale);
		context.waitTicks(10);
		context.takeScreenshot("math-scale" + scale);
		clickButton(context, "Done");
		context.waitTicks(10);
		if (!has(context, label("Peridot"))) clickButton(context, "Details");
		clickCell(context, "Peridot", 2);
		math(context, scale);
		context.waitTicks(10);
		context.takeScreenshot("math-cell-scale" + scale);
		if (scale == 2) {
			double[] at = context.computeOnClient(mc -> {
				LabelComponent name = findLabel(root(mc), "Time away");
				if (name == null) throw new AssertionError("No Time away on " + mc.gui.screen());
				UIComponent numbers = ((ParentUIComponent) name.parent().parent()).children().get(2);
				return center(mc, ((ParentUIComponent) numbers).children().get(2));
			});
			context.getInput().setCursorPos(at[0], at[1]);
			shot(context, "math-number-scale" + scale);
			hoverLabel(context, "Time away");
			shot(context, "math-name-scale" + scale);
			parkCursor(context);
			clickLabel(context, "Best loop");
			shot(context, "math-leaving-scale" + scale);
			clickLabel(context, "Coins");
			shot(context, "math-coins-scale" + scale);
			clickLabel(context, "Key corpse");
			shot(context, "math-key-scale" + scale);
			clickLabel(context, "In a shaft");
			shot(context, "math-live-scale" + scale);
			clickLabel(context, "Your numbers");
			shot(context, "math-yours-scale" + scale);
			clickButton(context, "Copy");
			shot(context, "math-copied-scale" + scale);
			String copied = context.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
			try {
				java.nio.file.Path out = java.nio.file.Path.of("screenshots", "math-copy.txt");
				java.nio.file.Files.createDirectories(out.getParent());
				java.nio.file.Files.writeString(out, copied);
			} catch (java.io.IOException e) {
				throw new AssertionError("Couldnt save the copied math", e);
			}
		} else {
			scrollIn(context, label("Shaft gain"), -12);
			shot(context, "math-scrolled-scale" + scale);
			reveal(context, label("In a shaft"), "In a shaft");
			scrollIn(context, label("In a shaft"), -6);
			shot(context, "math-live-scale" + scale);
			reveal(context, label("Your gear"), "Your gear");
			scrollIn(context, label("Your gear"), -6);
			shot(context, "math-yours-scale" + scale);
		}
		clickButton(context, "Done");
		context.waitTicks(10);
	}

	static void states(ClientGameTestContext context) {
		clickCell(context, "Peridot", 2);
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withRange(StatsRange.LAST_7_DAYS))));
		context.waitTicks(20);
		greyMath(context, "math-grey");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped(NumberId.TICKS_4000.key(), 0.0))));
		context.waitTicks(20);
		greyMath(context, "math-failed");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		context.waitTicks(20);
		fiestaDrops(context);
	}

	private static void math(ClientGameTestContext context, int scale) {
		if (scale > 2 && !has(context, button("Math"))) clickButton(context, "Details");
		clickButton(context, "Math");
	}

	private static void greyMath(ClientGameTestContext context, String name) {
		math(context, 2);
		parkCursor(context);
		context.waitTicks(10);
		context.takeScreenshot(name + "-scale2");
		clickLabel(context, "In a shaft");
		parkCursor(context);
		shot(context, name + "-live-scale2");
		clickButton(context, "Done");
		parkCursor(context);
		context.waitTicks(10);
	}

	static void fiestaDrops(ClientGameTestContext context) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		JournalEntry mined = before.stream().filter(Learner::mined).toList().getLast();
		Object[] election = context.computeOnClient(mc -> setElection(true, System.currentTimeMillis()));
		for (int own : new int[] {2, 6}) {
			List<JournalEntry> shafts = new ArrayList<>(before.stream().map(e -> duringFiesta(e, false)).toList());
			int[] glossy = {2, 0, 1, 4, 0, 0, 3};
			for (int i = 0; i <= own; i++) shafts.add(glossyShaft(mined, before.getLast().enteredAt() + (i + 1) * 1_200_000L, i == 0, glossy[i]));
			context.runOnClient(mc -> showShafts(shafts));
			context.waitTicks(20);
			clickButton(context, "Your numbers");
			context.waitTicks(5);
			hoverLabel(context, "Other drops a minute");
			shot(context, "guide-fiesta-drops-" + own + "-scale2");
			clickButton(context, "Shafts");
			context.waitTicks(5);
			math(context, 2);
			context.waitTicks(10);
			clickLabel(context, "Your numbers");
			parkCursor(context);
			shot(context, "math-fiesta-drops-" + own + "-scale2");
			clickButton(context, "Done");
			context.waitTicks(10);
		}
		context.runOnClient(mc -> showShafts(before));
		context.runOnClient(mc -> setElection((Boolean) election[0], (Long) election[1]));
	}
}
