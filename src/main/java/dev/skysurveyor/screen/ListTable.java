package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

import static dev.skysurveyor.screen.ScreenParts.label;

// the one list of a page: titles, then rows of the same height
final class ListTable {
	// a column that may go when there's no room has a drop number, the highest goes first
	record Column(String key, String title, boolean right, int weight, int drop) {
	}

	record Fit(List<Column> columns, int[] widths) {
		int width(String key) {
			for (int i = 0; i < widths.length; i++) if (columns.get(i).key().equals(key)) return widths[i];
			return 0;
		}
	}

	static final int PART_GAP = 3;
	private final Metrics look;
	private final Fit fit;

	ListTable(Metrics look, Fit fit) {
		this.look = look;
		this.fit = fit;
	}

	static Fit fit(Font font, Metrics look, List<Column> columns, int[] content, int room) {
		int[] needs = new int[content.length];
		for (int i = 0; i < needs.length; i++) needs[i] = Math.max(content[i], font.width(columns.get(i).title())) + 2 * look.cellPad() + 1;
		return fit(columns, needs, room);
	}

	static Fit fit(List<Column> columns, int[] needs, int room) {
		List<Column> left = new ArrayList<>(columns);
		List<Integer> widths = new ArrayList<>(Arrays.stream(needs).boxed().toList());
		while (widths.stream().mapToInt(Integer::intValue).sum() > room) {
			int gone = -1;
			for (int i = 0; i < left.size(); i++) {
				if (left.get(i).drop() > 0 && (gone < 0 || left.get(i).drop() > left.get(gone).drop())) gone = i;
			}
			if (gone < 0) break;
			left.remove(gone);
			widths.remove(gone);
		}
		return new Fit(left, spread(widths.stream().mapToInt(Integer::intValue).toArray(), left.stream().mapToInt(Column::weight).toArray(), room));
	}

	// every column gets its part of the room by weight, but never less than its text needs
	static int[] spread(int[] needs, int[] weights, int room) {
		int[] out = needs.clone();
		boolean[] fixed = new boolean[needs.length];
		int free = room;
		int weight = 0;
		for (int i = 0; i < needs.length; i++) {
			fixed[i] = weights[i] <= 0;
			if (fixed[i]) free -= needs[i];
			else weight += weights[i];
		}
		for (boolean again = true; again && weight > 0;) {
			again = false;
			for (int i = 0; i < needs.length; i++) {
				if (fixed[i] || (long) free * weights[i] / weight >= needs[i]) continue;
				fixed[i] = true;
				free -= needs[i];
				weight -= weights[i];
				again = true;
				break;
			}
		}
		for (int i = 0; i < needs.length; i++) {
			if (fixed[i]) continue;
			out[i] = (int) ((long) free * weights[i] / weight);
			free -= out[i];
			weight -= weights[i];
		}
		return out;
	}

	FlowLayout titles() {
		return titles(column -> "§7" + column.title(), (column, cell) -> { });
	}

	FlowLayout titles(Function<Column, String> text, BiConsumer<Column, FlowLayout> each) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.heading()));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.surface(Parts.HEADING);
		for (Column column : fit.columns()) {
			FlowLayout cell = text(column, text.apply(column));
			each.accept(column, cell);
			row.child(cell);
		}
		return row;
	}

	boolean has(Column column) {
		return fit.columns().contains(column);
	}

	int width(Column column) {
		return fit.width(column.key());
	}

	// one cell over several columns
	FlowLayout wide(int width, UIComponent part) {
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fill(100));
		cell.padding(Insets.horizontal(look.cellPad()));
		cell.verticalAlignment(VerticalAlignment.CENTER);
		return cell.child(part);
	}

	FlowLayout text(Column column, String text) {
		return cell(column, label(Parts.readable(text)));
	}

	FlowLayout cell(Column column, UIComponent... parts) {
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(fit.width(column.key())), Sizing.fill(100));
		cell.padding(Insets.horizontal(look.cellPad()));
		cell.verticalAlignment(VerticalAlignment.CENTER);
		cell.gap(PART_GAP);
		if (column.right()) cell.horizontalAlignment(HorizontalAlignment.RIGHT);
		for (UIComponent part : parts) cell.child(part);
		return cell;
	}
}
