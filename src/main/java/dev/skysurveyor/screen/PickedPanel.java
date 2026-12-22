package dev.skysurveyor.screen;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import static dev.skysurveyor.screen.ScreenParts.label;

final class PickedPanel {
	record Row(String name, String picked, String other, boolean better, String tip) {
	}

	record Bar(String name, String value, double fraction, Runnable open) {
	}

	record Button(String text, String tip, Consumer<ButtonComponent> press) {
	}

	record Data(String title, String subtitle, String otherHeader, List<Row> rows, String barsTitle, List<Bar> bars, List<List<Button>> buttons,
			UIComponent top, UIComponent afterRows) {
		Data(String title, String subtitle, String otherHeader, List<Row> rows, String barsTitle, List<Bar> bars, List<List<Button>> buttons) {
			this(title, subtitle, otherHeader, rows, barsTitle, bars, buttons, null, null);
		}
	}

	private static final int GAP = 3;
	private static final int BAR_HEIGHT = 3;
	private static final int BAR_COLOR = 0xFFFFAA00;

	private PickedPanel() {
	}

	static FlowLayout build(Font font, int width, Data data, Runnable close, Function<FlowLayout, KeptScroll> scroll) {
		int inner = width - 12 - KeptScroll.GUTTER;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fill(100));
		panel.surface(ScreenParts.PANEL);
		panel.padding(Insets.of(5));
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.gap(GAP);
		body.padding(Insets.right(KeptScroll.GUTTER));

		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(label("§f" + data.title()));
		head.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		FlowLayout x = ScreenParts.closeX("§7x", Insets.horizontal(2), "clear pick", close);
		x.tooltip(Component.literal("§7Clear the pick (Esc)"));
		head.child(x);
		body.child(head);
		if (data.subtitle() != null) body.child(label("§8" + ScreenParts.clip(font, data.subtitle(), inner)));
		if (data.top() != null) body.child(data.top());

		int nameWidth = data.rows().stream().mapToInt(r -> font.width(r.name())).max().orElse(0);
		int valueWidth = Math.max(0, (inner - nameWidth - 2 * GAP) / 2);
		FlowLayout header = row(Sizing.fill(100));
		header.child(fixed("", nameWidth, false));
		header.child(fixed("§7Picked", valueWidth, true));
		header.child(fixed("§7" + data.otherHeader(), valueWidth, true));
		body.child(header);
		for (Row r : data.rows()) {
			FlowLayout line = row(Sizing.fill(100));
			line.child(fixed("§7" + r.name(), nameWidth, false));
			String picked = r.better() ? "§a" + ScreenParts.strip(r.picked()) : "§f" + r.picked();
			line.child(fixed(ScreenParts.clip(font, picked, valueWidth), valueWidth, true));
			line.child(fixed(ScreenParts.clip(font, "§f" + r.other(), valueWidth), valueWidth, true));
			if (r.tip() != null) line.tooltip(Component.literal(r.tip()));
			body.child(line);
		}

		if (data.afterRows() != null) body.child(data.afterRows());
		for (List<Button> line : data.buttons()) {
			if (!line.isEmpty()) body.child(buttons(line));
		}

		if (!data.bars().isEmpty()) {
			LabelComponent title = label("§7" + data.barsTitle());
			title.margins(Insets.top(3));
			body.child(title);
			int names = data.bars().stream().mapToInt(b -> font.width(b.name())).max().orElse(0);
			int values = data.bars().stream().mapToInt(b -> font.width(b.value())).max().orElse(0);
			int track = Math.max(4, inner - names - values - 2 * GAP);
			for (Bar b : data.bars()) {
				FlowLayout line = new HoverFlow(Sizing.fill(100), Sizing.content(), HoverFlow.ROW);
				line.gap(GAP);
				line.verticalAlignment(VerticalAlignment.CENTER);
				line.child(fixed("§7" + b.name(), names, false));
				FlowLayout trackBox = UIContainers.horizontalFlow(Sizing.fixed(track), Sizing.fixed(BAR_HEIGHT));
				FlowLayout fill = UIContainers.horizontalFlow(Sizing.fixed(Math.max(1, (int) Math.round(track * Math.max(0, Math.min(1, b.fraction()))))),
						Sizing.fixed(BAR_HEIGHT));
				fill.surface(Surface.flat(BAR_COLOR));
				trackBox.child(fill);
				line.child(trackBox);
				line.child(fixed(b.value(), values, true));
				ScreenParts.clickable(line, "picked bar", b.open());
				body.child(line);
			}
		}

		KeptScroll list = scroll.apply(body);
		list.tag("picked");
		panel.child(list);
		return panel;
	}

	private static FlowLayout buttons(List<Button> buttons) {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		line.margins(Insets.top(3));
		line.gap(GAP);
		for (Button b : buttons) {
			ButtonComponent button = PackButton.sized(b.text(), 8, b.press());
			// expand is a share of the width that's left, at the default 100 every button would take all of it
			button.horizontalSizing(Sizing.expand(100 / buttons.size()));
			if (b.tip() != null) button.tooltip(Component.literal(b.tip()));
			line.child(button);
		}
		return line;
	}

	private static FlowLayout row(Sizing width) {
		FlowLayout row = UIContainers.horizontalFlow(width, Sizing.content());
		row.gap(GAP);
		return row;
	}

	private static LabelComponent fixed(String text, int width, boolean right) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(Math.max(1, width)));
		if (right) label.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		return label;
	}
}
