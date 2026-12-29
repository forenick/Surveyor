package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.UIComponent;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.screen.Parts;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

final class BoxListPage extends EditorPage {
	private final Map<UIComponent, Box> rows = new IdentityHashMap<>();
	private String hidden;

	BoxListPage(EditorPanel panel) {
		super(panel);
	}

	@Override
	void build() {
		panel.head(null, "Edit HUD", Parts.button("?", () -> panel.show(EditorPanel.Page.HELP)));
		FlowLayout body = panel.body();
		hidden = hiddenLine();
		if (hidden != null) body.child(wrapped("§7" + hidden).margins(Insets.bottom(4)));
		for (Box box : panel.canvas().fromTopLeft()) row(body, box, panel.name(box), EditorLayers.where(box));
		EditorSpots spots = panel.canvas().spots;
		if (spots.entryTitle() != null) row(body, spots.entryTitle(), "Entry title", "Shafts");
		row(body, spots.alerts(), "Alerts", "Everywhere");
		if (spots.toast() != null) row(body, spots.toast(), "Shaft toast", "After a shaft");
		panel.foot(List.of(Parts.button("+ New box", () -> panel.show(EditorPanel.Page.NEW_BOX)),
				panel.sure("Reset all", "All boxes back to the default ones", panel.screen()::resetAll)));
		List<ButtonComponent> last = new ArrayList<>();
		last.add(panel.undoButton());
		last.add(panel.redoButton());
		last.add(Parts.button("Done", panel.screen()::onClose));
		panel.foot(last);
	}

	private String hiddenLine() {
		LiveHud hud = panel.hud();
		return EditorLayers.hiddenLine(hud.layout().boxes, hud.inMines(), hud.inShaft());
	}

	// the player can warp with the editor open
	@Override
	void refresh() {
		if (!Objects.equals(hidden, hiddenLine())) panel.rebuild();
	}

	private void row(FlowLayout body, Box box, String name, String where) {
		FlowLayout row = EditorParts.row(() -> panel.open(box));
		int room = panel.inner() - 2 * EditorParts.ROW_PAD - panel.font().width(where) - 6;
		row.child(label(panel.clip("§f" + name, room)));
		row.child(Parts.space());
		row.child(label("§7" + where));
		rows.put(row, box);
		body.child(row);
	}

	@Override
	Box pointed(double x, double y) {
		for (Map.Entry<UIComponent, Box> row : rows.entrySet()) {
			if (row.getKey().isInBoundingBox(x, y)) return row.getValue();
		}
		return null;
	}
}
