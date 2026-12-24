package dev.skysurveyor.hud;

import io.wispforest.owo.ui.container.FlowLayout;

import dev.skysurveyor.hud.HudLayout.Box;

import static dev.skysurveyor.screen.ScreenParts.label;

final class NewBoxPage extends EditorPage {
	NewBoxPage(EditorPanel panel) {
		super(panel);
	}

	@Override
	void build() {
		panel.head("Boxes", "New box", null);
		row("Empty box", null, () -> {
			Box box = new Box();
			box.title = "New box";
			box.showTitle = true;
			panel.canvas().add(box);
			panel.addLine();
		});
		for (HudLayout.Preset preset : HudLayout.presets()) {
			row(preset.name(), preset.description(), () -> {
				panel.canvas().add(preset.box().get());
				panel.show(EditorPanel.Page.BOX);
			});
		}
	}

	private void row(String name, String tip, Runnable add) {
		FlowLayout row = EditorParts.row(add);
		row.child(label("§f" + name));
		if (tip != null) panel.tip(row, tip);
		panel.body().child(row);
	}
}
