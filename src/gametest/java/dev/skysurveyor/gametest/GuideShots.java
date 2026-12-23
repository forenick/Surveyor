package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.Unsure;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.settings.CalculatorSettings;
import dev.skysurveyor.settings.MoneySettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class GuideShots {
	static void perScale(ClientGameTestContext context, int scale) {
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(10);
		context.takeScreenshot("guide-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLegacyCells(true))));
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(10);
		context.takeScreenshot("guide-legacy-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLegacyCells(false))));
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(10);
		pageBar(context, "calculator", scale);
		checksShots(context, scale);
		unsureShots(context, scale);
		hoverLabel(context, "Your call");
		context.waitTicks(5);
		context.takeScreenshot("guide-legend-scale" + scale);
		hover(context, button("All-time"), "All-time");
		context.waitTicks(5);
		context.takeScreenshot("guide-range-scale" + scale);
		for (String[] row : new String[][] {{"Green shafts", "leaving"}, {"You made", "made"}}) {
			hover(context, label(row[0]), row[0]);
			context.waitTicks(5);
			context.takeScreenshot("guide-" + row[1] + "-scale" + scale);
		}
		toTop(context);
		hoverLabel(context, "Peridot");
		context.waitTicks(5);
		context.takeScreenshot("guide-gem-scale" + scale);
		pickShots(context, scale);
		mathShots(context, scale);
		if (scale == 2) {
			hoverLabel(context, "Mining Fiesta");
			context.waitTicks(5);
			context.takeScreenshot("guide-fiesta-scale" + scale);
		}
		clickButton(context, "?");
		context.waitTicks(10);
		context.takeScreenshot("guide-help-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		if (!has(context, label("Mine from"))) throw new AssertionError("Esc kept the help open");
		clickButton(context, "Your numbers");
		context.waitTicks(10);
		context.takeScreenshot("guide-numbers-scale" + scale);
		typeNumber(context, scale);
		if (scale == 2) {
			numberShots(context, scale);
		} else {
			hover(context, label("Shafts of your spawn gem"), "spawn gem");
			shot(context, "guide-numbers-scrolled-scale" + scale);
		}
		clickButton(context, "Shafts");
		context.waitTicks(5);
		click(context, label("Your last…"), "past row");
		context.waitTicks(10);
		context.takeScreenshot("guide-past-scale" + scale);
		hover(context, label("Off by"), "Off by");
		shot(context, "guide-past-off-scale" + scale);
		hover(context, label("You made"), "You made");
		shot(context, "guide-past-made-scale" + scale);
		clickButton(context, "Shafts");
		context.waitTicks(5);
		if (scale == 2) {
			greyShots(context);
			leftOutShots(context);
			mixedShots(context);
		}
		stateShots(context, scale);
		if (has(context, button("Reset all"))) throw new AssertionError("Reset all outside Your numbers");
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		clickButton(context, "Reset all");
		context.waitTicks(5);
		context.takeScreenshot("guide-reset-scale" + scale);
		clickButton(context, "Really?");
		context.waitTicks(20);
		if (typed(context, "setup") || has(context, button("Reset all"))) throw new AssertionError("Reset all left a typed number");
		shot(context, "guide-reset-done-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		clickButton(context, "Shafts");
		context.waitTicks(20);
	}

	private static void averageSpawnShots(ClientGameTestContext context, int scale) {
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped("spawn", null))));
		context.waitTicks(20);
		hoverLabel(context, "Average spawn");
		context.waitTicks(5);
		context.takeScreenshot("guide-spawn-average-scale" + scale);
		clickButton(context, "Average ▾");
		context.waitTicks(5);
		hover(context, inList("Middle"), "Middle");
		shot(context, "guide-spawn-list-scale" + scale);
		click(context, inList("Middle"), "Middle");
		context.waitTicks(20);
		hoverLabel(context, "Average spawn");
		context.waitTicks(5);
		context.takeScreenshot("guide-spawn-middle-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		context.waitTicks(20);
	}

	private static void numberShots(ClientGameTestContext context, int scale) {
		hover(context, numberUndo("Average spawn"), "spawn undo");
		context.waitTicks(5);
		context.takeScreenshot("guide-undo-mark-scale" + scale);
		hover(context, button("Reset all"), "Reset all");
		shot(context, "guide-reset-tip-scale" + scale);
		averageSpawnShots(context, scale);
		click(context, numberBox("Setup"), "setup box");
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("1.5 mil");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(10);
		hoverLabel(context, "Setup");
		context.waitTicks(5);
		context.takeScreenshot("guide-unread-scale" + scale);
		click(context, numberBox("Setup"), "setup box");
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 12);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(10);
		hoverLabel(context, "Gems per block");
		context.waitTicks(5);
		context.takeScreenshot("guide-number-scale" + scale);
		hoverLabel(context, "Shafts of your spawn gem");
		context.waitTicks(5);
		context.takeScreenshot("guide-spawn-gem-scale" + scale);
		hoverLabel(context, "Back after mining");
		context.waitTicks(5);
		context.takeScreenshot("guide-back-mined-scale" + scale);
		hoverLabel(context, "Pristine per corpse");
		context.waitTicks(5);
		context.takeScreenshot("guide-pristine-per-corpse-scale" + scale);
		clickButton(context, "Peridot ▾");
		context.waitTicks(5);
		hover(context, inList("Jade"), "Jade");
		shot(context, "guide-gem-list-scale" + scale);
		click(context, inList("Jade"), "Jade");
		context.waitTicks(20);
		hoverLabel(context, "Shafts of your spawn gem");
		context.waitTicks(5);
		context.takeScreenshot("guide-gem-picked-scale" + scale);
		clickButton(context, "Jade ▾");
		context.waitTicks(5);
		click(context, inList("Tracked"), "Tracked");
		context.waitTicks(20);
		hoverLabel(context, "Freeze after");
		context.waitTicks(5);
		context.takeScreenshot("guide-freeze-after-scale" + scale);
		hoverLabel(context, "Ticks on Topaz");
		context.waitTicks(5);
		context.takeScreenshot("guide-open-ticks-scale" + scale);
		parkCursor(context);
	}

	static Finder numberBox(String name) {
		return child(sibling(label(name), 1), -1);
	}

	private static Finder numberUndo(String name) {
		return child(sibling(label(name), 1), 0);
	}

	private static void typeNumber(ClientGameTestContext context, int scale) {
		click(context, numberBox("Boost time"), "boost box");
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("30");
		shot(context, "guide-number-typing-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_TAB);
		context.waitTicks(5);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(20);
		if (!typed(context, "boost")) throw new AssertionError("The typed number is gone");
		shot(context, "guide-number-typed-scale" + scale);
		click(context, numberUndo("Boost time"), "boost undo");
		context.waitTicks(20);
		if (typed(context, "boost")) throw new AssertionError("Undo kept the number");
	}

	static Finder layoutBox(String layout, int column) {
		return child(sibling(label(layout), 1 + column), -1);
	}

	private static void pickShots(ClientGameTestContext context, int scale) {
		clickCell(context, "Peridot", 2);
		context.takeScreenshot("guide-picked-scale" + scale);
		for (String[] row : new String[][] {{"Gems", "gems"}, {"Leaving instead", "away"}, {"Gain over leaving", "gain"}, {"Ticks a block", "ticks"}}) {
			if (scale != 2 && !row[1].equals("gain")) continue;
			hover(context, label(row[0]), row[0]);
			shot(context, "guide-picked-" + row[1] + "-scale" + scale);
		}
		click(context, label("This shaft"), "This shaft heading");
		context.waitTicks(5);
		if (!has(context, label("Peridot with 2 Lapis"))) throw new AssertionError("A click on the panel picked a cell");
		hover(context, layoutBox("Peridot 2", 1), "Peridot 2 efficiency");
		shot(context, "guide-layout-tip-scale" + scale);
		hover(context, layoutBox("Crystal", 2), "crystal route");
		shot(context, "guide-layout-crystal-tip-scale" + scale);
		click(context, layoutBox("Peridot 2", 1), "Peridot 2 efficiency");
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("70");
		shot(context, "guide-layout-typing-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(20);
		context.takeScreenshot("guide-layout-typed-scale" + scale);
		if (!typed(context, "efficiency_PERI_2")) throw new AssertionError("The typed layout number is gone");
		click(context, layoutBox("Crystal", 2), "crystal route");
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("lots");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(10);
		hover(context, layoutBox("Crystal", 2), "crystal route");
		shot(context, "guide-layout-unread-scale" + scale);
		click(context, child(sibling(label("Crystal"), 3), 0), "crystal undo");
		context.waitTicks(10);
		click(context, child(sibling(label("Peridot 2"), 2), 0), "Peridot 2 undo");
		context.waitTicks(20);
		if (typed(context, "efficiency_PERI_2")) throw new AssertionError("Undo kept the layout number");
		clickCell(context, "Opal", 0);
		context.takeScreenshot("guide-picked-skip-scale" + scale);
		click(context, label("Jasper"), "Jasper row");
		context.waitTicks(5);
		if (!has(context, label("Jasper with 0 Lapis"))) throw new AssertionError("A click on a name didnt pick its row");
		if (scale == 2) return;
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		if (has(context, label("This shaft"))) throw new AssertionError("Esc kept the picked cell open");
		if (!has(context, label("Mine from"))) throw new AssertionError("Esc left the Calculator");
	}

	static boolean typed(ClientGameTestContext context, String key) {
		return context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator().typed().containsKey(key));
	}

	// a made-up lucky session on top of the journal, so one session decides a lot of cells
	static void withLuckySession(ClientGameTestContext context, Consumer<List<JournalEntry>> shots) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		List<MiningEntry> tunnels = context.computeOnClient(mc -> List.copyOf(shownMining()));
		CalculatorSettings settings = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		long session = before.getLast().enteredAt() + 86_400_000L;
		List<JournalEntry> shafts = new ArrayList<>(before);
		List<MiningEntry> mining = new ArrayList<>(tunnels);
		for (int i = 1; i <= 6; i++) {
			long at = session + i * 140_000L;
			shafts.add(moved(before.getLast(), session, at));
			mining.add(new MiningEntry(1, session, at - 1_000, Map.of("Flawed Peridot Gemstone", i == 6 ? 65_000L : 4_000L), false, Map.of()));
		}
		context.runOnClient(mc -> {
			shownMining().clear();
			shownMining().addAll(mining);
			journalList("entries").addAll(shafts.subList(before.size(), shafts.size()));
			showShafts(shafts);
		});
		context.waitTicks(40);
		shots.accept(before);
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withCalculator(settings));
			shownMining().clear();
			shownMining().addAll(tunnels);
			journalList("entries").removeAll(shafts.subList(before.size(), shafts.size()));
			showShafts(before);
		});
		context.waitTicks(40);
	}

	private static void checksShots(ClientGameTestContext context, int scale) {
		withLuckySession(context, before -> checksShots(context, scale, before));
	}

	private static void checksShots(ClientGameTestContext context, int scale, List<JournalEntry> before) {
		toTop(context);
		parkCursor(context);
		shot(context, "guide-checks-flagged-scale" + scale);
		if (!has(context, label("Without…"))) {
			skip("guide-checks-scale" + scale);
		} else {
			click(context, label("Without…"), "without row");
			shot(context, "guide-checks-preview-scale" + scale);
			hoverCell(context, "Peridot", 2);
			shot(context, "guide-checks-preview-tip-scale" + scale);
			clickButton(context, "Your numbers");
			shot(context, "guide-checks-preview-numbers-scale" + scale);
			clickButton(context, "Shafts");
			context.waitTicks(5);
			parkCursor(context);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
			if (has(context, button("Leave out of calculator"))) throw new AssertionError("Esc kept the preview open");
			click(context, label("Without…"), "without row");
			context.waitTicks(5);
			clickButton(context, "Leave out of calculator");
			context.waitTicks(40);
			shot(context, "guide-checks-left-out-scale" + scale);
			if (scale == 2) {
				clickButton(context, "Your numbers");
				context.waitTicks(5);
				hover(context, button("Reset all"), "Reset all");
				shot(context, "guide-checks-reset-tip-scale2");
				clickButton(context, "Shafts");
				context.waitTicks(5);
			}
			click(context, label("1 session left out"), "left out row");
			shot(context, "guide-checks-list-scale" + scale);
			List<Long> mined = before.stream().filter(Learner::mined).map(JournalEntry::enteredAt).toList();
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator()
					.withLeftOut(s.calculator().leftOutOrNone().withShaft(mined.getLast()).withShaft(mined.get(mined.size() - 2))))));
			context.waitTicks(40);
			shot(context, "guide-checks-list-more-scale" + scale);
			clickButton(context, "Put back");
			context.waitTicks(40);
			clickButton(context, "Back");
			shot(context, "guide-checks-put-back-scale" + scale);
			if (!has(context, label("2 shafts left out"))) throw new AssertionError("Put back left the session out");
		}
	}

	private static JournalEntry moved(JournalEntry entry, long session, long at) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.addProperty("sessionId", session);
		json.addProperty("enteredAt", at);
		return gson.fromJson(json, JournalEntry.class);
	}

	private static List<MiningEntry> shownMining() {
		return journalList("shownMining");
	}

	@SuppressWarnings("unchecked")
	private static <T> List<T> journalList(String name) {
		try {
			Field list = JournalRun.class.getDeclaredField(name);
			list.setAccessible(true);
			return (List<T>) list.get(Surveyor.JOURNAL);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void stateShots(ClientGameTestContext context, int scale) {
		MoneySettings money = context.computeOnClient(mc -> Surveyor.SETTINGS.get().money());
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		List<JournalEntry> shafts = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		toTop(context);
		parkCursor(context);
		if (scale != 2) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withRange(StatsRange.LAST_7_DAYS))));
			context.waitTicks(20);
			shot(context, "guide-grey-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped(NumberId.TICKS_4000.key(), 0.0))));
			context.waitTicks(20);
			shot(context, "guide-failed-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before).withMoney(money.withOwnMetal(MoneySettings.OwnMetal.DONT_COUNT).withCampfires(MoneySettings.OwnMetal.DONT_COUNT))));
		context.waitTicks(20);
		shot(context, "guide-campfire-column-scale" + scale);
		clickCell(context, "Peridot", 2);
		shot(context, "guide-campfire-column-picked-scale" + scale);
		if (scale != 2) {
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
		}
		JournalEntry mined = shafts.stream().filter(Learner::mined).toList().getLast();
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withMoney(money));
			showShafts(shafts.stream().filter(e -> e == mined || !Learner.mined(e)).toList());
		});
		context.waitTicks(20);
		shot(context, "guide-one-shaft-scale" + scale);
		Object book = context.computeOnClient(mc -> setBook(PriceBook.EMPTY));
		context.runOnClient(mc -> showShafts(shafts));
		context.waitTicks(20);
		shot(context, "guide-no-prices-scale" + scale);
		context.runOnClient(mc -> {
			setBook(book);
			showShafts(shafts);
		});
		context.waitTicks(20);
	}

	static Object setBook(Object book) {
		try {
			Field feed = LiveMoney.class.getDeclaredField("feed");
			feed.setAccessible(true);
			Object live = feed.get(Surveyor.MONEY);
			Field field = live.getClass().getDeclaredField("book");
			field.setAccessible(true);
			Object was = field.get(live);
			field.set(live, book);
			return was;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void greyShots(ClientGameTestContext context) {
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		toTop(context);
		parkCursor(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withRange(StatsRange.LAST_7_DAYS))));
		context.waitTicks(20);
		context.takeScreenshot("guide-grey-scale2");
		clickCell(context, "Peridot", 2);
		context.takeScreenshot("guide-grey-cell-scale2");
		hoverLabel(context, "Green shafts");
		context.waitTicks(5);
		context.takeScreenshot("guide-grey-leaving-scale2");
		hoverLabel(context, STARTING);
		context.waitTicks(5);
		context.takeScreenshot("guide-grey-tip-scale2");
		parkCursor(context);
		greyMath(context, "math-grey");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped(NumberId.TICKS_4000.key(), 0.0))));
		context.waitTicks(20);
		context.takeScreenshot("guide-failed-scale2");
		greyMath(context, "math-failed");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		context.waitTicks(20);
		context.takeScreenshot("guide-after-failed-scale2");
	}

	private static void greyMath(ClientGameTestContext context, String name) {
		clickButton(context, "Math");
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

	private static void leftOutShots(ClientGameTestContext context) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		context.runOnClient(mc -> showShafts(before.stream().map(e -> Learner.mined(e) ? broken(e) : e).toList()));
		context.waitTicks(20);
		toTop(context);
		clickCell(context, "Peridot", 2);
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		hoverLabel(context, "Pristine");
		context.waitTicks(5);
		context.takeScreenshot("guide-left-out-scale2");
		clickButton(context, "Shafts");
		context.waitTicks(5);
		hover(context, layoutBox("Peridot 2", 1), "Peridot 2 efficiency");
		context.waitTicks(5);
		context.takeScreenshot("guide-left-out-layout-scale2");
		openSettings(context, "Bug reports");
		context.takeScreenshot("guide-left-out-check-scale2");
		context.runOnClient(mc -> showShafts(before));
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(20);
	}

	private static void mixedShots(ClientGameTestContext context) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		context.runOnClient(mc -> showShafts(before.subList(before.size() - 8, before.size())));
		context.waitTicks(20);
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		hoverLabel(context, "Time per skip");
		shot(context, "guide-mixed-skip-scale2");
		Fiesta.State now = context.computeOnClient(mc -> Surveyor.fiestaState());
		if (now == null) {
			skip("guide-mixed-state-scale2");
		} else {
			JournalEntry newest = before.stream().filter(Learner::mined).toList().getLast();
			boolean on = now != Fiesta.State.NONE;
			context.runOnClient(mc -> showShafts(before.stream().map(e -> duringFiesta(e, e.enteredAt() >= newest.enteredAt() == on)).toList()));
			context.waitTicks(20);
			hoverLabel(context, "Gems per block");
			shot(context, "guide-mixed-state-scale2");
			hoverLabel(context, "Coins per spawn");
			shot(context, "guide-mixed-coins-scale2");
			clickButton(context, "Shafts");
			context.waitTicks(5);
			clickButton(context, "Math");
			context.waitTicks(10);
			clickLabel(context, "Your numbers");
			parkCursor(context);
			shot(context, "math-mixed-scale2");
			clickButton(context, "Done");
			context.waitTicks(10);
		}
		fiestaDropShots(context, before);
		clickButton(context, "Shafts");
		parkCursor(context);
		context.runOnClient(mc -> showShafts(before));
		context.waitTicks(20);
	}

	private static void fiestaDropShots(ClientGameTestContext context, List<JournalEntry> before) {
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
			clickButton(context, "Math");
			context.waitTicks(10);
			clickLabel(context, "Your numbers");
			parkCursor(context);
			shot(context, "math-fiesta-drops-" + own + "-scale2");
			clickButton(context, "Done");
			context.waitTicks(10);
		}
		context.runOnClient(mc -> setElection((Boolean) election[0], (Long) election[1]));
	}

	private static Object[] setElection(Boolean on, long at) {
		try {
			Field fiesta = JournalRun.class.getDeclaredField("fiesta");
			Field election = Fiesta.class.getDeclaredField("election");
			Field electionAt = Fiesta.class.getDeclaredField("electionAt");
			for (Field field : List.of(fiesta, election, electionAt)) field.setAccessible(true);
			Object live = fiesta.get(Surveyor.JOURNAL);
			Object[] was = {election.get(live), electionAt.get(live)};
			election.set(live, on);
			electionAt.set(live, at);
			return was;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static JournalEntry glossyShaft(JournalEntry entry, long at, boolean flask, int glossy) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry.withFiesta(true, flask ? entry.durationMillis() : 0)).getAsJsonObject();
		JsonObject drops = new JsonObject();
		drops.addProperty("Glossy Gemstone", glossy);
		json.add("otherDrops", drops);
		json.addProperty("enteredAt", at);
		return gson.fromJson(json, JournalEntry.class);
	}

	private static JournalEntry duringFiesta(JournalEntry entry, boolean fiesta) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.addProperty("fiesta", fiesta);
		return gson.fromJson(json, JournalEntry.class);
	}

	private static JournalEntry broken(JournalEntry entry) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.remove("sacksRemoved");
		JsonObject gems = json.getAsJsonObject("gems");
		gems.addProperty("rough", 17_000);
		gems.addProperty("flawed", 83_000);
		gems.addProperty("tailRough", 0);
		gems.addProperty("tailFlawed", 0);
		JsonObject mining = json.getAsJsonObject("mining");
		mining.addProperty("blocks", 2 * mining.get("blocks").getAsInt());
		return gson.fromJson(json, JournalEntry.class);
	}

	@SuppressWarnings("unchecked")
	private static void showShafts(List<JournalEntry> entries) {
		try {
			Field shown = JournalRun.class.getDeclaredField("shown");
			shown.setAccessible(true);
			List<JournalEntry> list = (List<JournalEntry>) shown.get(Surveyor.JOURNAL);
			list.clear();
			list.addAll(entries);
			Field views = JournalRun.class.getDeclaredField("views");
			views.setAccessible(true);
			views.setInt(Surveyor.JOURNAL, views.getInt(Surveyor.JOURNAL) + 1);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void unsureShots(ClientGameTestContext context, int scale) {
		Unsure.Cell cell = context.computeOnClient(mc -> Surveyor.GUIDE.unsure().cells().entrySet().stream()
				.sorted(Comparator.comparing(e -> e.getKey().toString())).map(Map.Entry::getKey).findFirst().orElse(null));
		if (cell == null) {
			skip("guide-unsure-scale" + scale);
			return;
		}
		String gem = GameData.defaults().gem(cell.code()).name();
		reveal(context, label(gem), gem);
		parkCursor(context);
		context.waitTicks(5);
		context.takeScreenshot("guide-unsure-mark-scale" + scale);
		hoverCell(context, gem, cell.lapis());
		context.waitTicks(5);
		context.takeScreenshot("guide-unsure-scale" + scale);
		clickCell(context, gem, cell.lapis());
		hover(context, label("Gain over leaving"), "gain row");
		shot(context, "guide-unsure-picked-scale" + scale);
		clickButton(context, "Math");
		context.waitTicks(10);
		context.takeScreenshot("math-unsure-scale" + scale);
		clickButton(context, "Done");
		context.waitTicks(10);
		closePick(context, scale);
		toTop(context);
	}

	private static void closePick(ClientGameTestContext context, int scale) {
		if (scale == 2) return;
		clickButton(context, "x");
		context.waitTicks(5);
		if (has(context, button("Math"))) throw new AssertionError("The close button kept the picked cell open");
	}

	private static void mathShots(ClientGameTestContext context, int scale) {
		clickCell(context, "Jasper", 2);
		clickButton(context, "Math");
		context.waitTicks(10);
		context.takeScreenshot("math-scale" + scale);
		clickButton(context, "Done");
		context.waitTicks(10);
		closePick(context, scale);
		clickCell(context, "Peridot", 2);
		clickButton(context, "Math");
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
		closePick(context, scale);
	}
}
