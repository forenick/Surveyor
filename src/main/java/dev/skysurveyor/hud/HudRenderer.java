package dev.skysurveyor.hud;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.hud.HudLayout.Box;

public final class HudRenderer {
	static final int PADDING = 3;
	private static final int LINE_GAP = 1;
	private static final int HINT_GAP = 2;
	private static final int DARK = 0x80000000;
	private static final Identifier FRAME_BACKGROUND = Identifier.withDefaultNamespace("tooltip/background");
	private static final Identifier FRAME_BORDER = Identifier.withDefaultNamespace("tooltip/frame");
	// vanilla tooltip sprites overhang the text by 12px
	private static final int FRAME_OVERHANG = 12;
	// sprite shows 1px past the padding. in bounds, so snap + margin use it
	static final int FRAME_RIM = 1;
	private static final String HINT = "§7(/sv hud)";

	public record Bounds(int x, int y, int width, int height) {
		public boolean contains(double px, double py) {
			return px >= x && px < x + width && py >= y && py < y + height;
		}

		public long overlapArea(Bounds o) {
			long w = Math.min(x + width, o.x + o.width) - Math.max(x, o.x);
			long h = Math.min(y + height, o.y + o.height) - Math.max(y, o.y);
			return w <= 0 || h <= 0 ? 0 : w * h;
		}

		public Bounds grown(int by) {
			return new Bounds(x - by, y - by, width + 2 * by, height + 2 * by);
		}
	}

	private HudRenderer() {
	}

	public static Bounds bounds(Font font, Box box, List<HudRow> rows, int screenWidth, int screenHeight) {
		float hintScale = hintScale(box);
		int rim = rim(box);
		int width = Math.round((innerWidth(font, rows, hintWidth(font, box, hintScale)) + 2 * rim) * box.scale);
		int height = Math.round((innerHeight(font, rows) + hintHeight(font, box, hintScale) + 2 * rim) * box.scale);
		return new Bounds(box.anchorX.start(box.offsetX, width, screenWidth),
				box.anchorY.start(box.offsetY, height, screenHeight), width, height);
	}

	public static void draw(GuiGraphicsExtractor graphics, Font font, Box box, List<HudRow> rows, Bounds bounds) {
		float hintScale = hintScale(box);
		int hintWidth = hintWidth(font, box, hintScale);
		int width = innerWidth(font, rows, hintWidth);
		int height = innerHeight(font, rows) + hintHeight(font, box, hintScale);
		graphics.pose().pushMatrix();
		graphics.pose().translate(bounds.x(), bounds.y());
		graphics.pose().scale(box.scale, box.scale);
		graphics.pose().translate(rim(box), rim(box));
		switch (box.background) {
			case DARK -> graphics.fill(0, 0, width, height, DARK);
			case FRAME -> drawFrame(graphics, width, height, -1);
			case NONE -> {
			}
		}
		int textWidth = width - 2 * PADDING;
		int y = PADDING;
		for (int i = 0; i < rows.size(); i++) {
			HudRow row = rows.get(i);
			if (row.rule()) {
				graphics.fill(PADDING, y + HudRow.RULE_ABOVE, PADDING + textWidth, y + HudRow.RULE_ABOVE + 1, HudRow.RULE);
				y += HudRow.RULE_HEIGHT;
			}
			if (row.columns()) {
				drawColumns(graphics, font, row, y, textWidth);
			} else if (row.text() != null) {
				int lineWidth = font.width(row.text());
				int x = PADDING + switch (box.align) {
					case LEFT -> 0;
					case CENTER -> (textWidth - lineWidth) / 2;
					case RIGHT -> textWidth - lineWidth;
				};
				drawLine(graphics, font, row.text(), x, y);
			}
			if (row.graph() != null) {
				drawGraph(graphics, row.graph(), box.align, PADDING, y + (row.text() == null ? 0 : font.lineHeight) + HudGraph.ABOVE, textWidth);
			}
			y += row.height(font.lineHeight) - (row.rule() ? HudRow.RULE_HEIGHT : 0);
			if (i < rows.size() - 1) y += row.gapBelow(LINE_GAP);
		}
		if (hintWidth > 0) {
			float x = PADDING + switch (box.align) {
				case LEFT -> 0;
				case CENTER -> (textWidth - hintWidth) / 2f;
				case RIGHT -> textWidth - hintWidth;
			};
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y + HINT_GAP);
			graphics.pose().scale(hintScale, hintScale);
			graphics.text(font, HINT, 0, 0, 0xFFFFFFFF, true);
			graphics.pose().popMatrix();
		}
		graphics.pose().popMatrix();
	}

	// bar 1px over + under the text, so neighbours touch. text centred in it
	private static void drawColumns(GuiGraphicsExtractor graphics, Font font, HudRow row, int y, int textWidth) {
		if (row.bar() != null) {
			int filled = (int) Math.round(Math.clamp(row.bar(), 0, 1) * textWidth);
			if (filled > 0) graphics.fill(PADDING, y - 1, PADDING + filled, y + font.lineHeight, HudRow.BAR);
		}
		if (row.text() != null) drawLine(graphics, font, row.text(), PADDING + row.indent(), y);
		if (!row.right().isEmpty()) drawLine(graphics, font, row.right(), PADDING + textWidth - font.width(row.right()), y);
	}

	private static void drawGraph(GuiGraphicsExtractor graphics, HudGraph graph, HudLayout.Align align, int x, int y, int width) {
		switch (graph) {
			case HudGraph.Bar bar -> {
				int filled = bar.filled(width);
				graphics.fill(x, y, x + width, y + bar.height(), HudGraph.Bar.TRACK);
				if (filled > 0) graphics.fill(x, y, x + filled, y + bar.height(), bar.argb());
			}
			case HudGraph.Chart chart -> {
				int w = chart.width();
				int left = x + switch (align) {
					case LEFT -> 0;
					case CENTER -> (width - w) / 2;
					case RIGHT -> width - w;
				};
				int bottom = y + chart.height();
				for (int i = 0; i < chart.columns().size(); i++) {
					int cx = left + i * (HudGraph.Chart.COLUMN + HudGraph.Chart.GAP);
					graphics.fill(cx, bottom - chart.columnHeight(i), cx + HudGraph.Chart.COLUMN, bottom, chart.columns().get(i).argb());
				}
				Integer lineY = chart.lineY();
				if (lineY == null) return;
				for (int dx = 0; dx < w; dx += 2 * HudGraph.Chart.DASH) {
					graphics.fill(left + dx, y + lineY, left + Math.min(dx + HudGraph.Chart.DASH, w), y + lineY + 1, HudGraph.Chart.LINE);
				}
			}
		}
	}

	private static int rim(Box box) {
		return box.background == HudLayout.Background.FRAME ? FRAME_RIM : 0;
	}

	// not via TooltipRenderUtil, iconographic recolours that w/ the last hovered item
	static void drawFrame(GuiGraphicsExtractor graphics, int width, int height, int color) {
		int x = PADDING - FRAME_OVERHANG;
		int w = width - 2 * PADDING + 2 * FRAME_OVERHANG;
		int h = height - 2 * PADDING + 2 * FRAME_OVERHANG;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FRAME_BACKGROUND, x, x, w, h, color);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FRAME_BORDER, x, x, w, h, color);
	}

	private static void drawLine(GuiGraphicsExtractor graphics, Font font, String line, int x, int y) {
		if (!line.contains(HudBoxText.HIDE_START)) {
			graphics.text(font, line, x, y, 0xFFFFFFFF, true);
			return;
		}
		List<String> pieces = HudBoxText.pieces(line);
		for (int i = 0; i < pieces.size(); i++) {
			if (i % 2 == 0) graphics.text(font, pieces.get(i), x, y, 0xFFFFFFFF, true);
			x += font.width(pieces.get(i));
		}
	}

	// ~0.6x, rounded so font pixels stay whole screen pixels
	private static float hintScale(Box box) {
		if (!box.hint()) return 0;
		float pixels = Minecraft.getInstance().getWindow().getGuiScale() * box.scale;
		if (pixels <= 0) return 0.5f;
		return Math.max(1, Math.round(pixels * 0.6f)) / pixels;
	}

	private static int hintWidth(Font font, Box box, float scale) {
		return box.hint() ? (int) Math.ceil(font.width(HINT) * scale) : 0;
	}

	// below the last line, font height w/o the gap under it
	private static int hintHeight(Font font, Box box, float scale) {
		return box.hint() ? HINT_GAP + (int) Math.ceil((font.lineHeight - 1) * scale) : 0;
	}

	private static int innerWidth(Font font, List<HudRow> rows, int hintWidth) {
		int width = Math.max(HudRow.minWidth(rows), hintWidth);
		for (HudRow row : rows) {
			int text = row.text() == null ? 0 : row.indent() + font.width(row.text());
			if (row.columns() && !row.right().isEmpty()) text += HudRow.COLUMN_GAP + font.width(row.right());
			width = Math.max(width, text);
		}
		return width + 2 * PADDING;
	}

	private static int innerHeight(Font font, List<HudRow> rows) {
		return HudRow.height(rows, font.lineHeight, LINE_GAP) + 2 * PADDING;
	}
}
