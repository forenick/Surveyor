package dev.skysurveyor.gametest;

import java.lang.reflect.Field;

import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.screen.SettingsScreen;

public class ScreenShots implements FabricClientGameTest {
	// 1080p at scale 2, 3, 4 (nick's rule)
	private static final int[] SCALES = {2, 3, 4};
	// … = starts w/
	private static final String STARTING = "Starting values until…";

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1920, 1080);
		// item icons need a world
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			parkCursor(context);
			if (Boolean.getBoolean("skysurveyor.fresh")) {
				freshGuide(context);
				context.setScreen(() -> null);
				return;
			}
			// typed numbers, else no Reset all
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped("spawn", 92.0).withTyped("setup", 30.0))));
			for (int scale : SCALES) {
				setScale(context, scale);
				Surveyor.MONEY.refresh();
				context.setScreen(JournalScreen::new);
				context.waitTicks(20);
				context.takeScreenshot("journal-scale" + scale);

				clickButton(context, "Stats");
				context.waitTicks(10);
				context.takeScreenshot("stats-scale" + scale);

				clickButton(context, "Calculator (WIP)");
				context.waitTicks(10);
				context.takeScreenshot("guide-scale" + scale);
				hoverCell(context, "Peridot", 5);
				context.waitTicks(5);
				context.takeScreenshot("guide-cell-scale" + scale);
				hoverLabel(context, "All-time");
				context.waitTicks(5);
				context.takeScreenshot("guide-range-scale" + scale);
				hoverLabel(context, "Leaving is worth");
				context.waitTicks(5);
				context.takeScreenshot("guide-leaving-scale" + scale);
				hoverLabel(context, "Peridot");
				context.waitTicks(5);
				context.takeScreenshot("guide-gem-scale" + scale);
				// below the fold on 3 + 4
				if (scale == 2) {
					hoverLabel(context, "Gems per block");
					context.waitTicks(5);
					context.takeScreenshot("guide-number-scale" + scale);
					hoverLabel(context, "Mining Fiesta");
					context.waitTicks(5);
					context.takeScreenshot("guide-fiesta-scale" + scale);
				}
				// the explanation, closed by default
				clickLabel(context, "How it works");
				context.waitTicks(10);
				context.takeScreenshot("guide-help-scale" + scale);
				clickLabel(context, "How it works");
				context.waitTicks(5);
				// your numbers bar: view chips left, reset all right
				scrollTo(context, "Your numbers");
				context.takeScreenshot("guide-numbers-scale" + scale);
				// asks twice
				clickButton(context, "Reset all");
				context.waitTicks(5);
				context.takeScreenshot("guide-reset-scale" + scale);
				// efficiency per layout: closed, under the numbers once open. opening lets go of the reset
				clickLabel(context, "Per layout");
				context.waitTicks(10);
				scrollDown(context);
				context.takeScreenshot("guide-layouts-scale" + scale);
				hoverLabel(context, "Peridot 2");
				context.waitTicks(5);
				context.takeScreenshot("guide-layout-tip-scale" + scale);
				parkCursor(context);
				clickLabel(context, "Per layout");
				context.waitTicks(5);
				if (scale == 2) {
					clickLabel(context, "Past shafts");
					context.waitTicks(10);
					scrollDown(context);
					context.takeScreenshot("guide-past-scale" + scale);
					clickLabel(context, "Past shafts");
					context.waitTicks(5);
				}

				context.setScreen(() -> new SettingsScreen(null));
				context.waitTicks(10);
				context.takeScreenshot("settings-scale" + scale);
				// shaft guide choices sit at the end of journal
				if (scale == 2) {
					clickLabel(context, "Journal");
					context.waitTicks(10);
					hoverLabel(context, "Group by day");
					context.getInput().scroll(-60);
					context.waitTicks(10);
					parkCursor(context);
					context.waitTicks(5);
					context.takeScreenshot("settings-guide-scale" + scale);
				}

				context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
				context.waitTicks(10);
				context.takeScreenshot("hud-editor-scale" + scale);
			}
			context.setScreen(() -> null);
		}
	}

	// -Pfresh, no journal: the starting values line on top
	private static void freshGuide(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			clickButton(context, "Calculator (WIP)");
			context.waitTicks(20);
			context.takeScreenshot("guide-fresh-scale" + scale);
			hoverLabel(context, STARTING);
			context.waitTicks(5);
			context.takeScreenshot("guide-fresh-tip-scale" + scale);
			parkCursor(context);
		}
	}

	private static void setScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
	}

	// owo buttons arent screen children
	private static void clickButton(ClientGameTestContext context, String text) {
		double[] at = context.computeOnClient(mc -> {
			ButtonComponent button = find(root(mc), text);
			if (button == null) throw new AssertionError("No button " + text + " on " + mc.gui.screen());
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(button.x() + button.width() / 2.0) * scale, (button.y() + button.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	// chips are flows w/ a label
	private static void clickLabel(ClientGameTestContext context, String text) {
		hoverLabel(context, text);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	// down till the label sits in the upper half
	private static void scrollTo(ClientGameTestContext context, String text) {
		hoverLabel(context, "Mine from");
		context.getInput().scroll(60);
		context.waitTicks(5);
		for (int i = 0; i < 80; i++) {
			boolean there = context.computeOnClient(mc -> {
				LabelComponent label = findLabel(root(mc), text);
				if (label == null) throw new AssertionError("No label " + text + " on " + mc.gui.screen());
				return label.y() < mc.getWindow().getGuiScaledHeight() / 2;
			});
			if (there) break;
			context.getInput().scroll(-1);
			context.waitTicks(2);
		}
		context.waitTicks(8);
		parkCursor(context);
		context.waitTicks(5);
	}

	// guide to its bottom
	private static void scrollDown(ClientGameTestContext context) {
		hoverLabel(context, "Mine from");
		context.getInput().scroll(-60);
		context.waitTicks(10);
		parkCursor(context);
		context.waitTicks(5);
	}

	private static void hoverLabel(ClientGameTestContext context, String text) {
		double[] at = context.computeOnClient(mc -> {
			LabelComponent label = findLabel(root(mc), text);
			if (label == null) throw new AssertionError("No label " + text + " on " + mc.gui.screen());
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(label.x() + 4) * scale, (label.y() + label.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	// index = cell in the row, f.e. 2 lapis of a gem
	private static void hoverCell(ClientGameTestContext context, String rowLabel, int index) {
		double[] at = context.computeOnClient(mc -> {
			LabelComponent label = findLabel(root(mc), rowLabel);
			if (label == null) throw new AssertionError("No label " + rowLabel + " on " + mc.gui.screen());
			UIComponent row = label.parent().parent();
			UIComponent cell = ((ParentUIComponent) row).children().get(index);
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(cell.x() + cell.width() / 2.0) * scale, (cell.y() + cell.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	private static LabelComponent findLabel(UIComponent component, String text) {
		if (component instanceof LabelComponent label) {
			String shown = ChatFormatting.stripFormatting(label.text().getString());
			if (text.equals(shown) || text.endsWith("…") && shown.startsWith(text.substring(0, text.length() - 1))) return label;
		}
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				LabelComponent found = findLabel(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	// so nothing shows hovered
	private static void parkCursor(ClientGameTestContext context) {
		context.getInput().setCursorPos(0, 0);
	}

	private static UIComponent root(Minecraft mc) {
		try {
			Field field = BaseOwoScreen.class.getDeclaredField("uiAdapter");
			field.setAccessible(true);
			return ((OwoUIAdapter<?>) field.get(mc.gui.screen())).rootComponent;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Not an owo screen: " + mc.gui.screen(), e);
		}
	}

	private static ButtonComponent find(UIComponent component, String text) {
		if (component instanceof ButtonComponent button
				&& text.equals(ChatFormatting.stripFormatting(button.getMessage().getString()))) {
			return button;
		}
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				ButtonComponent found = find(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}
}
