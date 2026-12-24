package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.calc.Mark;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class CalculatorParts {
	static final String DASH = "§8-";
	static final String FAILED = "§cCouldn't work out your numbers, the log says why";
	private static final int ICON = 5;
	private static final Identifier CELLS_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/cells_icon.png");
	private static final Identifier CELLS_ON_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/cells_on_icon.png");
	private static final int CELLS_BUTTON = 12;

	private CalculatorParts() {
	}

	static int minedShafts() {
		return Surveyor.SETTINGS.get().calculator().minedShafts().count();
	}

	static ShaftModel.Row usual(ShaftModel.Guide worth) {
		ShaftModel.Row most = null;
		for (ShaftModel.Row row : worth.rows()) {
			if (most == null || most.perFine() == null && row.perFine() != null || row.perFine() != null && row.chance() > most.chance()) most = row;
		}
		return most;
	}

	static int usualLapis(ShaftModel.Row row) {
		return row.mineFrom() == null ? 2 : row.mineFrom();
	}

	static List<String> rangeTip() {
		int mined = minedShafts();
		return List.of("§f" + "Range", "§7Which sessions your spawn numbers come from", "§7Recent sessions follow how you play now,",
				"§7more sessions give steadier numbers", mined > 0 ? "§8Mining numbers use your newest " + mined + " mined shafts" : "§8Mining numbers use it too",
				"§8Change that in Settings, Journal", "§8Corpse odds always use every shaft");
	}

	static FlowLayout failedRow() {
		FlowLayout row = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		row.surface(Parts.PANEL);
		row.child(label(FAILED));
		row.padding(Insets.of(4, 4, 6, 6));
		return row;
	}

	static FlowLayout progressLine(GuideProgress progress, int width) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(4);
		UIComponent icon = icon(Mark.START);
		icon.margins(Insets.top(2));
		row.child(icon);
		row.child(helpText(progress.line(), width - ICON - 4));
		tip(row, progress.hover());
		return row;
	}

	private static LabelComponent helpText(String text, int width) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(width));
		return label;
	}

	static boolean anyTyped(YourNumbers yours) {
		return yours.numbers().entrySet().stream().anyMatch(e -> e.getKey().place() != NumberId.Place.SETTINGS && e.getValue().source() == Source.SET)
				|| yours.layouts().values().stream().anyMatch(l -> l.efficiency().source() == Source.SET || l.route().source() == Source.SET);
	}

	static ButtonComponent cellsButton(PageHost host) {
		boolean on = Surveyor.SETTINGS.get().calculator().legacy();
		IconButton button = new IconButton(Component.empty(), on ? CELLS_ON_ICON : CELLS_ICON, 8, 8, b -> Guard.run("legacy cells", () -> {
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLegacyCells(!on)));
			host.rebuild(true);
		}));
		button.sizing(Sizing.fixed(CELLS_BUTTON));
		tip(button, List.of(on ? "§eLegacy cells" : "§fLegacy cells"));
		return button;
	}

	static List<String> resetTip(boolean armed, boolean leftOut) {
		List<String> tip = new ArrayList<>(armed ? List.of("§fReally reset all?", "§7Click again to undo every number you typed", "§7This can't be undone")
				: List.of("§fReset all", "§7Undo every number you typed", "§8Right-click a number to undo only that"));
		if (leftOut) tip.add(2, "§7and put back what you left out");
		return tip;
	}

	static UIComponent icon(Mark mark) {
		int[] rects = mark.rects();
		FlowLayout icon = UIContainers.horizontalFlow(Sizing.fixed(ICON), Sizing.fixed(ICON));
		icon.surface((graphics, c) -> {
			for (int i = 0; i < rects.length; i += 3) graphics.fill(c.x() + rects[i], c.y() + rects[i + 1], c.x() + rects[i + 2], c.y() + rects[i + 1] + 1, mark.argb());
		});
		return icon;
	}
}
