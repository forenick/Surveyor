package dev.skysurveyor.hud;

import dev.skysurveyor.screen.Parts;

import static dev.skysurveyor.screen.ScreenParts.wrapped;

final class EditorHelpPage extends EditorPage {
	private static final String[][] PARTS = {
			{"Boxes", "Drag a box to move it. It snaps to the edges and to other boxes, Ctrl places it freely. Drop it against another "
					+ "box and it sticks to it. Scroll on it to resize it, the arrow keys nudge it. Click it again to pick the one under it."},
			{"Lines", "Click a line to change its label, period, format and colours. Drag its grip to move it."},
			{"Periods", "This shaft is the one you're in, or the last one. A session ends after a gap without mining or shafting. "
					+ "Per hour leaves out breaks. You set both in Settings, Journal."},
			{"Show in", "Boxes that don't show where you stand are dimmed."},
			{"Advanced", "Type a line yourself, with maths and colour rules."},
			{"Keys", "Ctrl+Z undoes, Ctrl+Shift+Z redoes, Esc steps back. Changes save by themselves."}};

	EditorHelpPage(EditorPanel panel) {
		super(panel);
	}

	@Override
	void build() {
		panel.head("Boxes", "Help", null);
		for (String[] part : PARTS) {
			panel.body().child(Parts.section(part[0]));
			panel.body().child(wrapped("§f" + part[1]));
		}
	}
}
