package dev.skysurveyor.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Size;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.report.LiveReport;
import dev.skysurveyor.screen.EntryTitleScreen;
import dev.skysurveyor.screen.OwoScreen;
import dev.skysurveyor.screen.PortalScreen;
import dev.skysurveyor.screen.ReportScreen;
import dev.skysurveyor.screen.SettingsScreen;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.gametest.ShotKit.*;

final class GuardShots {
	private enum Step { BUILD, RESIZE, REFILL, TICK, DRAW, KEY, CLICK, RELEASE, SCROLL }

	static void run(ClientGameTestContext context) {
		for (Step step : Step.values()) {
			long before = Guard.errorCount();
			context.setScreen(() -> new BrokenScreen(step));
			context.waitTicks(2);
			switch (step) {
				case RESIZE, REFILL -> setScale(context, 3);
				case KEY -> context.getInput().pressKey(InputConstants.KEY_A);
				case CLICK, RELEASE -> context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
				case SCROLL -> context.getInput().scroll(1);
				default -> { }
			}
			context.waitTicks(5);
			if (context.computeOnClient(mc -> mc.gui.screen() != null)) throw new AssertionError("The screen stayed open after an error in " + step);
			if (step != Step.BUILD && Guard.errorCount() != before + 1) throw new AssertionError("Not one error for " + step);
			setScale(context, 2);
		}
		typedAndClosed(context);
		failedSave(context);
	}

	private static void typedAndClosed(ClientGameTestContext context) {
		Settings before = Surveyor.SETTINGS.get();
		context.setScreen(() -> new EntryTitleScreen(null));
		context.waitTicks(5);
		typeAndClose(context, first(TextBoxComponent.class), "late title");
		if (!Surveyor.SETTINGS.get().entryTitle().template().title().equals("late title")) throw new AssertionError("The entry title lost its last edit");
		context.setScreen(() -> new PortalScreen(null));
		context.waitTicks(5);
		typeAndClose(context, first(TextBoxComponent.class), "late label");
		if (!Surveyor.SETTINGS.get().portal().labelText().equals("late label")) throw new AssertionError("The portal label lost its last edit");
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Coins");
		context.waitTicks(10);
		String tax = String.valueOf(before.money().bazaarTax());
		typeAndClose(context, r -> boxWith(r, tax), "3");
		if (Surveyor.SETTINGS.get().money().bazaarTax() != 3) throw new AssertionError("The Bazaar tax lost its last edit");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> before));
	}

	// both in one go, a tick in between would read the field
	private static void typeAndClose(ClientGameTestContext context, Finder field, String text) {
		context.runOnClient(mc -> {
			((TextBoxComponent) need(mc, field, "text field")).setValue(text);
			mc.gui.setScreen(null);
		});
	}

	private static TextBoxComponent boxWith(UIComponent component, String text) {
		if (component instanceof TextBoxComponent box && box.getValue().equals(text)) return box;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				TextBoxComponent found = boxWith(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static void failedSave(ClientGameTestContext context) {
		Path reports = context.computeOnClient(mc -> LiveReport.folder(mc.gameDirectory.toPath()));
		Path away = reports.resolveSibling("reports-away");
		try {
			if (Files.exists(reports)) Files.move(reports, away);
			Files.writeString(reports, "a file where the folder goes");
			context.setScreen(() -> new ReportScreen(null));
			context.waitTicks(40);
			clickButton(context, "Save report");
			context.waitTicks(20);
			shown(context, label("Could not make the report, the log says why."), "failed save");
			context.setScreen(() -> null);
			Files.delete(reports);
			if (Files.exists(away)) Files.move(away, reports);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static final class BrokenScreen extends OwoScreen {
		private final Step step;
		private boolean built;

		private BrokenScreen(Step step) {
			super(Component.literal("Broken"));
			this.step = step;
		}

		private void at(Step now) {
			if (step == now) throw new IllegalStateException("test " + now);
		}

		@Override
		protected void build(FlowLayout root) {
			at(Step.BUILD);
			root.child(new BoxComponent(Sizing.fixed(10), Sizing.fixed(10)) {
				@Override
				public void inflate(Size space) {
					if (built) at(Step.RESIZE);
					super.inflate(space);
				}
			});
		}

		@Override
		protected void refill(boolean resized) {
			at(Step.REFILL);
		}

		@Override
		protected void onTick() {
			built = true;
			at(Step.TICK);
		}

		@Override
		protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
			super.onDraw(graphics, mouseX, mouseY, delta);
			at(Step.DRAW);
		}

		@Override
		protected boolean onKey(KeyEvent key) {
			at(Step.KEY);
			return super.onKey(key);
		}

		@Override
		protected boolean onClick(MouseButtonEvent click, boolean doubled) {
			at(Step.CLICK);
			return super.onClick(click, doubled);
		}

		@Override
		protected boolean onRelease(MouseButtonEvent release) {
			at(Step.RELEASE);
			return super.onRelease(release);
		}

		@Override
		protected boolean onScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
			at(Step.SCROLL);
			return super.onScroll(mouseX, mouseY, scrollX, scrollY);
		}
	}
}
