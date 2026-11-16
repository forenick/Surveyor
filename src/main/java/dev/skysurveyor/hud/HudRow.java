package dev.skysurveyor.hud;

import java.util.List;

// one drawn row of a box. text null = graph only, graph null = text only
public record HudRow(String text, HudGraph graph) {
	public static HudRow text(String text) {
		return new HudRow(text, null);
	}

	// w/o the gap under it
	int height(int lineHeight) {
		return (text == null ? 0 : lineHeight) + (graph == null ? 0 : HudGraph.ABOVE + graph.height());
	}

	int gapBelow(int lineGap) {
		return graph == null ? lineGap : HudGraph.BELOW;
	}

	// all rows, w/o padding. no gap under the last one
	static int height(List<HudRow> rows, int lineHeight, int lineGap) {
		int height = 0;
		for (int i = 0; i < rows.size(); i++) {
			height += rows.get(i).height(lineHeight);
			if (i < rows.size() - 1) height += rows.get(i).gapBelow(lineGap);
		}
		return height;
	}

	static int minWidth(List<HudRow> rows) {
		int width = 0;
		for (HudRow row : rows) {
			if (row.graph != null) width = Math.max(width, row.graph.minWidth());
		}
		return width;
	}
}
