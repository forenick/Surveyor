package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.money.CoinBreakdown;

final class TooltipLines {
	private static final Identifier SHIFT_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/shift_icon.png");
	private static final int ICON = 8;
	private static final int ICON_GAP = 3;
	private static final int PAIR_GAP = 10;

	private TooltipLines() {
	}

	static List<ClientTooltipComponent> of(List<String> lines) {
		List<ClientTooltipComponent> components = new ArrayList<>();
		for (String line : lines) {
			if (line.isEmpty()) components.add(new Gap());
			else if (line.equals(CoinBreakdown.SHIFT_HINT) || line.equals(CoinBreakdown.MORE_HINT)) components.add(new IconLine(SHIFT_ICON, line));
			else components.add(ClientTooltipComponent.create(Component.literal(line).getVisualOrderText()));
		}
		return components;
	}

	// the right part ends where the widest line of the tooltip ends
	static ClientTooltipComponent pair(String left, String right) {
		return new Pair(Component.literal(left), Component.literal(right));
	}

	private record Pair(Component left, Component right) implements ClientTooltipComponent {
		@Override
		public int getHeight(Font font) {
			return CoinBreakdown.LINE_HEIGHT;
		}

		@Override
		public int getWidth(Font font) {
			return font.width(left) + PAIR_GAP + font.width(right);
		}

		@Override
		public void extractText(GuiGraphicsExtractor graphics, Font font, int x, int y) {
			graphics.text(font, left, x, y, 0xFFFFFFFF, true);
		}

		// only this one is told how wide the tooltip is
		@Override
		public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
			graphics.text(font, right, x + width - font.width(right), y, 0xFFFFFFFF, true);
		}
	}

	private record Gap() implements ClientTooltipComponent {
		@Override
		public int getHeight(Font font) {
			return CoinBreakdown.GAP_HEIGHT;
		}

		@Override
		public int getWidth(Font font) {
			return 0;
		}
	}

	private record IconLine(Identifier icon, String text) implements ClientTooltipComponent {
		@Override
		public int getHeight(Font font) {
			return CoinBreakdown.LINE_HEIGHT;
		}

		@Override
		public int getWidth(Font font) {
			return ICON + ICON_GAP + font.width(text);
		}

		@Override
		public void extractText(GuiGraphicsExtractor graphics, Font font, int x, int y) {
			graphics.text(font, Component.literal(text), x + ICON + ICON_GAP, y, 0xFFFFFFFF, true);
		}

		@Override
		public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, icon, x, y, 0, 0, ICON, ICON, ICON, ICON);
		}
	}
}
