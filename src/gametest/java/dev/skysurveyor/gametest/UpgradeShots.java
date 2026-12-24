package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.Result;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.screen.MenuGuideOverlay;
import dev.skysurveyor.screen.ReportScreen;
import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class UpgradeShots {
	private static final String NAME = "ui-upgrades-";
	private static final List<String> VIEWS = List.of("Upgrades", "Consumables", "Powder", "Not seen yet", "Owned");
	private static final String BUY_ORDER = "What to buy";
	private static final String ALL = "All upgrades";

	private UpgradeShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		boolean narrow = scale > 2;
		open(context);
		shot(context, "ui-upgrades" + end);
		answer(context, end, narrow);
		filters(context, end);
		have(context, end, narrow);
		goal(context, end, narrow);
		level(context, end, narrow);
		uses(context, end, narrow);
		perks(context, end, narrow);
		owned(context, end, narrow);
		menus(context, end);
		help(context, end);
		rare(context, end, narrow);
		firstRead(context, end);
	}

	private static void open(ClientGameTestContext context) {
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		clickButton(context, "Upgrades");
		rowsBuilt(context);
		view(context, "Upgrades");
	}

	private static void answer(ClientGameTestContext context, String end, boolean narrow) {
		String name = row(context, r -> r.plan().get(3).row().name());
		click(context, label(start(name)), name);
		shot(context, NAME + "row" + end);
		if (narrow) clickButton(context, "Details");
		shot(context, NAME + "details" + end);
		must(context, label("By setup cost"), "The setup cost chart is gone");
		must(context, label("With the ones above"), "No line for the upgrades above it");
		String then = row(context, r -> ProgressionText.price(r.plan().get(3).then()));
		must(context, label(then), "The step doesn't end where the plan says");
		hover(context, withId("setup-point-now"), "you now");
		shot(context, NAME + "chart-now" + end);
		zoom(context, 2);
		hover(context, UpgradeShots::setupPoint, "a point near you");
		shot(context, NAME + "chart-zoom" + end);
		zoom(context, -4);
		click(context, withId("setup-point-now"), "you now");
		context.waitTicks(5);
		must(context, label("Your setup"), "The dot didn't open what the setup is worth");
		click(context, label("▶ Divan's Chestplate"), "Divan's Chestplate");
		shot(context, NAME + "worth" + end);
		click(context, label("▼ Divan's Chestplate"), "Divan's Chestplate");
		escape(context);
		if (has(context, label("Your setup"))) throw new AssertionError("Esc kept the setup open");
		if (!narrow) return;
		must(context, label("By setup cost"), "Esc closed the details with the setup");
		escape(context);
		must(context, label("Pays back"), "Esc kept the details open");
	}

	private static void filters(ClientGameTestContext context, String end) {
		clickButton(context, BUY_ORDER + " ▾");
		context.waitTicks(3);
		shot(context, NAME + "filter" + end);
		escape(context);
		filter(context, BUY_ORDER, ALL);
		shot(context, NAME + "all" + end);
		must(context, label("▲ Pays back"), "All upgrades has no order");
		click(context, label("Price"), "price title");
		context.waitTicks(3);
		click(context, label("▲ Price"), "price title");
		shot(context, NAME + "sorted" + end);
		List<Double> prices = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream().filter(Row::priced).map(r -> r.valued().price()).sorted().toList());
		String top = row(context, r -> r.list().stream().filter(Row::priced).max(Comparator.comparingDouble(x -> x.valued().price())).orElseThrow().name());
		must(context, label(start(top)), "The most expensive of " + prices.size() + " isn't on top");
		click(context, label("Pays back"), "pays back title");
		context.waitTicks(3);
		String from = ALL;
		for (String chip : List.of("Pristine", "Fortune", "Speed", "Cooldown", "Cold Resistance")) {
			filter(context, from, "Cheapest " + chip);
			from = "Cheapest " + chip;
			must(context, label("▲ Per point"), "No price per point for " + chip);
			if (chip.equals("Pristine") || chip.equals("Cold Resistance")) shot(context, NAME + (chip.equals("Pristine") ? "stat" : "stat-long") + end);
		}
		filter(context, from, BUY_ORDER);
	}

	private static void filter(ClientGameTestContext context, String from, String to) {
		clickButton(context, from + " ▾");
		context.waitTicks(3);
		click(context, inList(to), to);
		context.waitTicks(5);
		must(context, button(to + " ▾"), to + " isn't picked");
	}

	private static void have(ClientGameTestContext context, String end, boolean narrow) {
		String[] first = context.computeOnClient(mc -> {
			Row row = Surveyor.PROGRESSION_ROWS.result().plan().stream().map(s -> s.row()).filter(r -> !r.isBundle() && r.upgrade().on().typed() == null).findFirst().orElseThrow();
			return new String[] {row.id(), row.name(), row.where()};
		});
		Gear.Mark was = mark(context, first[0]);
		click(context, label(first[1] + " " + first[2]), first[1]);
		if (narrow) clickButton(context, "Details");
		clickButton(context, "I have this");
		rowsBuilt(context);
		if (!marked(context, first[0])) throw new AssertionError("I have this marked nothing");
		if (narrow) clickButton(context, "Details");
		view(context, "Owned");
		String on = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().owned().stream().filter(p -> p.id().equals(first[0])).findFirst().orElseThrow().where());
		String item = context.computeOnClient(mc -> findLabel(root(mc), on) != null ? on : "Divan's Drill");
		click(context, label(item), item);
		if (narrow) clickButton(context, "Details");
		reveal(context, label(first[1]), "marked part");
		shot(context, NAME + "marked" + end);
		click(context, label(first[1]), "marked part");
		shot(context, NAME + "marked-part" + end);
		escape(context);
		must(context, label("On it"), "Esc didn't go back to the item");
		click(context, label(first[1]), "marked part");
		context.waitTicks(3);
		clickButton(context, "I don't have this");
		rowsBuilt(context);
		if (mark(context, first[0]) != null) throw new AssertionError("I don't have this kept the mark");
		if (narrow) clickButton(context, "Details");
		put(context, first[0], was);
		view(context, "Upgrades");
		rightClick(context, label(first[1] + " " + first[2]));
		rowsBuilt(context);
		if (!marked(context, first[0])) throw new AssertionError("A right-click marked nothing");
		put(context, first[0], was);
	}

	// a narrow list cuts long names
	private static String start(String name) {
		return name.substring(0, Math.min(20, name.length())) + "…";
	}

	private static boolean marked(ClientGameTestContext context, String id) {
		Gear.Mark mark = mark(context, id);
		return mark != null && mark.tier() >= 0;
	}

	private static void put(ClientGameTestContext context, String id, Gear.Mark mark) {
		context.runOnClient(mc -> {
			Surveyor.PROGRESSION.unmark(id);
			if (mark != null) Surveyor.PROGRESSION.gear().mark(id, mark.tier(), mark.at());
			Surveyor.PROGRESSION.upgradesChanged();
		});
		rowsBuilt(context);
	}

	private static Gear.Mark mark(ClientGameTestContext context, String id) {
		return context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().mark(id));
	}

	private static void goal(ClientGameTestContext context, String end, boolean narrow) {
		String name = row(context, r -> r.plan().get(3).row().name());
		click(context, label(start(name)), name);
		if (narrow) clickButton(context, "Details");
		clickButton(context, "Set as goal");
		rowsBuilt(context);
		if (saved(context) != 0) throw new AssertionError("The goal starts with coins");
		click(context, first(TextBoxComponent.class), "saved already box");
		context.getInput().typeChars("50k");
		shot(context, NAME + "goal-typing" + end);
		context.setScreen(() -> null);
		context.waitTicks(3);
		if (saved(context) != 50_000) throw new AssertionError("Closing the screen lost the saved coins: " + saved(context));
		open(context);
		shot(context, NAME + "goal" + end);
		must(context, button("Clear goal"), "No goal over the list");
		click(context, label(start(name)), name);
		if (narrow) clickButton(context, "Details");
		click(context, first(TextBoxComponent.class), "saved already box");
		backspace(context, 6);
		context.getInput().typeChars("1.5m");
		escape(context);
		if (saved(context) != 1_500_000) throw new AssertionError("Esc lost the saved coins: " + saved(context));
		must(context, label("Saved already"), "Esc in a box left the answer");
		if (narrow) clickButton(context, "Details");
		clickButton(context, "Clear goal");
		context.waitTicks(10);
		if (context.computeOnClient(mc -> Surveyor.PROGRESSION.goal()) != null || has(context, button("Clear goal"))) throw new AssertionError("Clear goal kept it");
		rowsBuilt(context);
	}

	private static double saved(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			Goal goal = Surveyor.PROGRESSION.goal();
			if (goal == null) throw new AssertionError("No goal set");
			return goal.saved();
		});
	}

	private static void level(ClientGameTestContext context, String end, boolean narrow) {
		String[] typed = context.computeOnClient(mc -> {
			Row row = Surveyor.PROGRESSION_ROWS.result().list().stream().filter(r -> !r.isBundle() && r.upgrade().on().typed() != null).findFirst().orElseThrow();
			return new String[] {row.id(), row.name()};
		});
		Gear.Mark was = mark(context, typed[0]);
		filter(context, BUY_ORDER, ALL);
		Finder box = first(TextBoxComponent.class);
		click(context, label(start(typed[1])), typed[1]);
		if (narrow) clickButton(context, "Details");
		click(context, box, "level box");
		backspace(context, 3);
		context.getInput().typeChars("2");
		shot(context, NAME + "level" + end);
		clickButton(context, "Sessions");
		context.waitTicks(5);
		Gear.Mark now = mark(context, typed[0]);
		if (now == null || now.tier() != 1) throw new AssertionError("Another page lost the level: " + now);
		open(context);
		view(context, "Owned");
		String[] own = context.computeOnClient(mc -> {
			Plain p = Surveyor.PROGRESSION_ROWS.result().owned().stream().filter(x -> x.id().equals(typed[0])).findFirst().orElseThrow();
			return new String[] {p.name(), p.upgrade().group() + "s"};
		});
		click(context, label(own[1]), own[1]);
		if (narrow) clickButton(context, "Details");
		shot(context, NAME + "owned-kind" + end);
		rightClick(context, lastLabel(own[0]));
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> need(mc, box, "level box") instanceof TextBoxComponent b && b.isFocused())) throw new AssertionError("A right-click didn't open the level");
		shot(context, NAME + "owned-level" + end);
		escape(context);
		escape(context);
		if (narrow) clickButton(context, "Details");
		put(context, typed[0], was);
		open(context);
		filter(context, ALL, BUY_ORDER);
	}

	private static void uses(ClientGameTestContext context, String end, boolean narrow) {
		view(context, "Consumables");
		shot(context, NAME + "consumables" + end);
		String name = row(context, r -> r.uses().stream().filter(u -> u.use().makes() > 1 || u.net() < 0).findFirst().orElse(r.uses().getLast()).name());
		click(context, label(start(name)), name);
		if (narrow) clickButton(context, "Details");
		shot(context, NAME + "consumable" + end);
		if (narrow) clickButton(context, "Details");
		click(context, label("Lasts"), "lasts title");
		context.waitTicks(3);
		must(context, label("▼ Lasts"), "Consumables don't sort");
	}

	private static void perks(ClientGameTestContext context, String end, boolean narrow) {
		view(context, "Powder");
		shot(context, NAME + "powder" + end);
		if (narrow) {
			clickButton(context, "Details");
			must(context, r -> search(r, c -> c instanceof LabelComponent l && l.text().getString().matches(".* \\d+ to \\d+")), "No level next to what a perk costs");
			shot(context, NAME + "perk" + end);
			clickButton(context, "Details");
		}
		if (!has(context, label("Eager Adventurer"))) return;
		click(context, label("Eager Adventurer"), "perk that adds nothing");
		shot(context, NAME + "perk-nothing" + end);
	}

	private static void owned(ClientGameTestContext context, String end, boolean narrow) {
		view(context, "Owned");
		shot(context, NAME + "owned" + end);
		if (narrow) {
			clickButton(context, "Details");
			shot(context, NAME + "owned-item" + end);
			clickButton(context, "Details");
			scrollIn(context, lastLabel("Divan's Helmet"), -40);
			shot(context, NAME + "owned-end" + end);
			toTop(context);
		}
		view(context, "Upgrades");
	}

	private static void menus(ClientGameTestContext context, String end) {
		String button = context.computeOnClient(mc -> buttonText(findStarting(root(mc), "Menus ")));
		clickButton(context, button);
		shot(context, NAME + "menus" + end);
		context.runOnClient(mc -> {
			List<UIComponent> all = new ArrayList<>();
			allOf(root(mc), ButtonComponent.class, all);
			List<ButtonComponent> opens = all.stream().map(b -> (ButtonComponent) b).filter(b -> buttonText(b).equals("Open")).toList();
			if (opens.size() != Menu.values().length) throw new AssertionError(opens.size() + " menu buttons");
			if (opens.stream().anyMatch(b -> b.active())) throw new AssertionError("A menu can be opened without SkyBlock");
			opens.forEach(b -> b.active(true));
		});
		context.waitTicks(2);
		shot(context, NAME + "menus-lit" + end);
		escape(context);
		if (has(context, label("Your menus"))) throw new AssertionError("Esc kept the menus open");
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen)) throw new AssertionError("Esc closed the page with the menus");
		clickButton(context, button);
		clickButton(context, "Done");
		context.waitTicks(3);
		if (has(context, label("Your menus"))) throw new AssertionError("Done kept the menus open");
		view(context, "Powder");
		context.runOnClient(mc -> MenuGuideOverlay.started(Menu.PETS, back(mc.gui.screen(), "UpgradesPage")));
		context.setScreen(() -> TestMenus.pages("(1/3) Pets"));
		context.waitTicks(10);
		context.setScreen(() -> null);
		context.waitTicks(20);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen)) throw new AssertionError("Closing the menu didn't bring the page back");
		must(context, label("▼ Per 1M powder"), "The page came back on another view");
		view(context, "Upgrades");
	}

	// the same way back the buttons give along
	static Supplier<Screen> back(Screen screen, String of) {
		try {
			Field pages = SurveyorScreen.class.getDeclaredField("pages");
			pages.setAccessible(true);
			for (Object page : ((Map<?, ?>) pages.get(screen)).values()) {
				if (!page.getClass().getSimpleName().equals(of)) continue;
				Field menus = page.getClass().getDeclaredField("menus");
				menus.setAccessible(true);
				Field back = menus.get(page).getClass().getDeclaredField("back");
				back.setAccessible(true);
				@SuppressWarnings("unchecked")
				Supplier<Screen> out = (Supplier<Screen>) back.get(menus.get(page));
				return out;
			}
			throw new AssertionError("No " + of);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void help(ClientGameTestContext context, String end) {
		clickButton(context, "?");
		shot(context, NAME + "help" + end);
		clickButton(context, "Report a wrong one");
		context.waitTicks(20);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof ReportScreen)) throw new AssertionError("Report didn't open");
		shot(context, NAME + "report" + end);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		if (context.computeOnClient(mc -> mc.gui.screen() instanceof ReportScreen)) escape(context);
		must(context, button("Report a wrong one"), "The report didn't come back to the page");
		escape(context);
		must(context, label("Pays back"), "Esc kept the help open");
	}

	private static void rare(ClientGameTestContext context, String end, boolean narrow) {
		filter(context, BUY_ORDER, ALL);
		String unseen = row(context, r -> r.list().stream().filter(x -> x.unseen() && !x.isBundle() && x.upgrade().on().typed() == null).map(Row::name).findFirst().orElse(null));
		if (unseen != null) {
			String id = row(context, r -> r.list().stream().filter(x -> x.name().equals(unseen)).findFirst().orElseThrow().id());
			click(context, label(start(unseen)), "unseen row");
			if (narrow) clickButton(context, "Details");
			shot(context, NAME + "unseen" + end);
			if (has(context, button("I don't have this"))) {
				Gear.Mark was = mark(context, id);
				clickButton(context, "I don't have this");
				rowsBuilt(context);
				if ((was == null) == (mark(context, id) == null)) throw new AssertionError("I don't have this changed nothing");
				put(context, id, was);
			}
			if (narrow && has(context, label("By setup cost"))) clickButton(context, "Details");
		} else {
			skip(NAME + "unseen" + end);
		}
		Map<String, Gear.Seen> was = onlyDrill(context, "SOME_OTHER_DRILL", "Jasper Drill X");
		rowsBuilt(context);
		Finder heading = label("Can't be valued");
		reveal(context, heading, "can't be valued");
		Plain blocked = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().leftOut().getFirst().row());
		scrollIn(context, heading, -40);
		click(context, lastLabel(start(blocked.name())), "blocked row");
		if (narrow) clickButton(context, "Details");
		shot(context, NAME + "blocked" + end);
		if (has(context, button("I have this"))) throw new AssertionError("An item the list doesn't know can be marked");
		if (narrow) clickButton(context, "Details");
		drillsBack(context, was);
		filter(context, ALL, BUY_ORDER);
	}

	private static void firstRead(ClientGameTestContext context, String end) {
		String before = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().toJson().toString());
		gear(context, new Gear());
		context.waitTicks(20);
		shot(context, NAME + "first-read" + end);
		must(context, label("Join SkyBlock…"), "No list of menus to read first");
		gear(context, Gear.fromJson(before));
		rowsBuilt(context);
		must(context, label("Pays back"), "The list didn't come back");
		context.setScreen(() -> null);
	}

	static void gear(ClientGameTestContext context, Gear gear) {
		context.runOnClient(mc -> {
			try {
				Field field = Surveyor.PROGRESSION.getClass().getDeclaredField("gear");
				field.setAccessible(true);
				field.set(Surveyor.PROGRESSION, gear);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
			Surveyor.PROGRESSION.upgradesChanged();
		});
	}

	private static void view(ClientGameTestContext context, String name) {
		if (has(context, button(name)) && !name.equals("Upgrades")) {
			clickButton(context, name);
		} else if (name.equals("Upgrades") && has(context, button("Consumables"))) {
			click(context, sibling(button("Consumables"), -1), name);
		} else {
			for (String open : VIEWS) {
				if (!has(context, button(open + " ▾"))) continue;
				clickButton(context, open + " ▾");
				context.waitTicks(3);
				click(context, inList(name), name);
				break;
			}
		}
		context.waitTicks(5);
	}

	private static String row(ClientGameTestContext context, Function<Result, String> of) {
		return context.computeOnClient(mc -> of.apply(Surveyor.PROGRESSION_ROWS.result()));
	}

	static void escape(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
	}

	static void must(ClientGameTestContext context, Finder finder, String wrong) {
		if (!has(context, finder)) throw new AssertionError(wrong);
	}

	static Map<String, Gear.Seen> onlyDrill(ClientGameTestContext context, String id, String name) {
		Map<String, Gear.Seen> was = new HashMap<>();
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			JsonObject data = new JsonObject();
			data.addProperty("id", id);
			for (String key : List.copyOf(gear.toJson().getAsJsonObject("slots").keySet())) {
				boolean held = key.endsWith(".drill");
				if (!held && !key.startsWith(Gear.DRILL + ".")) continue;
				was.put(key, gear.slot(key, now));
				gear.slot(key, held ? new Gear.Item(name, data) : null, now);
			}
			Surveyor.PROGRESSION.upgradesChanged();
		});
		return was;
	}

	static void drillsBack(ClientGameTestContext context, Map<String, Gear.Seen> was) {
		context.runOnClient(mc -> {
			was.forEach((key, seen) -> {
				if (seen != null) Surveyor.PROGRESSION.gear().slot(key, seen.item(), seen.at());
			});
			Surveyor.PROGRESSION.upgradesChanged();
		});
		rowsBuilt(context);
	}

	static void rowsBuilt(ClientGameTestContext context) {
		context.waitTicks(20);
		for (int i = 0; i < 60 && !context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.state() == ProgressionRows.State.READY); i++) {
			context.waitTicks(5);
		}
		context.waitTicks(20);
	}

	static void zoom(ClientGameTestContext context, int steps) {
		for (int i = 0; i < Math.abs(steps); i++) {
			context.getInput().scroll(Math.signum(steps));
			context.waitTicks(1);
		}
		context.waitTicks(2);
	}

	static Finder withId(String id) {
		return r -> search(r, c -> id.equals(c.id()));
	}

	static UIComponent setupPoint(UIComponent component) {
		UIComponent out = null;
		String id = component.id();
		if (id != null && id.startsWith("setup-point-") && !id.equals("setup-point-now")) out = component;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				UIComponent found = setupPoint(child);
				if (found != null) out = found;
			}
		}
		return out;
	}
}
