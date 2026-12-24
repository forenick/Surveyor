package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import org.joml.Vector2i;

import dev.skysurveyor.review.Line;
import dev.skysurveyor.review.ReviewText;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.util.McCompat;

import static dev.skysurveyor.screen.ScreenParts.label;

// a session against the player's usual one: the difference, and how much of it was luck, play or neither
final class ReviewBlock {
	private static final int INDENT = 8;
	private static final int TEXT_GAP = 4;
	// a heading's line is this long at least, else the short heading
	private static final int HEADING_LINE = 20;

	private final PageHost host;
	private final Font font = Minecraft.getInstance().font;
	private boolean explained;

	ReviewBlock(PageHost host) {
		this.host = host;
	}

	static FlowLayout notEnough(NotEnough missing) {
		return Parts.part(Parts.section(ReviewText.NOT_ENOUGH_TITLE), ScreenParts.wrapped("§7" + ReviewText.notEnough(missing)));
	}

	FlowLayout reviewed(Metrics look, Reviewed review, boolean todaysPrices, int width) {
		ReviewText text = ReviewText.of(review);
		Info.Icon info = Info.icon(explained, () -> {
			explained = !explained;
			host.rebuild(true);
		});
		boolean brief = font.width(text.heading(false)) + HEADING_LINE + Info.SIZE > width;
		FlowLayout part = Parts.part(Parts.section(text.heading(brief), info.holder));
		if (explained) {
			LabelComponent usual = ScreenParts.wrapped("§7" + ReviewText.usual(review, todaysPrices));
			usual.margins(Insets.bottom(TEXT_GAP));
			part.child(usual);
		}
		for (ReviewText.Part kind : text.parts()) {
			part.child(kindRow(look, kind));
			for (ReviewText.Reason reason : text.reasons(kind.kind())) part.child(reasonRow(look, reason, width));
		}
		return part;
	}

	private static FlowLayout kindRow(Metrics look, ReviewText.Part kind) {
		String amount = amount(kind);
		FlowLayout row = new KindRow(look.line());
		List<ClientTooltipComponent> tip = new ArrayList<>();
		tip.add(TooltipLines.pair("§f" + kind.name(), amount));
		for (ReviewText.Row line : kind.rows()) tip.add(TooltipLines.pair("§7" + line.name(), ReviewText.coloured(line.amount())));
		row.tooltip(tip);
		return row.child(Parts.value(look, label("§f" + kind.name()), amount));
	}

	private static final class KindRow extends HoverFlow {
		KindRow(int height) {
			super(Sizing.fill(100), Sizing.fixed(height), ROW);
			cursorStyle(CursorStyle.NONE);
		}

		// beside the block, so the rows it adds up to stay readable
		@Override
		public void drawTooltip(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			if (!shouldDrawTooltip(mouseX, mouseY)) return;
			McCompat.tooltip(graphics, Minecraft.getInstance().font, tooltip(), mouseX, mouseY, (screenW, screenH, atX, atY, w, h) -> {
				int left = x - 2 * ScreenParts.TIP_MARGIN - w;
				return new Vector2i(left >= ScreenParts.TIP_MARGIN ? left : ScreenParts.clamp(x + width + 2 * ScreenParts.TIP_MARGIN, w, screenW),
						ScreenParts.clamp(y, h, screenH));
			});
		}
	}

	private static String amount(ReviewText.Part kind) {
		return kind.kind() == Line.Kind.UNEXPLAINED ? "§f" + ReviewText.amount(kind.amount()) : ReviewText.coloured(kind.amount());
	}

	private FlowLayout reasonRow(Metrics look, ReviewText.Reason reason, int width) {
		String amount = ReviewText.coloured(reason.amount());
		int room = width - INDENT - TEXT_GAP - font.width(amount);
		UIComponent name = label("§7" + ScreenParts.clip(font, reason.name(), room));
		name.margins(Insets.left(INDENT));
		return Parts.value(look, name, amount);
	}
}
