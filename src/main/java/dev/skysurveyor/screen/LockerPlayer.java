package dev.skysurveyor.screen;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.wear.Outfit;

// you with what you try on. drag turns, the wheel zooms
final class LockerPlayer extends BaseUIComponent {
	private static final float FRONT = 22;
	private static final float BEHIND = 205;
	private static final float TURN = 0.7f;
	private static final double ZOOM_STEP = 1.12;
	private static final double NEAREST = 2;
	private static final double FARTHEST = 0.7;
	// the tallest hat and the widest wings fit, so the player stays the same size whatever they wear
	private static final float TALL = 52;
	private static final float WIDE = 50;
	private static final float UNDER = 4;
	private static final float MIDDLE = 18;
	private static final int TAG_ROOM = 25;
	private static final int OVER_HEAD = 13;
	private static final int LINE = 12;

	// stays when the page is built again
	static final class View {
		private float yaw = FRONT;
		private double zoom = 1;

		void turnTo(boolean back) {
			yaw = back ? BEHIND : FRONT;
		}

		void drag(double by) {
			yaw += (float) by * TURN;
		}
	}

	private final View view;
	private final Outfit outfit;
	private final Look look;
	private final Component name;
	private final Font font;
	private final int tag;

	LockerPlayer(View view, Outfit outfit, Look look, Component name, Font font, int tag) {
		this.view = view;
		this.outfit = outfit;
		this.look = look;
		this.name = name;
		this.font = font;
		this.tag = tag;
		sizing(Sizing.fill(100), Sizing.expand());
		cursorStyle(CursorStyle.MOVE);
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		float fits = Math.min((height - TAG_ROOM * tag) / TALL, width / WIDE);
		float pixel = (float) (fits * view.zoom);
		float feet = height - (UNDER + MIDDLE) * fits + MIDDLE * pixel;
		if (!Surveyor.WEAR.preview(graphics, outfit, x, y, width, height, view.yaw, pixel, feet)) {
			String text = "§7Join a world to see it on you";
			graphics.text(font, text, x + (width - font.width(text)) / 2, y + height / 2, 0xFFFFFFFF, true);
			return;
		}
		int highest = (LINE + look.plate().above()) * tag + 2;
		int line = Math.max(highest, Math.round(feet - Surveyor.WEAR.top(outfit) * pixel) - OVER_HEAD * tag);
		LockerPaint.tag(graphics, font, name, look, x + width / 2, y + line, tag);
	}

	@Override
	public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
		view.zoom = Math.clamp(view.zoom * Math.pow(ZOOM_STEP, amount), FARTHEST, NEAREST);
		return true;
	}
}
