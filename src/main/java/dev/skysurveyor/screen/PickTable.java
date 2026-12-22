package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Surface;

import dev.skysurveyor.journal.Picked;

final class PickTable<K> {
	interface Look {
		Surface of(int position, int index);
	}

	private record Row(FlowLayout view, int position, int index) {
	}

	private final Picked<K> picked;
	private final Look look;
	private final Map<K, Row> rows = new LinkedHashMap<>();
	private List<K> order = List.of();
	private K pressed;
	private K over;

	PickTable(Picked<K> picked, Look look) {
		this.picked = picked;
		this.look = look;
	}

	void startRows() {
		rows.clear();
	}

	void add(K key, FlowLayout view, int position, int index) {
		rows.put(key, new Row(view, position, index));
	}

	void endRows() {
		order = List.copyOf(rows.keySet());
		// one view under several keys is a folded row, its keys get picked together
		Map<FlowLayout, List<K>> byView = new IdentityHashMap<>();
		for (Map.Entry<K, Row> e : rows.entrySet()) byView.computeIfAbsent(e.getValue().view(), v -> new ArrayList<>()).add(e.getKey());
		Map<K, List<K>> together = new LinkedHashMap<>();
		for (List<K> keys : byView.values()) {
			if (keys.size() > 1) keys.forEach(key -> together.put(key, List.copyOf(keys)));
		}
		picked.together(together);
	}

	List<K> order() {
		return order;
	}

	K pressed() {
		return pressed;
	}

	List<K> pressedRow() {
		return pressed == null ? List.of() : picked.row(pressed);
	}

	void down(K key, boolean ctrl, boolean shift) {
		pressed = key;
		over = key;
		picked.down(key, ctrl, shift, order);
		paint();
	}

	void dragTo(double y) {
		if (!picked.dragging()) return;
		K hit = null;
		K last = null;
		int lastBottom = Integer.MIN_VALUE;
		for (Map.Entry<K, Row> e : rows.entrySet()) {
			FlowLayout row = e.getValue().view();
			if (!row.hasParent()) continue;
			if (y >= row.y() && y < row.y() + row.height()) hit = e.getKey();
			if (row.y() + row.height() > lastBottom) {
				lastBottom = row.y() + row.height();
				last = e.getKey();
			}
		}
		if (hit == null && y >= lastBottom) hit = last;
		if (hit == null || hit.equals(over)) return;
		over = hit;
		picked.over(hit, order);
		paint();
	}

	void paint() {
		for (Row row : rows.values()) row.view().surface(look.of(row.position(), row.index()));
	}
}
