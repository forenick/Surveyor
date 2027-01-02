package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;

import dev.skysurveyor.sell.SellAdvice;
import dev.skysurveyor.util.McCompat;

// the game's tooltip with a second column on the right, for the panels beside Hypixel's menus
final class PanelTip {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GAP = 12;

	private PanelTip() {
	}

	static void draw(GuiGraphicsExtractor g, List<SellAdvice.Tip> lines, int mouseX, int mouseY) {
		Font font = Minecraft.getInstance().font;
		int labels = 0;
		int values = 0;
		for (SellAdvice.Tip line : lines) {
			if (line.right() == null) continue;
			labels = Math.max(labels, font.width(line.left()));
			values = Math.max(values, font.width(line.right()));
		}
		int columns = labels + values + GAP;
		List<ClientTooltipComponent> parts = new ArrayList<>();
		for (SellAdvice.Tip line : lines) parts.add(new Line(line, columns));
		g.nextStratum();
		McCompat.tooltip(g, font, parts, mouseX, mouseY, DefaultTooltipPositioner.INSTANCE);
	}

	private record Line(SellAdvice.Tip tip, int columns) implements ClientTooltipComponent {
		@Override
		public int getHeight(Font font) {
			return tip.gap() ? 4 : 10;
		}

		@Override
		public int getWidth(Font font) {
			return tip.right() == null ? font.width(tip.left()) : columns;
		}

		@Override
		public void extractText(GuiGraphicsExtractor g, Font font, int x, int y) {
			if (tip.gap()) return;
			g.text(font, tip.left(), x, y, WHITE, true);
			if (tip.right() != null) g.text(font, tip.right(), x + columns - font.width(tip.right()), y, WHITE, true);
		}
	}
}
