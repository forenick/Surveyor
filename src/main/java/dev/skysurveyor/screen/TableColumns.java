package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// which columns fit + how wide, plain java
final class TableColumns {
	// higher dropOrder hides first, 0 = never. tight = no spare room. extra = spare room handed out by fit()
	record Column(String key, String title, int width, boolean right, int dropOrder, boolean tight, int extra) {
		Column(String key, String title, int width, boolean right, int dropOrder) {
			this(key, title, width, right, dropOrder, false, 0);
		}

		int total() {
			return width + extra;
		}

		Column withWidth(int width) {
			return new Column(key, title, width, right, dropOrder, tight, 0);
		}

		Column asTight() {
			return new Column(key, title, width, right, dropOrder, true, extra);
		}
	}

	// width = least, measured per table (0 = all measured). drops: campfire, #, entered, inside, powder, spawn
	static final List<Column> SHAFTS = List.of(
			new Column("number", "#", 14, false, 5), new Column("shaft", "Shaft", 44, false, 0),
			new Column("time", "Entered", 0, false, 4), new Column("spawn", "Spawn", 66, false, 1),
			new Column("inside", "Inside", 0, true, 3), new Column("corpses", "Corpses", 0, false, 0).asTight(),
			new Column("powder", "Powder", 44, true, 2), new Column("mined", "Mined", 40, true, 0),
			new Column("coins", "Coins", 0, true, 0), new Column("campfire", "Campfire", 0, false, 6));

	private TableColumns() {
	}

	static List<Column> fit(List<Column> columns, int available, int gap) {
		List<Column> visible = new ArrayList<>(columns);
		while (visible.stream().mapToInt(Column::width).sum() + gap * (visible.size() - 1) > available) {
			Column drop = visible.stream().filter(c -> c.dropOrder() > 0)
					.max(Comparator.comparingInt(Column::dropOrder)).orElse(null);
			if (drop == null) break;
			visible.remove(drop);
		}
		// wide screens (gui scale 2) spread the spare room, up to 2x each
		int spare = available - visible.stream().mapToInt(Column::width).sum() - gap * (visible.size() - 1);
		int base = visible.stream().filter(c -> !c.tight()).mapToInt(Column::width).sum();
		if (spare <= 0 || base <= 0) return visible;
		List<Column> spread = new ArrayList<>();
		for (Column c : visible) {
			int extra = c.tight() ? 0 : Math.min(c.width(), spare * c.width() / base);
			spread.add(new Column(c.key(), c.title(), c.width(), c.right(), c.dropOrder(), c.tight(), extra));
		}
		return spread;
	}

	// widest text + 1 slack, never below the fixed width: vanilla font stays put, wider fonts grow it
	static int atLeast(int fixed, int widest) {
		return Math.max(fixed, widest + 1);
	}

	// width 0 = all measured
	static Column measure(Column column, int widest) {
		return column.withWidth(atLeast(column.width(), widest));
	}

	// sorted by a column thats not shown = played order, sort comes back w/ the column
	static String shownSort(String sort, List<Column> shown) {
		if (sort == null) return null;
		return shown.stream().anyMatch(c -> c.key().equals(sort)) ? sort : null;
	}
}
