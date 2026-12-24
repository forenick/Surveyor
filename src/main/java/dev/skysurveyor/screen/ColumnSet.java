package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.settings.JournalLayout;

// the columns a list can have, and what a player's own choice of them looks like in the file
record ColumnSet(List<ListTable.Column> all, List<String> defaults, List<String> old) {
	List<String> ids() {
		return all.stream().map(ListTable.Column::key).toList();
	}

	ListTable.Column of(String id) {
		return all.stream().filter(column -> column.key().equals(id)).findFirst().orElseThrow();
	}

	// saved is null for a player who never changed them
	List<String> shown(List<String> saved) {
		return saved == null ? defaults : LayoutEdit.shown(saved, ids(), defaults);
	}

	// ids this list doesn't have keep their place, an older version still reads them
	List<String> saved(List<String> shown, List<String> before) {
		List<String> saved = new ArrayList<>(shown);
		int at = 0;
		for (String id : before) {
			if (shown.contains(id)) at = saved.indexOf(id) + 1;
			else if (!ids().contains(id)) saved.add(at++, id);
		}
		// the old default list reads as never changed, so a player who picks just those columns needs another order
		if (saved.equals(old)) saved.add(saved.remove(old.indexOf(JournalLayout.RIGHT)));
		return saved;
	}
}
