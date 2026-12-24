package dev.skysurveyor.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import dev.skysurveyor.hud.HudLayout.Box;

abstract class EditorPage {
	final EditorPanel panel;

	EditorPage(EditorPanel panel) {
		this.panel = panel;
	}

	abstract void build();

	void refresh() {
	}

	void draw(GuiGraphicsExtractor graphics, int mouseY) {
	}

	// the box this page names under the mouse, it gets an outline on the screen
	Box pointed(double x, double y) {
		return null;
	}

	boolean grab(double x, double y) {
		return false;
	}

	boolean dragging() {
		return false;
	}

	void drag(double y) {
	}

	void drop() {
	}
}
