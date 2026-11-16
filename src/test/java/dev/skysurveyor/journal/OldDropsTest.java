package dev.skysurveyor.journal;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.DropList;
import dev.skysurveyor.money.DropList.Row;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.MiningValue;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.GemTier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// hud drops line over real journals, saved prices only
class OldDropsTest {
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final ShaftNames NAMES = ShaftNames.defaults();

	// the test that matters: rows (folded ones too) + spent = the coins line, every old session
	@TestFactory
	Stream<DynamicTest> rowsAddUpToTheCoinsLine() {
		ItemIds ids = ItemIds.bundled(Map.of());
		List<MoneySettings> settings = List.of(MoneySettings.DEFAULTS, MoneySettings.DEFAULTS.withGemTier(GemTier.FINE),
				MoneySettings.DEFAULTS.withIronman(true));
		return OldSaves.withFile("journal.jsonl").stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			List<JournalEntry> entries = new JournalFile(dir.resolve("journal.jsonl"), Runnable::run).read();
			List<MiningEntry> mining = mining(dir.resolve("mining.jsonl"));
			int sessions = 0;
			for (MoneySettings money : settings) {
				Function<JournalEntry, ShaftValue> values = e -> ShaftValue.of(e, ShaftValue.layered(e.prices(), id -> null),
						money, ids, PATTERNS);
				Function<MiningEntry, List<Line>> outside = m -> MiningValue.lines(m, ShaftValue.layered(m.prices(),
						id -> null), money, ids, PATTERNS);
				for (SessionSummary session : JournalStats.sessions(entries, mining, List.of())) {
					List<Line> shaftLines = new ArrayList<>();
					List<Line> outsideLines = new ArrayList<>();
					for (JournalEntry entry : session.entries()) {
						ShaftValue value = values.apply(entry);
						shaftLines.addAll(value.lines());
						DropList one = DropList.of(value.lines(), List.of(), money.isIronman(), PATTERNS, NAMES);
						assertEquals(value.net(), one.total(), 0.01, "one shaft " + entry.enteredAt());
					}
					for (MiningEntry entry : session.mining()) outsideLines.addAll(outside.apply(entry));
					DropList list = DropList.of(shaftLines, outsideLines, money.isIronman(), PATTERNS, NAMES);
					double coins = MoneyStats.of(session.entries(), values, session.mining(), outside, money.isIronman()).total();
					assertEquals(coins, list.total(), 0.01, "session " + session.start());
					for (int rows : new int[] {3, 5, 8, 0}) {
						double shown = list.shown(rows).stream().mapToDouble(Row::coins).sum();
						for (Row spent : list.spent()) shown += spent.coins();
						assertEquals(coins, shown, 0.01, rows + " rows, session " + session.start());
					}
					sessions++;
				}
			}
			assertTrue(sessions > 0);
		}));
	}

	private static List<MiningEntry> mining(Path file) throws Exception {
		if (!Files.exists(file)) return List.of();
		return new JsonLinesFile<>(file, MiningEntry.class, e -> e.items() != null, Runnable::run).read();
	}
}
