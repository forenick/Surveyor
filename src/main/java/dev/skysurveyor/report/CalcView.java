package dev.skysurveyor.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.settings.CalculatorSettings;

// the calculator page as text: every number w/ where it came from, then the rows
public final class CalcView {
	private CalcView() {
	}

	// numbers or guide null = not built (yet)
	public static List<String> lines(YourNumbers numbers, ShaftModel.Guide guide, CalculatorSettings settings) {
		List<String> lines = new ArrayList<>();
		lines.add("Range: " + settings.range().displayName() + ", mined shafts: " + settings.minedShafts().name().toLowerCase(java.util.Locale.ROOT)
				+ ", key loot: " + settings.keyLoot().name().toLowerCase(java.util.Locale.ROOT)
				+ (numbers != null && numbers.fiesta() != null && numbers.fiesta().now() != null ? ", Mining Fiesta: " + numbers.fiesta().now().name().toLowerCase(java.util.Locale.ROOT) : ""));
		if (numbers == null) {
			lines.add("Not worked out yet");
			return lines;
		}
		if (numbers.spawnGem() != null) lines.add("Spawn gem: " + numbers.spawnGem());
		for (Map.Entry<NumberId, YourNumbers.Num> entry : numbers.numbers().entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
			NumberId id = entry.getKey();
			YourNumbers.Num num = entry.getValue();
			StringBuilder line = new StringBuilder(id.displayName()).append(": ").append(id.format(num.value())).append(" (").append(source(num.source()));
			if (num.source() != YourNumbers.Source.TRACKED && num.tracked() != null) line.append(", tracked ").append(id.format(num.tracked()));
			if (num.basis() > 0) line.append(", ").append(num.basis()).append(' ').append(num.unit());
			lines.add(line.append(')').toString());
		}
		if (numbers.level() != null) lines.add("Level against the routes: " + String.format(java.util.Locale.ROOT, "%.3f", numbers.level().value()) + " (" + source(numbers.level().source()) + ")");
		numbers.layouts().forEach((layout, n) -> lines.add("Layout " + layout + ": efficiency " + NumberId.EFFICIENCY.format(n.efficiency().value())
				+ " (" + source(n.efficiency().source()) + ", " + n.seen() + " seen)"));
		if (guide == null) {
			lines.add("No list yet (no prices?)");
			return lines;
		}
		lines.add("Leaving is worth: " + Coins.format(guide.perHour(guide.leaving())) + " / h, green only " + Coins.format(guide.perHour(guide.greenOnly()))
				+ " / h, skip all " + Coins.format(guide.perHour(guide.skipAll())) + " / h");
		lines.add("Freeze after " + Math.round(guide.freeze()) + " s, campfire adds " + Math.round(guide.campfire()) + " s, close call "
				+ Coins.format(guide.band()));
		for (ShaftModel.Row row : guide.rows()) {
			List<String> gains = new ArrayList<>();
			for (int lapis = 0; lapis < row.lapis().size(); lapis++) gains.add(lapis + ": " + Coins.signed(row.lapis().get(lapis).gain()));
			lines.add(row.gem().name() + ": mine from " + (row.mineFrom() == null ? "never" : row.mineFrom() + " Lapis") + ", gain "
					+ String.join(", ", gains) + (row.perFine() == null ? ", no price" : ""));
		}
		return lines;
	}

	private static String source(YourNumbers.Source source) {
		return switch (source) {
			case TRACKED -> "Tracked";
			case SET -> "Set by you";
			case START -> "Starting value";
			case CALCULATED -> "Calculated";
		};
	}
}
