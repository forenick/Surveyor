package dev.skysurveyor.hud;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.util.FormattedCharSequence;

import dev.skysurveyor.screen.ScreenLook;
import dev.skysurveyor.screen.ScreenParts;

import static dev.skysurveyor.hud.EditorParts.COLOR_NAMES;
import static dev.skysurveyor.hud.EditorParts.menuEntry;

final class EditorMenu {
	private static final int MARGIN = 4;

	private final EditHudScreen screen;
	private final Map<UIComponent, List<FormattedCharSequence>> tips = new IdentityHashMap<>();
	private FlowLayout menu;
	private UIComponent anchor;

	EditorMenu(EditHudScreen screen) {
		this.screen = screen;
	}

	boolean isOpen() {
		return menu != null;
	}

	boolean contains(double x, double y) {
		return menu != null && menu.isInBoundingBox(x, y);
	}

	Map<UIComponent, List<FormattedCharSequence>> tips() {
		return tips;
	}

	void child(UIComponent child) {
		menu.child(child);
	}

	void tip(UIComponent c, String text) {
		tips.put(c, EditorParts.tipLines(screen.getFont(), text));
	}

	void open(UIComponent anchor, Consumer<EditorMenu> fill) {
		close();
		menu = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		menu.surface(ScreenParts.OPAQUE_PANEL);
		menu.padding(Insets.of(2));
		// or a click between two entries goes to the panel under the menu
		menu.mouseDown().subscribe((click, doubled) -> true);
		menu.mouseScroll().subscribe((x, y, amount) -> true);
		this.anchor = anchor;
		fill.accept(this);
		menu.positioning(Positioning.absolute(anchor.x(), anchor.y() + anchor.height() + 1));
		screen.root().child(menu);
		fit();
	}

	void fit() {
		if (menu == null || menu.width() == 0) return;
		int x = Math.max(MARGIN, Math.min(menu.x(), screen.width - MARGIN - menu.width()));
		int y = menu.y();
		if (y + menu.height() > screen.height - MARGIN) y = Math.max(MARGIN, anchor.y() - 1 - menu.height());
		if (x != menu.x() || y != menu.y()) menu.positioning(Positioning.absolute(x, y));
	}

	void close() {
		if (menu == null) return;
		tips.clear();
		screen.root().removeChild(menu);
		menu = null;
		anchor = null;
	}

	void colors(UIComponent anchor, String current, String boxColor, String valueDefault, Consumer<String> pick) {
		open(anchor, m -> {
			child(menuEntry((current == null ? ScreenLook.on() : "§f") + "Box colour §7(" + COLOR_NAMES[HudColor.index(boxColor)] + ")",
					() -> pick.accept(null)));
			if (valueDefault != null) {
				child(menuEntry((valueDefault.equals(current) ? ScreenLook.on() : "§f") + "Default colour §7("
						+ COLOR_NAMES[HudColor.index(valueDefault)] + ")", () -> pick.accept(valueDefault)));
			}
			child(ColorGrid.of(current, pick, this::tip));
		});
	}
}
