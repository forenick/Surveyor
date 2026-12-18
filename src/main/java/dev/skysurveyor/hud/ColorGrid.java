package dev.skysurveyor.hud;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;

import static dev.skysurveyor.hud.EditorParts.COLOR_NAMES;
import static dev.skysurveyor.hud.EditorParts.MENU_SWATCH;
import static dev.skysurveyor.hud.EditorParts.OUTLINE_SELECTED;

public final class ColorGrid {
	public static final int WIDTH = 8 * MENU_SWATCH + 7 * 2 + 6;

	private ColorGrid() {
	}

	public static FlowLayout of(String selected, Consumer<String> pick, BiConsumer<UIComponent, String> tip) {
		FlowLayout grid = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		for (int half = 0; half < 2; half++) {
			FlowLayout swatches = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
			swatches.gap(2);
			swatches.margins(Insets.of(2, 1, 3, 3));
			for (int i = half * 8; i < half * 8 + 8; i++) {
				String code = String.valueOf(HudLayout.COLOR_CODES.charAt(i));
				FlowLayout swatch = UIContainers.horizontalFlow(Sizing.fixed(MENU_SWATCH), Sizing.fixed(MENU_SWATCH));
				swatch.surface(Surface.flat(0xFF000000 | HudLayout.COLOR_RGB[i])
						.and(Surface.outline(code.equals(selected) ? OUTLINE_SELECTED : 0xFF000000)));
				tip.accept(swatch, COLOR_NAMES[i]);
				swatch.cursorStyle(CursorStyle.HAND);
				swatch.mouseDown().subscribe((click, doubled) -> {
					pick.accept(code);
					return true;
				});
				swatches.child(swatch);
			}
			grid.child(swatches);
		}
		return grid;
	}
}
