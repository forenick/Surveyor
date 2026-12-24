package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

// the columns a list can have, and what a player's own choice of them looks like in the file
record ColumnSet(List<ListTable.Column> all, List<String> defaults, List<String> first) {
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

	// ids this list doesn't have stay in the file: another version may know them
	List<String> saved(List<String> shown, List<String> before) {
		List<String> saved = new ArrayList<>(first);
		saved.addAll(shown);
		for (String id : before) if (!saved.contains(id) && !ids().contains(id)) saved.add(id);
		return saved;
	}
}
