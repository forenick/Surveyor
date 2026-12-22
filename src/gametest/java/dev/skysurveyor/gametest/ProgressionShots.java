package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.screen.MenuGuideOverlay;

import static dev.skysurveyor.gametest.ShotKit.*;

final class ProgressionShots {
	static void perScale(ClientGameTestContext context, int scale) {
		openJournal(context);
		clickButton(context, "Progression");
		for (int i = 0; i < 60 && !context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.state() == ProgressionRows.State.READY); i++) {
			context.waitTicks(5);
		}
		context.waitTicks(10);
		if (has(context, button("What to buy"))) click(context, button("What to buy"), "buy order chip");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-scale" + scale);
		if (!has(context, label("Coins / h by setup cost"))) throw new AssertionError("Setup cost chart missing at scale " + scale);
		if (scale < 4) {
			hover(context, withId("setup-point-now"), "you now point");
			context.waitTicks(3);
			context.takeScreenshot("progression-setup-now-scale" + scale);
			click(context, withId("setup-point-now"), "you now dot");
			context.waitTicks(3);
			parkCursor(context);
			context.takeScreenshot("progression-setup-worth-scale" + scale);
			hover(context, withId("setup-point-now"), "you now point");
			zoom(context, 2);
			context.takeScreenshot("progression-setup-half-scale" + scale);
			zoom(context, 2);
			hover(context, ProgressionShots::setupPoint, "a point near you");
			context.waitTicks(3);
			context.takeScreenshot("progression-setup-hover-scale" + scale);
			zoom(context, -4);
			parkCursor(context);
		}
		pageBar(context, "progression", scale);
		helpShot(context, "progression-help-scale" + scale);
		click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-all-scale" + scale);
		click(context, label("Price"), "price header");
		context.waitTicks(5);
		context.takeScreenshot("progression-sort-price-scale" + scale);
		click(context, label("Price ▲"), "price header again");
		context.waitTicks(5);
		context.takeScreenshot("progression-sort-price-down-scale" + scale);
		click(context, label("Pays back"), "pays back header");
		context.waitTicks(5);
		if (!has(context, label("Pays back ▲"))) throw new AssertionError("Pays back sort not back at scale " + scale);
		bundleShots(context, scale);
		if (has(context, label("Blue Cheese Goblin Omelette…"))) {
			click(context, label("Blue Cheese Goblin Omelette…"), "forged row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-forged-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
			}
		} else {
			skip("progression-forged-scale" + scale);
		}
		if (has(context, label("Hephaestus Relic…"))) {
			click(context, label("Hephaestus Relic…"), "sold row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-sold-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
			}
		} else {
			skip("progression-sold-scale" + scale);
		}
		if (has(context, button("Pristine"))) {
			click(context, button("Pristine"), "pristine chip");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-stat-scale" + scale);
			click(context, button("All upgrades"), "all chip");
			context.waitTicks(5);
		} else {
			skip("progression-stat-scale" + scale);
		}
		for (String[] page : new String[][] {{"Not seen yet", "notseen"}, {"Owned", "owned"}}) {
			if (!has(context, buttonStarting(page[0]))) {
				skip("progression-" + page[1] + "-scale" + scale);
				continue;
			}
			click(context, buttonStarting(page[0]), page[0] + " view");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-" + page[1] + "-scale" + scale);
		}
		click(context, buttonStarting("Upgrades"), "upgrades view");
		context.waitTicks(3);
		consumableShots(context, scale);
		powderShots(context, scale);
		goalShots(context, scale);
		menuShots(context, scale);
		unseenShots(context, scale);
		firstDrillShots(context, scale);
		if (scale == 2) blockedShot(context);
	}

	static Finder menuBar() {
		return r -> {
			List<UIComponent> all = new ArrayList<>();
			allOf(r, ButtonComponent.class, all);
			return all.stream().filter(b -> b.height() == 16 && buttonText((ButtonComponent) b).contains("Pets")).findFirst().orElse(null);
		};
	}

	private static void unseenShots(ClientGameTestContext context, int scale) {
		Map<String, Gear.Mark> was = new HashMap<>();
		Map<String, Gear.Seen> slots = new HashMap<>();
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			Gear.Mark mark = gear.mark("wisp");
			if (mark != null) was.put("wisp", mark);
			gear.unmark("wisp");
			for (String key : List.copyOf(gear.toJson().getAsJsonObject("slots").keySet())) {
				if (!key.startsWith(Gear.DEPLOYABLE)) continue;
				slots.put(key, gear.slot(key, now));
				gear.slot(key, null, now);
			}
			Surveyor.PROGRESSION.upgradesChanged();
		});
		openJournal(context);
		clickButton(context, "Progression");
		rowsBuilt(context);
		if (has(context, button("All upgrades"))) click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		Finder row = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream().filter(r -> r.unseen() && !r.isBundle())
				.findFirst().map(r -> label(r.name() + "…")).orElse(null));
		if (row == null || !has(context, row)) {
			skip("progression-unseen-scale" + scale);
		} else {
			reveal(context, row, "unseen row");
			click(context, row, "unseen row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-unseen-scale" + scale);
			click(context, button("Report"), "report button");
			context.waitTicks(20);
			context.takeScreenshot("progression-report-scale" + scale);
			context.setScreen(() -> null);
		}
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			slots.forEach((key, seen) -> gear.slot(key, seen.item(), System.currentTimeMillis()));
			was.forEach((id, mark) -> gear.mark(id, mark.tier(), mark.at()));
			Surveyor.PROGRESSION.upgradesChanged();
		});
	}

	private static void blockedShot(ClientGameTestContext context) {
		Map<String, Gear.Seen> was = onlyDrill(context, "SOME_OTHER_DRILL", "Jasper Drill X");
		openJournal(context);
		clickButton(context, "Progression");
		rowsBuilt(context);
		if (has(context, button("All upgrades"))) click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		Finder heading = label("Can't be valued…");
		if (has(context, heading)) {
			reveal(context, heading, "can't be valued heading");
			Finder row = label("Jasper Drill X");
			if (has(context, row)) click(context, row, "blocked row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-blocked-scale2");
		} else {
			skip("progression-blocked-scale2 (no blocked row)");
		}
		drillsBack(context, was);
	}

	private static void firstDrillShots(ClientGameTestContext context, int scale) {
		List<String> power = List.of("relic_of_power", "relic_jade", "relic_amber", "relic_topaz", "relic_recomb");
		Map<String, Gear.Seen> was = onlyDrill(context, "TITANIUM_DRILL_1", "Titanium Drill DR-X355");
		Map<String, Gear.Mark> marks = new HashMap<>();
		context.runOnClient(mc -> power.forEach(id -> {
			Gear.Mark mark = Surveyor.PROGRESSION.gear().mark(id);
			if (mark != null) marks.put(id, mark);
			Surveyor.PROGRESSION.gear().mark(id, -1, 4_200_000_000_000L);
			Surveyor.PROGRESSION.upgradesChanged();
		}));
		context.runOnClient(mc -> Surveyor.PROGRESSION.gear().hotm(4, 5, System.currentTimeMillis()));
		openJournal(context);
		clickButton(context, "Progression");
		rowsBuilt(context);
		if (has(context, button("What to buy"))) click(context, button("What to buy"), "buy order chip");
		context.waitTicks(5);
		if (has(context, label("Efficiency V…"))) click(context, label("Efficiency V…"), "free row");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-free-scale" + scale);
		if (scale == 4) {
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
		}
		click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		String name = context.computeOnClient(mc -> {
			ProgressionList.Row r = Surveyor.PROGRESSION_ROWS.result().row("relic_of_power");
			return r == null ? null : r.name();
		});
		Finder drill = label("Titanium Drill DR-X455…");
		if (has(context, drill)) {
			reveal(context, drill, "hotm row");
			click(context, drill, "hotm row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-hotm-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
			}
		} else {
			skip("progression-hotm-scale" + scale);
		}
		Finder row = name == null ? r -> null : label(name + "…");
		if (has(context, row)) {
			reveal(context, row, "power row");
			click(context, row, "power row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-power-scale" + scale);
		} else {
			skip("progression-power-scale" + scale);
		}
		context.runOnClient(mc -> power.forEach(id -> {
			Surveyor.PROGRESSION.gear().unmark(id);
			if (marks.containsKey(id)) Surveyor.PROGRESSION.gear().mark(id, marks.get(id).tier(), marks.get(id).at());
		}));
		context.runOnClient(mc -> Surveyor.PROGRESSION.gear().hotm(10, 0, System.currentTimeMillis()));
		drillsBack(context, was);
	}

	private static Map<String, Gear.Seen> onlyDrill(ClientGameTestContext context, String id, String name) {
		Map<String, Gear.Seen> was = new HashMap<>();
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			com.google.gson.JsonObject data = new com.google.gson.JsonObject();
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

	private static void drillsBack(ClientGameTestContext context, Map<String, Gear.Seen> was) {
		context.runOnClient(mc -> {
			was.forEach((key, seen) -> {
				if (seen != null) Surveyor.PROGRESSION.gear().slot(key, seen.item(), seen.at());
			});
			Surveyor.PROGRESSION.upgradesChanged();
		});
		rowsBuilt(context);
	}

	private static void bundleShots(ClientGameTestContext context, int scale) {
		List<String> ids = List.of("attr_freezing_spread", "frozen_skin", "reaper_pepper", "attr_cold_resistance");
		context.runOnClient(mc -> ids.forEach(id -> Surveyor.PROGRESSION.mark(id, id.equals("attr_freezing_spread") ? 9 : 0)));
		rowsBuilt(context);
		String to = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream().filter(r -> r.isBundle())
				.map(r -> Character.toUpperCase(r.where().charAt(0)) + r.where().substring(1)).findFirst().orElse(null));
		Finder row = to == null ? r -> null : label(to + "…");
		if (has(context, row)) {
			reveal(context, row, "bundle row");
			click(context, row, "bundle row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-bundle-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
			}
			click(context, button("What to buy"), "buy order chip");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-bundle-order-scale" + scale);
			click(context, button("All upgrades"), "all chip");
			context.waitTicks(5);
		} else {
			skip("progression-bundle-scale" + scale);
		}
		context.runOnClient(mc -> ids.forEach(Surveyor.PROGRESSION::unmark));
		rowsBuilt(context);
	}

	static void rowsBuilt(ClientGameTestContext context) {
		context.waitTicks(20);
		for (int i = 0; i < 60 && !context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.state() == ProgressionRows.State.READY); i++) {
			context.waitTicks(5);
		}
		context.waitTicks(20);
	}

	private static void menuShots(ClientGameTestContext context, int scale) {
		if (!has(context, menuBar())) {
			skip("progression-menus-scale" + scale);
			return;
		}
		parkCursor(context);
		context.takeScreenshot("progression-menus-scale" + scale);
		if (scale == 2) {
			context.runOnClient(mc -> {
				for (Menu m : Menu.values()) {
					for (String text : List.of(m.label, "✔ " + m.label)) {
						ButtonComponent b = findStarting(root(mc), ProgressionText.tree(text));
						if (b != null) b.active(true);
					}
				}
			});
			context.waitTicks(2);
			context.takeScreenshot("progression-menus-lit-scale2");
			context.runOnClient(mc -> Surveyor.PROGRESSION.gear().loadoutsRead(System.currentTimeMillis() - 2 * 60 * 60_000L));
			click(context, button("All upgrades"), "all chip");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-menus-read-scale2");
		}
		context.runOnClient(mc -> MenuGuideOverlay.started(Menu.PETS));
		context.setScreen(() -> fakeMenu("(1/3) Pets"));
		context.waitTicks(10);
		context.setScreen(() -> fakeMenu("(2/3) Pets"));
		context.waitTicks(10);
		parkCursor(context);
		context.takeScreenshot("progression-menu-panel-scale" + scale);
		context.setScreen(() -> null);
		context.waitTicks(20);
		boolean back = context.computeOnClient(mc -> mc.gui.screen() instanceof JournalScreen);
		if (!back) throw new AssertionError("closing the menu didnt bring the tab back");
		if (scale == 2) {
			parkCursor(context);
			context.takeScreenshot("progression-menu-back-scale2");
			context.runOnClient(mc -> MenuGuideOverlay.started(Menu.LEVELS));
			context.setScreen(ProgressionShots::fakeLeveling);
			context.waitTicks(10);
			parkCursor(context);
			context.takeScreenshot("progression-menu-levels-scale2");
			context.setScreen(() -> null);
			context.waitTicks(20);
			context.runOnClient(mc -> MenuGuideOverlay.started(Menu.PETS));
			context.setScreen(() -> fakeMenu("Pets"));
			context.waitTicks(10);
			parkCursor(context);
			context.takeScreenshot("progression-menu-one-page-scale2");
			context.setScreen(() -> null);
			context.waitTicks(20);
			int reads = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().reads());
			for (int page = 9; page <= 12; page++) {
				String title = "(" + page + "/12) Attribute Menu";
				context.setScreen(() -> fakeMenu(title));
				context.waitTicks(2);
			}
			context.setScreen(() -> null);
			int read = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().reads()) - reads;
			if (read < 4) throw new AssertionError("only " + read + " of 4 fast pages read");
			context.waitTicks(5);
		}
	}

	private static net.minecraft.client.gui.screens.Screen fakeLeveling() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.world.SimpleContainer box = new net.minecraft.world.SimpleContainer(54);
		ItemStack pane = new ItemStack(Items.STAINED_GLASS_PANE.black());
		pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		for (int i = 0; i < 54; i++) box.setItem(i, pane.copy());
		ItemStack ways = new ItemStack(Items.WRITABLE_BOOK);
		ways.set(DataComponents.CUSTOM_NAME, Component.literal("§aWays to Level Up"));
		box.setItem(16, ways);
		ItemStack close = new ItemStack(Items.BARRIER);
		close.set(DataComponents.CUSTOM_NAME, Component.literal("§cClose"));
		box.setItem(49, close);
		return new net.minecraft.client.gui.screens.inventory.ContainerScreen(net.minecraft.world.inventory.ChestMenu.sixRows(1, mc.player.getInventory(), box),
				mc.player.getInventory(), Component.literal("SkyBlock Leveling"));
	}

	private static net.minecraft.client.gui.screens.Screen fakeMenu(String title) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.world.SimpleContainer box = new net.minecraft.world.SimpleContainer(54);
		ItemStack pane = new ItemStack(Items.STAINED_GLASS_PANE.black());
		pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		for (int i = 0; i < 54; i++) {
			if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) box.setItem(i, pane.copy());
		}
		for (int i = 0; i < 12; i++) box.setItem(10 + i / 7 * 9 + i % 7, new ItemStack(Items.BONE));
		ItemStack next = new ItemStack(Items.ARROW);
		next.set(DataComponents.CUSTOM_NAME, Component.literal("§aNext Page"));
		box.setItem(53, next);
		ItemStack close = new ItemStack(Items.BARRIER);
		close.set(DataComponents.CUSTOM_NAME, Component.literal("§cClose"));
		box.setItem(49, close);
		return new net.minecraft.client.gui.screens.inventory.ContainerScreen(net.minecraft.world.inventory.ChestMenu.sixRows(1, mc.player.getInventory(), box),
				mc.player.getInventory(), Component.literal(title));
	}

	private static void powderShots(ClientGameTestContext context, int scale) {
		List<String> names = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().perks().stream().map(p -> p.perk().name()).toList());
		if (names.isEmpty() || !has(context, buttonStarting("Powder"))) {
			skip("progression-powder-scale" + scale);
			return;
		}
		click(context, buttonStarting("Powder"), "powder view");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-powder-scale" + scale);
		List<String> picks = scale == 2 ? List.of(names.getFirst(), "Eager Adventurer") : List.of(names.getFirst());
		for (String pick : picks) {
			if (!has(context, label(pick + "…"))) {
				skip("progression-perk-" + pick + "-scale" + scale);
				continue;
			}
			click(context, label(pick + "…"), pick);
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-perk-" + (pick.equals(names.getFirst()) ? "top" : "nothing") + "-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
			}
		}
		click(context, buttonStarting("Upgrades"), "upgrades view");
		context.waitTicks(3);
	}

	private static void consumableShots(ClientGameTestContext context, int scale) {
		List<String> names = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().uses().stream().map(u -> u.name()).toList());
		if (names.isEmpty() || !has(context, buttonStarting("Consumables"))) {
			skip("progression-consumables-scale" + scale);
			return;
		}
		click(context, buttonStarting("Consumables"), "consumables view");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-consumables-scale" + scale);
		List<String> picks = scale == 2 ? List.of("Chilled Pri", "Cold Resistance IV") : List.of("Chilled Pri");
		for (String pick : picks) {
			if (!has(context, label(pick + "…"))) {
				skip("progression-consumable-" + pick + "-scale" + scale);
				continue;
			}
			click(context, label(pick + "…"), pick);
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-consumable-" + (pick.startsWith("Cold") ? "potion" : "potato") + "-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
			}
		}
		click(context, buttonStarting("Upgrades"), "upgrades view");
		context.waitTicks(3);
	}

	private static void zoom(ClientGameTestContext context, int steps) {
		for (int i = 0; i < Math.abs(steps); i++) {
			context.getInput().scroll(Math.signum(steps));
			context.waitTicks(1);
		}
		context.waitTicks(2);
	}

	private static Finder withId(String id) {
		return r -> byId(r, id);
	}

	private static UIComponent byId(UIComponent component, String id) {
		if (id.equals(component.id())) return component;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				UIComponent found = byId(child, id);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static UIComponent setupPoint(UIComponent component) {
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

	private static void goalShots(ClientGameTestContext context, int scale) {
		String top = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream()
				.filter(r -> r.priced() && r.valued().gain() > 0).map(r -> r.name()).findFirst().orElse(null));
		if (top == null) {
			skip("progression-goal-scale" + scale);
			return;
		}
		String start = (top.length() > 10 ? top.substring(0, 10) : top) + "…";
		click(context, label(start), "goal row");
		context.waitTicks(5);
		clickButton(context, "Set as goal");
		context.waitTicks(10);
		if (!has(context, label("Saved already"))) click(context, label(start), "goal row again");
		context.waitTicks(5);
		reveal(context, label("Saved already"), "saved already");
		click(context, sibling(label("Saved already"), 1), "saved already box");
		context.getInput().typeChars("50k");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(20);
		parkCursor(context);
		context.takeScreenshot("progression-goal-scale" + scale);
		if (scale == 4) {
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-goal-strip-scale4");
		}
		if (scale == 2) {
			String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
			context.runOnClient(mc -> {
				HudLayout layout = HudLayout.fromJson(before);
				HudLayout.Box box = new HudLayout.Box();
				box.id = "goal-shot";
				box.title = "Goal";
				box.showElsewhere = true;
				box.anchorX = HudLayout.Anchor.MIDDLE;
				box.anchorY = HudLayout.Anchor.MIDDLE;
				for (HudLayout.ShowAs as : HudLayout.ShowAs.values()) {
					HudLayout.Line line = new HudLayout.Line(HudValue.GOAL);
					line.showAs(as);
					box.lines.add(line);
				}
				box.lines.add(new HudLayout.Line(HudValue.GOAL_LEFT));
				box.lines.add(new HudLayout.Line(HudValue.GOAL_TIME));
				layout.boxes.add(box);
				Surveyor.HUD.setLayout(layout);
			});
			context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
			context.waitTicks(10);
			context.takeScreenshot("hud-goal-lines-scale2");
			context.setScreen(() -> null);
			context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));
			context.waitTicks(5);
		}
		context.setScreen(() -> null);
		String name = top;
		context.runOnClient(mc -> Surveyor.GOAL_ALERT.show(name, System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("goal-reached-scale" + scale);
		context.runOnClient(mc -> Surveyor.PROGRESSION.clearGoal());
		openJournal(context);
		clickButton(context, "Progression");
		context.waitTicks(10);
	}
}
