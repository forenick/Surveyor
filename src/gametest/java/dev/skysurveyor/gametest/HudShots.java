package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.screen.Switch;
import dev.skysurveyor.settings.SummarySettings;

import static dev.skysurveyor.gametest.ShotKit.*;

// Edit HUD, driven the way a player uses it. every run ends with the layout it started with
final class HudShots {
	private HudShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		String before = json(context);
		openHudEditor(context);
		shot(context, "hud-boxes" + end);
		placeShots(context, "hud-boxes", scale);
		helpAndNewBox(context, end);
		boxPage(context, end);
		addLine(context, end);
		linePage(context, end);
		otherSide(context, end);
		restore(context, before);
		sizeStays(context);
		restore(context, before);
		abilityLineShot(context, scale);
		titleShots(context, scale);
		restore(context, before);
	}

	private static void helpAndNewBox(ClientGameTestContext context, String end) {
		clickButton(context, "?");
		shot(context, "hud-help" + end);
		escape(context);
		must(context, button("+ New box"), "Esc didn't leave the help page");
		clickButton(context, "+ New box");
		shot(context, "hud-new-box" + end);
		clickButton(context, "< Boxes");
		context.waitTicks(3);
		hoverLabel(context, "Session profit");
		shot(context, "hud-boxes-pointed" + end);
	}

	private static void boxPage(ClientGameTestContext context, String end) {
		clickLabel(context, "Spawn");
		context.waitTicks(3);
		shot(context, "hud-box" + end);
		must(context, button("Delete box"), "A click on a row didn't open its box");
		clickButton(context, "Colours");
		shot(context, "hud-colours" + end);
		escape(context);
		must(context, button("Delete box"), "Esc didn't go back from Colours to the box");
	}

	private static void addLine(ClientGameTestContext context, String end) {
		int lines = box(context, "spawn", box -> box.lines.size());
		clickButton(context, "+ Line");
		shot(context, "hud-add-line" + end);
		click(context, label("Shafts"), "Shafts value");
		shot(context, "hud-add-line-periods" + end);
		click(context, button("Per hour"), "Per hour");
		context.waitTicks(5);
		HudLayout.Line added = box(context, "spawn", box -> box.lines.getLast());
		if (box(context, "spawn", box -> box.lines.size()) != lines + 1 || added.hudValue() != HudValue.SHAFTS_PER_HOUR) {
			throw new AssertionError("Per hour wasn't added: " + added.value);
		}
		escape(context);
	}

	private static void linePage(ClientGameTestContext context, String end) {
		click(context, labelStarting("Avg"), "Avg line");
		shot(context, "hud-line" + end);
		must(context, button("Remove line"), "A click on a line didn't open its page");
		click(context, button("Advanced"), "Advanced");
		shot(context, "hud-line-advanced" + end);
		click(context, button("Values"), "Values");
		shot(context, "hud-line-advanced-no-list" + end);
		click(context, button("Values"), "Values");
		escape(context);
		must(context, button("Delete box"), "Esc didn't go back from a line to its box");
	}

	private static void otherSide(ClientGameTestContext context, String end) {
		clickButton(context, "< Boxes");
		context.waitTicks(3);
		clickLabel(context, "Current shaft");
		context.waitTicks(5);
		shot(context, "hud-box-other-side" + end);
		int x = context.computeOnClient(mc -> need(mc, button("Delete box"), "Delete box").x());
		int middle = context.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth() / 2);
		if (x > middle) throw new AssertionError("The panel stayed over the picked box");
	}

	private static void sizeStays(ClientGameTestContext context) {
		openHudEditor(context);
		float before = box(context, "money", box -> box.scale);
		float otherBefore = box(context, "session", box -> box.scale);
		clickBox(context, "money");
		double[] at = boxCenter(context, "money");
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().scroll(-2);
		context.waitTicks(5);
		float size = box(context, "money", box -> box.scale);
		double[] other = boxCenter(context, "session");
		context.getInput().setCursorPos(other[0], other[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		if (Math.abs(before - 0.2f - size) > 0.01f) throw new AssertionError("Scrolling didn't size the box: " + size);
		if (box(context, "money", box -> box.scale) != size) throw new AssertionError("Picking another box changed the size of the one before");
		if (box(context, "session", box -> box.scale) != otherBefore) throw new AssertionError("Picking a box changed its size");
	}

	private static void abilityLineShot(ClientGameTestContext context, int scale) {
		HudLayout.Line ability = new HudLayout.Line(HudValue.PICKAXE_ABILITY);
		ability.labelColor = "b";
		context.runOnClient(mc -> Surveyor.HUD.layout().boxes.getFirst().lines.add(ability));
		openHudEditor(context);
		context.takeScreenshot("hud-ability-line-scale" + scale);
		context.runOnClient(mc -> Surveyor.HUD.layout().boxes.getFirst().lines.remove(ability));
		context.setScreen(() -> null);
		context.waitTicks(2);
	}

	private static void titleShots(ClientGameTestContext context, int scale) {
		openHudEditor(context);
		// at the higher scales the panel is over a part of the title
		double[] from = boxCenter(context, HudLayout.ALERTS_ID);
		from[0] -= scale > 2 ? 200 : 0;
		dragFrom(context, from, new double[] {from[0] * 0.6, from[1] * 0.45});
		context.getInput().scroll(-3);
		shot(context, "hud-titles-moved-scale" + scale);
		HudLayout.Box moved = context.computeOnClient(mc -> Surveyor.HUD.layout().alerts);
		if (moved == null || Math.abs(moved.scale - 0.7f) > 0.01f) throw new AssertionError("Alert spot not moved + sized: " + moved);
		if (context.computeOnClient(mc -> Surveyor.HUD.layout().entryTitle) != null) throw new AssertionError("Entry title moved too");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.ABILITY.showReady());
		context.waitTicks(10);
		context.takeScreenshot("alert-moved-scale" + scale);
		context.waitTicks(2);
	}

	static void extras(ClientGameTestContext context) {
		String before = json(context);
		opensAndCloses(context);
		openHudEditor(context);
		if (!json(context).equals(before)) throw new AssertionError("Opening the editor changed hud.json");
		editing(context);
		lineOrder(context);
		colours(context);
		undoing(context, before);
		presets(context);
		search(context);
		advanced(context);
		drops(context);
		keys(context);
		resetAll(context);
		toast(context);
		restore(context, before);
	}

	private static void opensAndCloses(ClientGameTestContext context) {
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		clickButton(context, "Edit HUD");
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof EditHudScreen)) throw new AssertionError("Edit HUD didn't open");
		clickButton(context, "Done");
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen)) throw new AssertionError("Done didn't go back");
	}

	private static void editing(ClientGameTestContext context) {
		clickBox(context, "spawn");
		context.waitTicks(3);
		click(context, first(TextBoxComponent.class), "title field");
		context.getInput().pressKey(InputConstants.KEY_END);
		context.getInput().typeChars(" test");
		context.waitTicks(5);
		shot(context, "hud-title-typed-scale2");
		if (!"Spawn test".equals(box(context, "spawn", box -> box.title))) throw new AssertionError("The title wasn't typed");
		must(context, label("Spawn test"), "The panel kept the old name");
		click(context, button("Frame"), "Frame");
		click(context, button("Centre"), "Centre");
		click(context, button("Elsewhere"), "Elsewhere");
		context.waitTicks(3);
		HudLayout.Box now = box(context, "spawn", box -> box);
		if (now.background != HudLayout.Background.FRAME || now.align != HudLayout.Align.CENTER || !now.showElsewhere) {
			throw new AssertionError("A choice of the box page did nothing");
		}
		hover(context, button("Elsewhere"), "Elsewhere");
		shot(context, "hud-show-in-tip-scale2");
		double[] at = boxCenter(context, "spawn");
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().scroll(3);
		context.waitTicks(3);
		if (Math.abs(box(context, "spawn", box -> box.scale) - 1.3f) > 0.01f) throw new AssertionError("Scrolling on the box didn't resize it");
		parkCursor(context);
		shot(context, "hud-box-sized-scale2");
		hover(context, labelStarting("Avg"), "Avg line");
		shot(context, "hud-line-tip-scale2");
	}

	private static void lineOrder(ClientGameTestContext context) {
		String first = box(context, "spawn", box -> box.lines.getFirst().value);
		double[] from = context.computeOnClient(mc -> center(mc, need(mc, sibling(labelStarting("Spawn:"), -1), "first grip")));
		double[] to = context.computeOnClient(mc -> center(mc, need(mc, labelStarting("Avg"), "second line")));
		context.getInput().setCursorPos(from[0], from[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(from[0], to[1] + 10);
		shot(context, "hud-line-dragged-scale2");
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		if (!first.equals(box(context, "spawn", box -> box.lines.get(1).value))) throw new AssertionError("Dragging a line didn't move it");
		click(context, first(Switch.class), "line switch");
		context.waitTicks(3);
		if (box(context, "spawn", box -> box.lines.getFirst().shown)) throw new AssertionError("The switch didn't hide the line");
		shot(context, "hud-line-hidden-scale2");
	}

	private static void colours(ClientGameTestContext context) {
		clickButton(context, "Colours");
		context.waitTicks(3);
		click(context, buttonAt("Bold", 1), "bold labels");
		context.waitTicks(3);
		if (!box(context, "spawn", box -> box.labelBold)) throw new AssertionError("Bold did nothing");
		click(context, child(child(child(sibling(up(label("Title"), 1), 1), 0), 0), 0), "title colour");
		context.waitTicks(3);
		if (!"0".equals(box(context, "spawn", box -> box.titleColor))) throw new AssertionError("The title colour did nothing");
		shot(context, "hud-colours-picked-scale2");
		escape(context);
	}

	private static void undoing(ClientGameTestContext context, String before) {
		context.waitTicks(20);
		String after = json(context);
		for (int i = 0; i < 40 && !json(context).equals(before); i++) {
			clickButton(context, "Undo");
			context.waitTicks(2);
		}
		if (!json(context).equals(before)) throw new AssertionError("Undo doesn't get back to the start");
		must(context, button("Delete box"), "Undo lost the picked box");
		escape(context);
		for (int i = 0; i < 40 && !json(context).equals(after); i++) {
			clickButton(context, "Redo");
			context.waitTicks(2);
		}
		if (!json(context).equals(after)) throw new AssertionError("Redo doesn't get back to the end");
	}

	private static void presets(ClientGameTestContext context) {
		int boxes = context.computeOnClient(mc -> Surveyor.HUD.layout().boxes.size());
		clickButton(context, "+ New box");
		context.waitTicks(3);
		hoverLabel(context, "Performance");
		shot(context, "hud-new-box-tip-scale2");
		clickLabel(context, "Performance");
		context.waitTicks(5);
		shot(context, "hud-preset-added-scale2");
		if (context.computeOnClient(mc -> Surveyor.HUD.layout().boxes.size()) != boxes + 1) throw new AssertionError("The preset wasn't added");
		clickButton(context, "Delete box");
		shot(context, "hud-delete-asked-scale2");
		if (context.computeOnClient(mc -> Surveyor.HUD.layout().boxes.size()) != boxes + 1) throw new AssertionError("Delete box didn't ask first");
		clickButton(context, "Really?");
		context.waitTicks(3);
		if (context.computeOnClient(mc -> Surveyor.HUD.layout().boxes.size()) != boxes) throw new AssertionError("Delete box did nothing");
	}

	private static void search(ClientGameTestContext context) {
		clickButton(context, "+ New box");
		context.waitTicks(3);
		clickLabel(context, "Empty box");
		context.waitTicks(5);
		shot(context, "hud-empty-box-scale2");
		context.getInput().typeChars("pity");
		context.waitTicks(5);
		shot(context, "hud-add-line-search-scale2");
		clickLabel(context, "Shaft pity");
		context.waitTicks(5);
		shot(context, "hud-add-line-added-scale2");
		if (context.computeOnClient(mc -> Surveyor.HUD.layout().boxes.getLast().lines.size()) != 1) throw new AssertionError("The value wasn't added");
		hoverLabel(context, "Shaft pity");
		shot(context, "hud-add-line-tip-scale2");
		escape(context);
		shot(context, "hud-own-box-scale2");
		escape(context);
	}

	private static void advanced(ClientGameTestContext context) {
		clickBox(context, "spawn");
		context.waitTicks(3);
		click(context, labelStarting("Eff"), "Efficiency line");
		context.waitTicks(3);
		click(context, button("Box"), "colour");
		shot(context, "hud-line-colour-menu-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		must(context, button("Remove line"), "Esc closed more than the colour menu");
		click(context, button("Advanced"), "Advanced");
		context.waitTicks(5);
		hover(context, labelStarting("{"), "value list row");
		shot(context, "hud-value-tip-scale2");
		click(context, first(TextBoxComponent.class), "value search");
		context.getInput().typeChars("coin");
		// a row of before the search was here, its tip may not show
		context.getInput().setCursorPos(1150, 800);
		shot(context, "hud-value-search-scale2");
		backspace(context, 4);
		context.waitTicks(3);
		click(context, button("+ Rule"), "+ Rule");
		shot(context, "hud-rule-added-scale2");
		click(context, button("Easy"), "Easy");
		context.waitTicks(3);
		escape(context);
		escape(context);
	}

	private static void drops(ClientGameTestContext context) {
		String[] at = context.computeOnClient(mc -> {
			for (HudLayout.Box box : Surveyor.HUD.layout().boxes) {
				for (int i = 0; i < box.lines.size(); i++) {
					if (box.lines.get(i).hudValue() == HudValue.DROPS) return new String[] {box.id, String.valueOf(i)};
				}
			}
			return null;
		});
		if (at == null) {
			skip("hud-drops-line (no drops line)");
			return;
		}
		clickBox(context, at[0]);
		context.waitTicks(3);
		click(context, sibling(up(label("Lines"), 1), 1 + Integer.parseInt(at[1])), "drops line");
		shot(context, "hud-drops-line-scale2");
		escape(context);
		escape(context);
	}

	private static void keys(ClientGameTestContext context) {
		clickBox(context, "spawn");
		context.waitTicks(3);
		double[] from = boxCenter(context, "spawn");
		for (int i = 0; i < 5; i++) context.getInput().pressKey(InputConstants.KEY_RIGHT);
		context.waitTicks(3);
		double[] to = boxCenter(context, "spawn");
		if (Math.abs(to[0] - from[0] - 10) > 0.1) throw new AssertionError("The arrow keys moved the box " + (to[0] - from[0]));
		dragFrom(context, to, new double[] {1500, 300});
		context.waitTicks(3);
		shot(context, "hud-box-dragged-scale2");
		double[] dropped = boxCenter(context, "spawn");
		if (Math.abs(dropped[0] - 1500) > 20) throw new AssertionError("Dragging moved the box to " + dropped[0]);
		int x = context.computeOnClient(mc -> need(mc, button("Delete box"), "Delete box").x());
		if (x > 480) throw new AssertionError("The panel stayed over the dropped box");
		escape(context);
	}

	private static void resetAll(ClientGameTestContext context) {
		clickButton(context, "Reset all");
		shot(context, "hud-reset-asked-scale2");
		clickLabel(context, "Edit HUD");
		context.waitTicks(3);
		must(context, button("Reset all"), "A click elsewhere didn't take Really? back");
		clickButton(context, "Reset all");
		clickButton(context, "Really?");
		context.waitTicks(5);
		shot(context, "hud-reset-scale2");
		String now = json(context);
		if (!now.contains("\"consumables\"")) throw new AssertionError("Reset all didn't bring back the default boxes");
	}

	private static void toast(ClientGameTestContext context) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSummary(s.summary().withPosition(SummarySettings.Position.MOVABLE))));
		openHudEditor(context);
		shot(context, "hud-boxes-toast-scale2");
		clickLabel(context, "Shaft toast");
		shot(context, "hud-toast-scale2");
		clickButton(context, "< Boxes");
		context.waitTicks(3);
		clickLabel(context, "Alerts");
		shot(context, "hud-alerts-scale2");
		clickButton(context, "< Boxes");
		context.waitTicks(3);
		clickLabel(context, "Entry title");
		shot(context, "hud-entry-title-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSummary(s.summary().withPosition(SummarySettings.Position.TOP_RIGHT))));
	}

	private static void dragFrom(ClientGameTestContext context, double[] from, double[] to) {
		context.getInput().setCursorPos(from[0], from[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos((from[0] + to[0]) / 2, (from[1] + to[1]) / 2);
		context.waitTicks(2);
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(2);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	private static Finder labelStarting(String text) {
		return label(text + "…");
	}

	private static Finder buttonAt(String text, int n) {
		return root -> {
			List<UIComponent> all = new ArrayList<>();
			allOf(root, ButtonComponent.class, all);
			List<UIComponent> named = all.stream().filter(b -> text.equals(buttonText((ButtonComponent) b))).toList();
			return named.size() > n ? named.get(n) : null;
		};
	}

	private static void escape(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
	}

	private static void must(ClientGameTestContext context, Finder finder, String wrong) {
		if (!has(context, finder)) throw new AssertionError(wrong);
	}

	private static <T> T box(ClientGameTestContext context, String id, Function<HudLayout.Box, T> of) {
		return context.computeOnClient(mc -> of.apply(Surveyor.HUD.layout().boxes.stream().filter(box -> id.equals(box.id)).findFirst()
				.orElseThrow(() -> new AssertionError("No box " + id))));
	}

	private static String json(ClientGameTestContext context) {
		return context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
	}

	private static void restore(ClientGameTestContext context, String json) {
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			Surveyor.HUD.setLayout(HudLayout.fromJson(json));
			Surveyor.HUD.save();
		});
		context.waitTicks(2);
	}
}
