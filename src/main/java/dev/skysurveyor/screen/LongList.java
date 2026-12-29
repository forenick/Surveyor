package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;

// owo lays out every child at each change, too slow for thousands. so only the rows near the view exist,
// and padding holds the room of the others
final class LongList extends FlowLayout {
	private static final int SPARE = 20;
	private final int rows;
	private final int rowHeight;
	private final IntFunction<UIComponent> row;
	private KeptScroll scroll;
	private int from;
	private int to;

	LongList(int rows, int rowHeight, IntFunction<UIComponent> row) {
		super(Sizing.fill(100), Sizing.content(), Algorithm.VERTICAL);
		this.rows = rows;
		this.rowHeight = rowHeight;
		this.row = row;
		padding(room());
	}

	void in(KeptScroll scroll) {
		this.scroll = scroll;
	}

	private Insets room() {
		return Insets.of(from * rowHeight, (rows - to) * rowHeight, 0, KeptScroll.GUTTER);
	}

	@Override
	protected void parentUpdate(float delta, int mouseX, int mouseY) {
		super.parentUpdate(delta, mouseX, mouseY);
		int first = Math.clamp((int) scroll.position() / rowHeight, 0, rows);
		int last = Math.min(rows, first + scroll.height() / rowHeight + 2);
		if (first >= from && last <= to) return;
		from = Math.max(0, first - SPARE);
		to = Math.min(rows, last + SPARE);
		List<UIComponent> near = new ArrayList<>();
		for (int i = from; i < to; i++) near.add(row.apply(i));
		// in one go: an empty list in between has no height, and the scroll would jump to the top
		runAndDeferEvents(() -> {
			clearChildren();
			padding(room());
			children(near);
		});
	}
}
