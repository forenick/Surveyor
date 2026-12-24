package dev.skysurveyor.hud;

import java.util.List;

import dev.skysurveyor.hud.HudLayout.Box;

import static dev.skysurveyor.screen.ScreenParts.wrapped;

// a toast or title: only its place and size are set here
final class SpotPage extends EditorPage {
	private final Box spot;

	SpotPage(EditorPanel panel, Box spot) {
		super(panel);
		this.spot = spot;
	}

	@Override
	void build() {
		boolean toast = HudLayout.TOAST_ID.equals(spot.id);
		panel.head("Boxes", toast ? "Shaft toast" : HudLayout.ALERTS_ID.equals(spot.id) ? "Alerts" : "Entry title", null);
		panel.body().child(panel.sizeRow(spot));
		if (toast) panel.body().child(wrapped("§7Style and time are in Settings, In a shaft."));
		panel.foot(List.of(panel.undoButton(), panel.redoButton()));
	}
}
