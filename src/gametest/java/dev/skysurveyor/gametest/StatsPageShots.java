package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.journal.PersonalBests.Def;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.screen.HoverFlow;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.settings.JournalSettings.ChartType;
import dev.skysurveyor.settings.MiningSettings.MeterTiming;

import static dev.skysurveyor.gametest.ShotKit.*;

// Stats and everything on it that has to keep working
final class StatsPageShots {
	private StatsPageShots() {
	}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		boolean narrow = scale > 2;
		List<Def> before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().personalBests().list());
		range(context, StatsRange.ALL_TIME);
		open(context);
		shot(context, "ui-stats" + end);
		details(context, narrow, "ui-stats-details" + end);
		clickButton(context, "?");
		shot(context, "ui-stats-help" + end);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		view(context, "Coins", "Shafts");
		shot(context, "ui-stats-shafts" + end);
		reveal(context, label("Opal"), "last shaft type");
		shot(context, "ui-stats-shafts-end" + end);
		details(context, narrow, "ui-stats-shafts-details" + end);
		view(context, "Shafts", "Personal bests");
		shot(context, "ui-stats-bests" + end);
		hover(context, label("Coins / h"), "Coins / h best");
		shot(context, "ui-stats-bests-rate" + end);
		parkCursor(context);
		details(context, narrow, "ui-stats-bests-details" + end);
		edit(context, end);
		ranges(context, end);
		context.runOnClient(mc -> bests(before));
		if (scale == 2) {
			tips(context, end);
			charts(context);
			opening(context, end);
			drag(context, end);
			picked(context, end);
			newPlayer(context, end);
			losses(context, end);
			context.runOnClient(mc -> bests(before));
		}
		range(context, StatsRange.ALL_TIME);
		context.setScreen(() -> null);
	}

	static void lowWindow(ClientGameTestContext context) {
		if (cantResize("stats at 840p and 720p")) return;
		context.getInput().resizeWindow(1920, 840);
		setScale(context, 2);
		open(context);
		shot(context, "ui-stats-840p");
		clickButton(context, "Shafts");
		shot(context, "ui-stats-shafts-840p");
		context.getInput().resizeWindow(1280, 720);
		setScale(context, 2);
		open(context);
		shot(context, "ui-stats-720p");
		context.getInput().resizeWindow(1920, 1080);
		setScale(context, 2);
	}

	private static void open(ClientGameTestContext context) {
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		clickButton(context, "Stats");
		context.waitTicks(5);
	}

	private static void view(ClientGameTestContext context, String from, String to) {
		if (has(context, button(to))) {
			clickButton(context, to);
		} else {
			clickButton(context, from + " ▾");
			context.waitTicks(3);
			click(context, inList(to), to);
		}
		context.waitTicks(5);
	}

	private static void details(ClientGameTestContext context, boolean narrow, String name) {
		if (!narrow) return;
		clickButton(context, "Details");
		shot(context, name);
		clickButton(context, "Details");
		context.waitTicks(3);
	}

	private static void range(ClientGameTestContext context, StatsRange range) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withStatsRange(range))));
	}

	private static void bests(List<Def> list) {
		Surveyor.SETTINGS.change(s -> s.withPersonalBests(s.personalBests().withList(list)));
	}

	private static List<Def> bests(ClientGameTestContext context) {
		return context.computeOnClient(mc -> Surveyor.SETTINGS.get().personalBests().list());
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	private static void escape(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
	}

	// on the view Personal bests: make one, change it, take it away, reset the list
	private static void edit(ClientGameTestContext context, String end) {
		context.runOnClient(mc -> bests(PersonalBests.DEFAULTS));
		clickButton(context, "Edit");
		check(!has(context, button("Reset")), "Reset with the default list");
		shot(context, "ui-stats-edit" + end);
		clickButton(context, "+ Add");
		context.waitTicks(5);
		shot(context, "ui-stats-new-best" + end);
		clickButton(context, "Coins ▾");
		shot(context, "ui-stats-new-best-value" + end);
		click(context, inList("Time inside / shaft"), "Time inside / shaft");
		context.waitTicks(5);
		shown(context, button("Time inside ▾"), "the picked value");
		clickButton(context, "Any ▾");
		shot(context, "ui-stats-new-best-shaft" + end);
		escape(context);
		shown(context, button("Any ▾"), "the builder after Esc on its list");
		clickButton(context, "Any ▾");
		click(context, inList("Jade"), "Jade");
		context.waitTicks(5);
		click(context, first(TextBoxComponent.class), "name box");
		context.getInput().typeChars("Long Jade");
		context.waitTicks(5);
		shown(context, label("Long Jade"), "the typed name under Now");
		clickButton(context, "Lowest");
		context.waitTicks(5);
		shown(context, label("Long Jade"), "the typed name after a rebuild");
		shot(context, "ui-stats-new-best-named" + end);
		clickButton(context, "Add");
		context.waitTicks(5);
		check(bests(context).getLast().equals(new Def("shaft_inside", "JADE", "lowest", "Long Jade")), "Added " + bests(context).getLast());
		click(context, label("Long Jade"), "the new best");
		context.waitTicks(5);
		shown(context, label("Edit personal best"), "the builder for the new best");
		shot(context, "ui-stats-edit-best" + end);
		if (has(context, label("Shafts / h"))) {
			click(context, label("Shafts / h"), "another best");
			context.waitTicks(5);
			check(context.computeOnClient(mc -> ((TextBoxComponent) first(TextBoxComponent.class).find(root(mc))).getValue()).isEmpty(), "Another best got the name of the first");
			click(context, label("Long Jade"), "the new best");
			context.waitTicks(5);
		}
		clickButton(context, "Highest");
		clickButton(context, "Session");
		context.waitTicks(3);
		check(has(context, button("Time inside ▾")), "Per Session while a session has no time inside");
		click(context, first(TextBoxComponent.class), "name box");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(5);
		check(!has(context, button("Save")), "Enter in the name didn't save");
		check(bests(context).getLast().equals(new Def("shaft_inside", "JADE", null, "Long Jade")), "Changed to " + bests(context).getLast());
		reveal(context, label("Long Jade"), "the changed best");
		shown(context, button("Reset"), "Reset with an own list");
		int count = bests(context).size();
		click(context, lastLabel("x"), "remove");
		context.waitTicks(5);
		check(bests(context).size() == count - 1 && bests(context).equals(PersonalBests.DEFAULTS), "Removed: " + bests(context));
		click(context, label("x"), "remove the first");
		context.waitTicks(5);
		clickButton(context, "Reset");
		context.waitTicks(3);
		check(bests(context).size() == PersonalBests.DEFAULTS.size() - 1, "One click on Reset already reset");
		shot(context, "ui-stats-reset" + end);
		clickButton(context, "Really reset?");
		context.waitTicks(3);
		check(bests(context).equals(PersonalBests.DEFAULTS), "Reset: " + bests(context));
		clickButton(context, "+ Add");
		context.waitTicks(3);
		escape(context);
		shown(context, button("+ Add"), "the list after Esc in the builder");
		escape(context);
		shown(context, button("Edit"), "the page after Esc in the list");
	}

	private static void ranges(ClientGameTestContext context, String end) {
		view(context, "Personal bests", "Coins");
		String on = "All-time";
		for (StatsRange range : List.of(StatsRange.LAST_7_DAYS, StatsRange.LAST_5_SESSIONS, StatsRange.SINCE_PATCH, StatsRange.ALL_TIME)) {
			clickButton(context, on + " ▾");
			context.waitTicks(3);
			if (range == StatsRange.LAST_7_DAYS) shot(context, "ui-stats-range" + end);
			click(context, inList(range.displayName()), range.displayName());
			context.waitTicks(5);
			on = range.displayName();
			check(context.computeOnClient(mc -> Surveyor.SETTINGS.get().journal().statsRange()) == range, "Range " + range + " not saved");
			shown(context, button(on + " ▾"), "the range's button");
			if (range == StatsRange.LAST_7_DAYS) emptyRange(context, end);
			if (range != StatsRange.ALL_TIME) shot(context, "ui-stats-range-" + range.name().toLowerCase(Locale.ROOT).replace('_', '-') + end);
		}
	}

	private static void emptyRange(ClientGameTestContext context, String end) {
		shown(context, label("No shafts in this range"), "the text of an empty range");
		view(context, "Coins", "Personal bests");
		shown(context, label("No shafts in this range"), "the text of an empty range on Personal bests");
		check(!has(context, button("Edit")), "Edit without a shaft in the range");
		shot(context, "ui-stats-bests-empty" + end);
		if (has(context, button("Details"))) {
			clickButton(context, "Details");
			shown(context, label("No shafts in this range"), "the text of an empty range in Details");
			clickButton(context, "Details");
			context.waitTicks(3);
		}
		view(context, "Personal bests", "Coins");
	}

	private static void tips(ClientGameTestContext context, String end) {
		Long total = context.computeOnClient(mc -> Surveyor.SETTINGS.get().skills().miningTotal());
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSkills(s.skills().withMiningTotal(622_721_426L))));
		open(context);
		shot(context, "ui-stats-level" + end);
		shown(context, r -> search(r, c -> c instanceof LabelComponent text && text.text().getString().startsWith("§7Level ")), "the next Mining level");
		tip(context, r -> search(r, c -> c.getClass().getSimpleName().equals("BigText")), "per-hour" + end);
		tip(context, r -> findEnding(r, " coins"), "coins" + end);
		context.getInput().holdShift();
		shot(context, "ui-stats-tip-coins-shift" + end);
		context.getInput().releaseShift();
		tip(context, button("All-time ▾"), "range" + end);
		tip(context, label("Coins / h per session"), "average" + end);
		tip(context, lastBar(), "bar" + end);
		for (String row : List.of("Mined gems", "Keys", "Spawning", "In mined shafts", "Lapis", "Corpses looted", "Mined shafts", "Efficiency", "Pristine", "Mining XP")) {
			tip(context, label(row), row.toLowerCase(Locale.ROOT).replace(' ', '-') + end);
		}
		shown(context, label("Campfires"), "Campfires");
		MeterShots.timing(context, MeterTiming.BEST);
		context.runOnClient(mc -> Surveyor.METER.best());
		context.waitTicks(10);
		open(context);
		tip(context, label("With RNG meter"), "rng-meter" + end);
		MeterShots.timing(context, MeterTiming.FULL);
		view(context, "Coins", "Shafts");
		tip(context, label("Spawn time per session"), "average-spawn" + end);
		tip(context, tallestBar(), "spawn-bar" + end);
		tip(context, nthLabel("Peridot", 0), "seen" + end);
		tip(context, nthLabel("Peridot", 1), "type-coins" + end);
		tip(context, child(up(nthLabel("Peridot", 1), 1), 2), "type-efficiency" + end);
		view(context, "Shafts", "Personal bests");
		tip(context, button("Edit"), "edit" + end);
		clickButton(context, "Edit");
		tip(context, grip("Gems / shaft"), "grip" + end);
		tip(context, label("x"), "remove" + end);
		tip(context, button("+ Add"), "add" + end);
		clickButton(context, "+ Add");
		context.waitTicks(5);
		tip(context, lastLabel("Coins / shaft"), "builder-hint" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSkills(s.skills().withMiningTotal(total))));
	}

	private static void tip(ClientGameTestContext context, Finder at, String name) {
		parkCursor(context);
		hover(context, at, name);
		boolean any = context.computeOnClient(mc -> {
			UIComponent c = need(mc, at, name);
			for (int i = 0; i < 3 && c != null; i++, c = c.parent()) if (c.tooltip() != null && !c.tooltip().isEmpty()) return true;
			return false;
		});
		check(any, "No tooltip on " + name);
		shot(context, "ui-stats-tip-" + name);
	}

	private static Finder grip(String best) {
		return child(up(label(best), 2), 0);
	}

	private static Finder tallestBar() {
		return r -> {
			List<UIComponent> bars = new ArrayList<>();
			allOf(r, HoverFlow.Box.class, bars);
			return bars.stream().max(Comparator.comparingInt(UIComponent::height)).orElse(null);
		};
	}

	// lower than the average line, whose tooltip is in front of the bar's
	private static Finder lastBar() {
		return r -> {
			List<UIComponent> bars = new ArrayList<>();
			allOf(r, HoverFlow.Box.class, bars);
			return bars.isEmpty() ? null : bars.getLast();
		};
	}

	private static Long opened(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			try {
				Field opened = SurveyorScreen.class.getDeclaredField("opened");
				opened.setAccessible(true);
				Object page = opened.get(mc.gui.screen());
				if (page == null) return null;
				Method id = page.getClass().getDeclaredMethod("id");
				id.setAccessible(true);
				return (Long) id.invoke(page);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	// the saved Line stays in the file, the page draws bars
	private static void charts(ClientGameTestContext context) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withCoinChart(ChartType.LINE).withSpawnChart(ChartType.LINE))));
		open(context);
		if (!has(context, button("Coins ▾"))) clickButton(context, "Coins");
		shot(context, "ui-stats-saved-line-scale2");
		Long best = context.computeOnClient(mc -> sessions().stream().filter(s -> Surveyor.MONEY.sessionMoney().of(s).perHour() != null)
				.max(Comparator.comparingDouble(s -> Surveyor.MONEY.sessionMoney().of(s).perHour())).orElseThrow().id());
		click(context, tallestBar(), "highest bar");
		context.waitTicks(5);
		check(best.equals(opened(context)), "The highest bar opened " + opened(context) + ", not " + best);
		shown(context, button("< Stats"), "the way back to Stats");
		escape(context);
		shown(context, label("Coins / h per session"), "Stats after Esc in the session");
		clickButton(context, "Shafts");
		click(context, tallestBar(), "highest spawn bar");
		context.waitTicks(5);
		check(opened(context) != null, "A spawn bar opened nothing");
		clickButton(context, "< Stats");
		shown(context, label("Spawn time per session"), "Shafts after the back button");
		check(context.computeOnClient(mc -> Surveyor.SETTINGS.get().journal()).coinChart() == ChartType.LINE, "The saved chart type changed");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withCoinChart(ChartType.BARS).withSpawnChart(ChartType.BARS))));
	}

	private static void opening(ClientGameTestContext context, String end) {
		context.runOnClient(mc -> bests(PersonalBests.DEFAULTS));
		open(context);
		clickButton(context, "Personal bests");
		for (Def def : PersonalBests.DEFAULTS) {
			PersonalBests.Result result = context.computeOnClient(mc -> PersonalBests.best(def, Surveyor.JOURNAL.entries(), sessions(), Surveyor.MONEY.sessionMoney()));
			String name = PersonalBests.name(def, ShaftNames.defaults());
			if (result.entry() == null && result.session() == null) continue;
			long session = result.entry() != null ? result.entry().sessionId() : result.session().id();
			click(context, label(name), name);
			context.waitTicks(5);
			check(Long.valueOf(session).equals(opened(context)), name + " opened " + opened(context) + ", not " + session);
			if (name.equals("Gems / shaft")) shot(context, "ui-stats-best-opened" + end);
			clickButton(context, "< Stats");
			context.waitTicks(3);
			shown(context, label("Personal best"), "the list after " + name);
		}
		hover(context, label("Coins / h"), "Coins / h");
		context.waitTicks(3);
		clickButton(context, "Open session");
		context.waitTicks(3);
		check(opened(context) != null, "Open session opened nothing");
		escape(context);
		shown(context, label("Personal best"), "the list after Esc");
	}

	private static void drag(ClientGameTestContext context, String end) {
		clickButton(context, "Edit");
		hover(context, grip("Coins / h"), "grip");
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] to = context.computeOnClient(mc -> center(mc, need(mc, up(label("Shafts / h"), 2), "first row")));
		context.getInput().setCursorPos(to[0], to[1] - 8);
		context.waitTicks(3);
		shot(context, "ui-stats-drag" + end);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(3);
		List<Def> want = new ArrayList<>(PersonalBests.DEFAULTS);
		Def rate = want.stream().filter(def -> def.stat().equals("session_coin_rate")).findFirst().orElseThrow();
		want.remove(rate);
		want.addFirst(rate);
		check(bests(context).equals(want), "Order after a drag: " + bests(context));
		clickButton(context, "Done");
	}

	private static void picked(ClientGameTestContext context, String end) {
		SurveyorShots.byDay(context, false);
		clickButton(context, "Sessions");
		context.waitTicks(3);
		check(!has(context, button("Picked (3) ▾")) && !has(context, label("3 sessions")), "Sessions were still picked");
		ShotKit.drag(context, label(clock(sessions().get(1).start())), label(clock(sessions().get(3).start())));
		shot(context, "ui-stats-picking" + end);
		long shafts = context.computeOnClient(mc -> sessions().subList(1, 4).stream().mapToLong(s -> s.shafts()).sum());
		click(context, r -> {
			List<UIComponent> all = new ArrayList<>();
			allOf(r, ButtonComponent.class, all);
			return all.stream().filter(b -> buttonText((ButtonComponent) b).equals("Stats")).toList().getLast();
		}, "Stats for the picked sessions");
		context.waitTicks(5);
		shown(context, button("Picked (3) ▾"), "the range Picked");
		shown(context, r -> findEnding(r, shafts + " shafts"), shafts + " shafts");
		shot(context, "ui-stats-picked" + end);
		check(context.computeOnClient(mc -> Surveyor.SETTINGS.get().journal().statsRange()) == StatsRange.ALL_TIME, "Picked was saved as a range");
		clickButton(context, "Picked (3) ▾");
		shot(context, "ui-stats-picked-list" + end);
		click(context, inList("All-time"), "All-time");
		context.waitTicks(3);
		clickButton(context, "All-time ▾");
		click(context, inList("Picked (3)"), "Picked (3)");
		context.waitTicks(3);
		shown(context, button("Picked (3) ▾"), "Picked again");
		clickButton(context, "Sessions");
		escape(context);
		clickButton(context, "Stats");
		context.waitTicks(3);
		shown(context, button("All-time ▾"), "the saved range once nothing is picked");
	}

	private static void newPlayer(ClientGameTestContext context, String end) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		context.runOnClient(mc -> TestJournal.showShafts(List.of()));
		context.waitTicks(5);
		shown(context, label("No shafts yet"), "the text for a new player");
		check(!has(context, button("All-time ▾")), "A range with nothing to count");
		shot(context, "ui-stats-new-player" + end);
		context.runOnClient(mc -> TestJournal.showShafts(before));
		context.waitTicks(5);
	}

	// a session that lost coins gets a bar under the line
	private static void losses(ClientGameTestContext context, String end) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		JournalEntry vanguard = before.stream().filter(e -> e.loots().stream().anyMatch(loot -> loot.toString().contains("Vanguard"))).findFirst().orElseThrow();
		long at = before.getLast().enteredAt() + 86_400_000L;
		List<JournalEntry> shafts = new ArrayList<>(before);
		for (int i = 0; i < 3; i++) shafts.add(TestJournal.moved(vanguard, at, at + i * 600_000L));
		context.runOnClient(mc -> TestJournal.showShafts(shafts));
		context.waitTicks(5);
		clickButton(context, "Coins");
		shot(context, "ui-stats-losses" + end);
		context.runOnClient(mc -> TestJournal.showShafts(before));
		context.waitTicks(5);
	}
}
