package dev.skysurveyor.gametest;

import java.lang.reflect.Field;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.settings.SummarySettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class HudShots {
	static void perScale(ClientGameTestContext context, int scale) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-editor-scale" + scale);
		placeShots(context, "hud-editor", scale);
		clickButton(context, "?");
		context.waitTicks(5);
		context.takeScreenshot("hud-help-scale" + scale);
		double[] card = helpCard(context);
		if (card[4] > 0) {
			context.getInput().setCursorPos(card[0], card[1]);
			context.getInput().scroll(-60);
			context.waitTicks(5);
			parkCursor(context);
			context.waitTicks(3);
			context.takeScreenshot("hud-help-end-scale" + scale);
		}
		clickButton(context, "?");
		context.waitTicks(5);
		clickButton(context, "+ Preset");
		context.waitTicks(5);
		context.takeScreenshot("hud-preset-scale" + scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-edit-box-scale" + scale);
		click(context, sibling(up(label("Lines (…"), 1), 1), "first line");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-page-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		clickButton(context, "+ Add line");
		context.waitTicks(10);
		context.takeScreenshot("hud-add-line-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		abilityLineShot(context, scale);
		titleShots(context, scale);
	}

	private static void abilityLineShot(ClientGameTestContext context, int scale) {
		HudLayout.Line ability = new HudLayout.Line(HudValue.PICKAXE_ABILITY);
		ability.labelColor = "b";
		context.runOnClient(mc -> Surveyor.HUD.layout().boxes.getFirst().lines.add(ability));
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-ability-line-scale" + scale);
		context.runOnClient(mc -> Surveyor.HUD.layout().boxes.getFirst().lines.remove(ability));
		context.setScreen(() -> null);
		context.waitTicks(2);
	}

	private static void titleShots(ClientGameTestContext context, int scale) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		double[] from = boxCenter(context, HudLayout.ALERTS_ID);
		context.getInput().setCursorPos(from[0], from[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] to = {from[0] * 0.6, from[1] * 0.45};
		context.getInput().setCursorPos((from[0] + to[0]) / 2, (from[1] + to[1]) / 2);
		context.waitTicks(2);
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(2);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().scroll(-3);
		context.waitTicks(5);
		parkCursor(context);
		context.waitTicks(5);
		context.takeScreenshot("hud-titles-moved-scale" + scale);
		HudLayout.Box moved = context.computeOnClient(mc -> Surveyor.HUD.layout().alerts);
		if (moved == null || Math.abs(moved.scale - 0.7f) > 0.01f) throw new AssertionError("Alert spot not moved + sized: " + moved);
		if (context.computeOnClient(mc -> Surveyor.HUD.layout().entryTitle) != null) throw new AssertionError("Entry title moved too");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.ABILITY.showReady());
		context.waitTicks(10);
		context.takeScreenshot("alert-moved-scale" + scale);
		context.runOnClient(mc -> {
			Surveyor.HUD.layout().alerts = null;
			Surveyor.HUD.save();
		});
		context.waitTicks(2);
	}

	static void extras(ClientGameTestContext context) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		hover(context, button("+ New box"), "+ New box");
		shot(context, "hud-toolbar-tip-scale2");
		click(context, button("Reset all"), "Reset all");
		context.waitTicks(5);
		context.takeScreenshot("hud-reset-armed-scale2");
		clickLabel(context, "Edit HUD");
		context.waitTicks(5);

		clickButton(context, "+ Preset");
		context.waitTicks(5);
		hover(context, label("Spawn"), "Spawn preset");
		shot(context, "hud-preset-tip-scale2");
		click(context, label("Performance"), "Performance preset");
		context.waitTicks(10);
		context.takeScreenshot("hud-preset-added-scale2");
		clickLabel(context, "HUD");
		context.waitTicks(5);

		clickBox(context, "spawn");
		context.waitTicks(10);
		Finder linesHead = up(label("Lines (…"), 1);
		Finder firstLine = sibling(linesHead, 1);
		hover(context, child(firstLine, 2), "line text");
		shot(context, "hud-line-tip-scale2");
		Finder tag = r -> child(sibling(linesHead, 2), 3).find(r) instanceof LabelComponent label
				&& !"›".equals(ChatFormatting.stripFormatting(label.text().getString())) ? label : null;
		maybeHover(context, tag, "hud-period-tip-scale2");
		hover(context, label("Elsewhere"), "Elsewhere check");
		shot(context, "hud-showin-tip-scale2");
		click(context, sibling(label("Labels"), 1), "labels colour");
		context.waitTicks(5);
		context.takeScreenshot("hud-color-menu-scale2");
		hover(context, child(child(child(lastRootChild(), -1), -1), 3), "colour swatch");
		shot(context, "hud-color-swatch-tip-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		click(context, first(TextBoxComponent.class), "title field");
		context.getInput().pressKey(InputConstants.KEY_END);
		context.getInput().typeChars(" test");
		context.waitTicks(10);
		context.takeScreenshot("hud-title-edit-scale2");
		click(context, child(child(up(linesHead, 1), -1), 0), "Delete box");
		context.waitTicks(5);
		context.takeScreenshot("hud-delete-armed-scale2");
		click(context, label("Lines (…"), "Lines heading");
		context.waitTicks(5);

		click(context, firstLine, "first line");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-page-scale2");
		hover(context, sibling(up(label("Mode"), 1), -1), "line preview");
		shot(context, "hud-line-preview-tip-scale2");
		if (has(context, label("Period"))) {
			hover(context, child(sibling(label("Period"), 1), 0), "period choice");
			shot(context, "hud-line-period-choice-tip-scale2");
		} else {
			skip("hud-line-period-choice-tip (no Period row)");
		}
		click(context, sibling(label("Colour"), 1), "line colour");
		context.waitTicks(5);
		context.takeScreenshot("hud-line-color-menu-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		click(context, button("Advanced"), "Advanced");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-advanced-scale2");
		hover(context, label("{…"), "value list row");
		shot(context, "hud-value-tip-scale2");
		click(context, first(TextBoxComponent.class), "value search");
		context.getInput().typeChars("coin");
		context.waitTicks(10);
		context.takeScreenshot("hud-value-search-scale2");
		backspace(context, 4);
		context.waitTicks(5);
		hover(context, label("Colour rules"), "rules heading");
		shot(context, "hud-rules-tip-scale2");
		click(context, button("+ Rule"), "+ Rule");
		context.waitTicks(10);
		context.takeScreenshot("hud-rule-added-scale2");
		click(context, button("Values"), "Values");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-advanced-nolist-scale2");
		click(context, button("Values"), "Values");
		context.waitTicks(5);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-box-after-advanced-scale2");

		clickButton(context, "?");
		context.waitTicks(5);
		context.takeScreenshot("hud-help-box-scale2");
		clickButton(context, "?");
		context.waitTicks(5);

		clickButton(context, "+ New box");
		context.waitTicks(10);
		context.takeScreenshot("hud-new-box-scale2");
		hover(context, sibling(up(label("Pick a value…"), 1), 2), "first value");
		shot(context, "hud-add-line-tip-scale2");
		scrollIn(context, label("Pick a value…"), -10);
		context.takeScreenshot("hud-add-line-scrolled-scale2");
		scrollIn(context, label("Pick a value…"), -300);
		context.takeScreenshot("hud-add-line-bottom-scale2");
		parkCursor(context);
		context.getInput().typeChars("pity");
		context.waitTicks(5);
		context.takeScreenshot("hud-add-line-search-scale2");
		click(context, label("Shaft pity"), "Shaft pity");
		context.waitTicks(10);
		context.takeScreenshot("hud-add-line-added-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-new-box-empty-scale2");
		hover(context, sibling(button("+ New box"), -2), "undo");
		shot(context, "hud-undo-tip-scale2");
		hover(context, sibling(button("+ New box"), -1), "redo");
		shot(context, "hud-redo-tip-scale2");

		String[] drops = context.computeOnClient(mc -> {
			for (HudLayout.Box box : Surveyor.HUD.layout().boxes) {
				for (int i = 0; i < box.lines.size(); i++) {
					if (box.lines.get(i).hudValue() == HudValue.DROPS) return new String[]{box.id, String.valueOf(i)};
				}
			}
			return null;
		});
		if (drops != null) {
			clickLabel(context, "HUD");
			context.waitTicks(5);
			clickBox(context, drops[0]);
			context.waitTicks(10);
			click(context, sibling(up(label("Lines (…"), 1), 1 + Integer.parseInt(drops[1])), "drops line");
			context.waitTicks(10);
			context.takeScreenshot("hud-drops-page-scale2");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(10);
		} else {
			skip("hud-drops-page (no drops line)");
		}

		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSummary(s.summary().withPosition(SummarySettings.Position.MOVABLE))));
		clickLabel(context, "HUD");
		context.waitTicks(10);
		context.takeScreenshot("hud-editor-toast-scale2");
		clickBox(context, HudLayout.TOAST_ID);
		context.waitTicks(10);
		context.takeScreenshot("hud-toast-page-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSummary(s.summary().withPosition(SummarySettings.Position.TOP_RIGHT))));
		context.waitTicks(5);
	}

	private static double[] helpCard(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			try {
				Field helpField = EditHudScreen.class.getDeclaredField("help");
				helpField.setAccessible(true);
				Object help = helpField.get(mc.gui.screen());
				int x = intField(help, "x");
				int y = intField(help, "y");
				int w = intField(help, "w");
				int h = intField(help, "h");
				int full = intField(help, "height");
				int scale = mc.getWindow().getGuiScale();
				return new double[]{(x + w / 2.0) * scale, (y + h / 2.0) * scale, w, h, Math.max(0, full - h)};
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("No help card on " + mc.gui.screen(), e);
			}
		});
	}

	private static int intField(Object of, String name) throws ReflectiveOperationException {
		Field field = of.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field.getInt(of);
	}
}
