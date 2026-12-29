package dev.skysurveyor.hud;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import dev.skysurveyor.hud.HudLayout.Box;

public interface HudLook {
	HudLook NONE = new HudLook() {
		public int[] room(Box box) {
			return null;
		}

		public void paint(GuiGraphicsExtractor graphics, List<Drawn> boxes, Drawn only, boolean moving) {
		}
	};

	record Drawn(Box box, HudRenderer.Bounds bounds, int width, int height) {
	}

	// left, top, right and bottom past the padding, null = the box keeps its own background
	int[] room(Box box);

	// boxes = all that show, only = draw just that one (editor), null = draw them all
	void paint(GuiGraphicsExtractor graphics, List<Drawn> boxes, Drawn only, boolean moving);

	// the fill of a box with a dark background
	default int dark() {
		return 0x80000000;
	}

	default int version() {
		return 0;
	}
}
