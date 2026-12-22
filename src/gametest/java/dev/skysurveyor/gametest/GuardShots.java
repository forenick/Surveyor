package dev.skysurveyor.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.screen.OwoScreen;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.gametest.ShotKit.*;

final class GuardShots {
	private enum Step { BUILD, REFILL, TICK, DRAW, KEY, CLICK, RELEASE, SCROLL }

	static void run(ClientGameTestContext context) {
		for (Step step : Step.values()) {
			long before = Guard.errorCount();
			context.setScreen(() -> new BrokenScreen(step));
			context.waitTicks(2);
			switch (step) {
				case REFILL -> setScale(context, 3);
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
	}

	private static final class BrokenScreen extends OwoScreen {
		private final Step step;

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
		}

		@Override
		protected void refill(boolean resized) {
			at(Step.REFILL);
		}

		@Override
		protected void onTick() {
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
