package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class PageBar {
	static final String LIST = "List";
	static final String RANGE = "Range";
	static final String UPDATE = "Update";
	static final String HELP = "?";
	static final String HELP_TIP = "How it works";
	static final int GAP = 3;
	static final int BUTTON_PAD = 12;
	static final int SQUARE = 16;
	private static final int WORD_GAP = 2;
	private static final int CARD_PAD = 5;
	private static final Insets PADDING = Insets.of(3, 3, 5, 3);

	private final Font font;
	private final int width;
	private final List<UIComponent> left = new ArrayList<>();
	private final List<UIComponent> right = new ArrayList<>();
	private String word;
	private List<String> wordTip;

	PageBar(Font font, int width) {
		this.font = font;
		this.width = width;
	}

	PageBar word(String text, List<String> tip) {
		word = text;
		wordTip = tip;
		return this;
	}

	PageBar left(UIComponent part) {
		left.add(part);
		return this;
	}

	PageBar right(UIComponent part) {
		right.add(part);
		return this;
	}

	void ranges(StatsRange picked, Consumer<StatsRange> pick) {
		for (StatsRange range : StatsRange.values()) {
			left(choice(range.displayName(), range == picked, List.of("§f" + range.displayName(), "§7" + range.description()), () -> pick.accept(range)));
		}
	}

	static ButtonComponent choice(String text, boolean on, List<String> tip, Runnable pick) {
		return button((on ? "§e" : "§f") + text, tip, () -> {
			if (!on) pick.run();
		});
	}

	static ButtonComponent button(String text, List<String> tip, Runnable click) {
		ButtonComponent button = PackButton.sized(text, BUTTON_PAD, b -> Guard.run("page bar", click));
		if (tip != null) tip(button, tip);
		return button;
	}

	static ButtonComponent help(BooleanSupplier open, Consumer<ButtonComponent> click) {
		Component on = Component.literal("§e" + HELP);
		ButtonComponent button = new PackButton(Component.literal(HELP), b -> Guard.run("page help", () -> click.accept(b))) {
			// the card can close without a rebuild, so ask at every draw
			@Override
			public Component getMessage() {
				return open.getAsBoolean() ? on : super.getMessage();
			}
		};
		button.sizing(Sizing.fixed(SQUARE));
		tip(button, List.of("§f" + HELP_TIP));
		return button;
	}

	static int room(int width, int right) {
		return width - PADDING.horizontal() - right - GAP;
	}

	int room() {
		return room(width, width(right));
	}

	FlowLayout build() {
		int wordWidth = wordWidth(font);
		BarFit.Fit fit = BarFit.fit(width - PADDING.horizontal(), word == null ? 0 : wordWidth + GAP, left.stream().map(PageBar::widthOf).toList(), GAP,
				width(right));
		FlowLayout bar = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		bar.surface(ScreenParts.PANEL);
		bar.padding(PADDING);
		bar.gap(GAP);
		int next = 0;
		for (int count : fit.rows()) {
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(SQUARE));
			row.gap(GAP);
			row.verticalAlignment(VerticalAlignment.CENTER);
			boolean first = next == 0;
			if (first && fit.word()) row.child(word(wordWidth));
			for (int i = 0; i < count; i++) row.child(left.get(next++));
			if (first) {
				FlowLayout end = UIContainers.horizontalFlow(Sizing.expand(), Sizing.content());
				end.gap(GAP);
				end.horizontalAlignment(HorizontalAlignment.RIGHT);
				end.verticalAlignment(VerticalAlignment.CENTER);
				right.forEach(end::child);
				row.child(end);
			}
			bar.child(row);
		}
		return bar;
	}

	private LabelComponent word(int wide) {
		LabelComponent label = label("§7" + word);
		label.horizontalSizing(Sizing.fixed(wide));
		if (wordTip != null) tip(label, wordTip);
		return label;
	}

	private static int wordWidth(Font font) {
		return Math.max(font.width(UPDATE), Math.max(font.width(RANGE), font.width(LIST))) + WORD_GAP;
	}

	private static int width(List<UIComponent> parts) {
		return parts.stream().mapToInt(part -> widthOf(part) + GAP).sum() - (parts.isEmpty() ? 0 : GAP);
	}

	private static int widthOf(UIComponent part) {
		Sizing sizing = part.horizontalSizing().get();
		return sizing.method == Sizing.Method.FIXED ? sizing.value : part instanceof LabelComponent text ? Minecraft.getInstance().font.width(text.text()) : 0;
	}

	static FlowLayout helpCard(Font font, List<String> lines, Dropdown.Anchor anchor, int screenHeight) {
		FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		int widest = 0;
		for (String line : lines) {
			widest = Math.max(widest, font.width(line));
			FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.fixed(Dropdown.ITEM));
			row.padding(Insets.horizontal(CARD_PAD));
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.child(label(line));
			list.child(row);
		}
		return Dropdown.under(list, lines.size(), widest + 2 * CARD_PAD, anchor, screenHeight, ScreenParts.PADDING);
	}
}
