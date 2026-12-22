package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

public record ColumnSort(String key, boolean up) {
	public ColumnSort click(String column, boolean firstUp) {
		return column.equals(key) ? new ColumnSort(key, !up) : new ColumnSort(column, firstUp);
	}

	public <T> List<T> sort(List<T> rows, Function<T, Double> value) {
		Comparator<Double> order = up ? Comparator.naturalOrder() : Comparator.reverseOrder();
		List<T> out = new ArrayList<>(rows);
		out.sort(Comparator.comparing(value, Comparator.nullsLast(order)));
		return out;
	}
}
