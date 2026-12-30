package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.util.Stats;

public final class PastShafts {
	private PastShafts() {
	}

	public record Line(JournalEntry entry, int looted, double predicted, double made) {
		public double off() {
			return predicted <= 0 ? 0 : made / predicted - 1;
		}
	}

	public record Check(List<Line> lines, Double medianOff) {
		public static final Check NONE = new Check(List.of(), null);
	}

	public static final int NEWEST = 12;

	static Check check(List<JournalEntry> entries, Function<JournalEntry, ShaftValue> values, ShaftModel.Guide guide, YourNumbers numbers,
			GameData data) {
		if (guide == null) return Check.NONE;
		List<JournalEntry> newestFirst = new ArrayList<>(entries);
		newestFirst.sort((a, b) -> Long.compare(b.enteredAt(), a.enteredAt()));
		List<Line> lines = new ArrayList<>();
		for (JournalEntry entry : newestFirst) {
			if (lines.size() >= NEWEST) break;
			if (!Learner.mined(entry, data) || !Learner.behindState(entry, numbers, NumberId.GEMS_PER_BLOCK)) continue;
			// the table has no campfire, its extra minutes would look like a win
			if (entry.campfiresAt() != null && !entry.campfiresAt().isEmpty()) continue;
			ShaftModel.Row row = guide.row(entry.shaftType(), entry.variant());
			ShaftValue value = values.apply(entry);
			if (row == null || row.perFine() == null || value == null) continue;
			// every type: a looted key corpse adds the same Pristine as a Lapis one
			int looted = CorpseCounts.looted(CorpseCounts.of(entry));
			double made = value.total(Part.MINED) + value.total(Part.OTHER) + value.total(Part.GLOSSY) + value.total(Part.SCRAP)
					+ value.total(Part.FOSSIL);
			lines.add(new Line(entry, looted, row.lapis().get(Math.min(looted, ShaftModel.MAX_CORPSES)).coins(), made));
		}
		return new Check(List.copyOf(lines), lines.isEmpty() ? null : Stats.median(lines.stream().map(Line::off).toList()));
	}
}
