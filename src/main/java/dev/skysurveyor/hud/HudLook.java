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

	int[] room(Box box);

	void paint(GuiGraphicsExtractor graphics, List<Drawn> boxes, Drawn only, boolean moving);

	default int version() {
		return 0;
	}
}
