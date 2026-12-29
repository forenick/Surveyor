package dev.skysurveyor.money;

import java.util.List;

import dev.skysurveyor.money.ShaftValue.Line;

public final class ShaftValues {
	private ShaftValues() {
	}

	public static ShaftValue of(Line... lines) {
		return new ShaftValue(List.of(lines), List.of(), null);
	}
}
