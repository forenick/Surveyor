package dev.skysurveyor.hud;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Sizing;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.screen.Parts;

final class ColoursPage extends EditorPage {
	private static final String TITLE_DEFAULT = "e";

	private final Box box;

	ColoursPage(EditorPanel panel, Box box) {
		super(panel);
		this.box = box;
	}

	@Override
	void build() {
		panel.head(panel.name(box), "Colours", null);
		boolean shaft = HudLayout.SHAFT_COLOR.equals(box.titleColor);
		// the default isn't saved, so an old file stays as it was
		part("Title", shaft ? "" : box.titleColorOrDefault(), code -> box.titleColor = TITLE_DEFAULT.equals(code) ? null : code,
				List.of(panel.choice("Shaft colour", shaft, () -> box.titleColor = shaft ? null : HudLayout.SHAFT_COLOR),
						panel.choice("Bold", box.titleBoldOrDefault(), () -> box.titleBold = box.titleBoldOrDefault() ? null : true)));
		lines("Labels", box.labelColor, code -> box.labelColor = code, box.labelBold, bold -> box.labelBold = bold,
				line -> line.labelColor, line -> line.labelColor = null);
		lines("Values", box.valueColor, code -> box.valueColor = code, box.valueBold, bold -> box.valueBold = bold,
				line -> line.valueColor, line -> line.valueColor = null);
		panel.foot(List.of(panel.undoButton(), panel.redoButton()));
	}

	private void lines(String name, String colour, Consumer<String> set, boolean bold, Consumer<Boolean> setBold,
			Function<Line, String> own, Consumer<Line> clear) {
		ButtonComponent boldButton = panel.choice("Bold", bold, () -> setBold.accept(!bold));
		List<Line> others = box.lines.stream().filter(line -> !line.advancedMode() && own.apply(line) != null).toList();
		if (others.isEmpty()) {
			part(name, colour, set, List.of(boldButton));
			return;
		}
		ButtonComponent all = panel.choice("All lines", false, () -> others.forEach(clear));
		panel.tip(all, (others.size() == 1 ? "1 line has its own colour." : others.size() + " lines have their own colour.")
				+ " Click to give every line this one.");
		part(name, colour, set, List.of(all, boldButton));
	}

	private void part(String name, String colour, Consumer<String> set, List<ButtonComponent> buttons) {
		panel.body().child(Parts.section(name));
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.child(ColorGrid.of(colour, code -> {
			set.accept(code);
			panel.rebuild();
		}, panel::tip));
		row.child(Parts.space());
		FlowLayout column = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		column.gap(Parts.BUTTON_GAP);
		column.horizontalAlignment(HorizontalAlignment.RIGHT);
		column.children(buttons);
		row.child(column);
		panel.body().child(row);
	}
}
