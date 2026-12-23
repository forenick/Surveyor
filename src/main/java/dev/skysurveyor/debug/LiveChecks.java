package dev.skysurveyor.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.report.ReportParts;
import dev.skysurveyor.settings.DevSettings;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.util.Guard;

public final class LiveChecks {
	private final BooleanSupplier onSkyblock;
	private final LiveMoney money;
	private final LiveGuide guide;
	private final EventLog log;
	private final JournalRun journal;
	private final Supplier<Map<String, Integer>> skippedLines;
	private final IntSupplier unwrittenLines;
	private final Supplier<List<String>> unreadFiles;
	private final LiveSettings settings;
	private final Supplier<CrashPickup.Crash> lastCrash;
	private final long started = System.currentTimeMillis();
	private boolean skyblockSeen;
	private boolean areaSeen;
	private int shaftsEntered;
	private int shaftsWithCorpses;
	private boolean corpsesThisShaft;
	private int blocks;
	private long firstBlock = -1;
	private int sacks;
	private long unpricedKey = -1;
	private JournalEntry unpricedFirst;
	private int unpricedCount;

	public LiveChecks(BooleanSupplier onSkyblock, LiveMoney money, LiveGuide guide, EventLog log, JournalRun journal,
			Supplier<Map<String, Integer>> skippedLines, IntSupplier unwrittenLines, Supplier<List<String>> unreadFiles, LiveSettings settings, Supplier<CrashPickup.Crash> lastCrash) {
		this.onSkyblock = onSkyblock;
		this.money = money;
		this.guide = guide;
		this.log = log;
		this.journal = journal;
		this.skippedLines = skippedLines;
		this.unwrittenLines = unwrittenLines;
		this.unreadFiles = unreadFiles;
		this.settings = settings;
		this.lastCrash = lastCrash;
	}

	public void onEvent(ShaftEvent event) {
		if (event instanceof ShaftEvent.ShaftEntered entered) {
			shaftsEntered++;
			// the tab list can show the corpses before the scoreboard names the shaft
			corpsesThisShaft = !entered.shaft().corpses().isEmpty();
			if (corpsesThisShaft) shaftsWithCorpses++;
		} else if (event instanceof ShaftEvent.CorpsesChanged && shaftsEntered > 0 && !corpsesThisShaft) {
			corpsesThisShaft = true;
			shaftsWithCorpses++;
		} else if (event instanceof ShaftEvent.SacksChanged) {
			sacks++;
		}
	}

	public void onTabList(List<String> lines) {
		if (!skyblockSeen && onSkyblock.getAsBoolean()) skyblockSeen = true;
		if (areaSeen || !skyblockSeen) return;
		for (String line : lines) {
			if (TextPatterns.defaults().matches("tab.area", TextPatterns.clean(line))) {
				areaSeen = true;
				return;
			}
		}
	}

	public void onBlockBreak() {
		if (firstBlock < 0) firstBlock = System.currentTimeMillis();
		blocks++;
	}

	public List<Checks.Check> run() {
		long now = System.currentTimeMillis();
		PriceBook book = money.book();
		List<Guard.Failure> errors = Guard.failures();
		GuideProgress progress = guide.cachedProgress();
		YourNumbers numbers = guide.cachedNumbers();
		Checks.Input in = new Checks.Input(now - started, skyblockSeen, areaSeen, shaftsEntered, shaftsWithCorpses, blocks,
				firstBlock < 0 ? 0 : now - firstBlock, sacks, log.unmatched(), TextPatterns.overrides().size(),
				book.bazaarAt() <= 0 ? -1 : now - book.bazaarAt(), book.binsAt() <= 0 ? -1 : now - book.binsAt(), money.lastPriceFailure(), unpriced(),
				skippedLines.get().values().stream().mapToInt(Integer::intValue).sum(), unwrittenLines.getAsInt(), unreadFiles.get(), settings.saveError(),
				Guard.errorCount(), errors.size(), settings.get().dev().autoRecord() == DevSettings.AutoRecord.MINING_AREAS,
				settings.get().dev().isFullLog(),
				progress.shows() ? TextPatterns.strip(progress.line()) : null, numbers != null,
				numbers == null ? null : GuideText.leftOut(numbers));
		List<Checks.Check> checks = new ArrayList<>(Checks.run(in));
		CrashPickup.Crash crash = lastCrash.get();
		if (crash != null) checks.addFirst(Checks.lastGame(crash));
		return checks;
	}

	private int unpriced() {
		long key = (long) journal.entryCount() << 32 | (money.changes() + journal.views());
		JournalEntry first = journal.firstEntry();
		if (key != unpricedKey || first != unpricedFirst) {
			unpricedKey = key;
			unpricedFirst = first;
			unpricedCount = countUnpriced();
		}
		return unpricedCount;
	}

	private int countUnpriced() {
		SessionSummary newest = ReportParts.pick(JournalStats.sessions(journal.entries()), null);
		if (newest == null) return 0;
		int count = 0;
		for (JournalEntry entry : newest.entries()) {
			ShaftValue value = money.valuer().value(entry);
			if (value != null) count += value.unpriced().size();
		}
		return count;
	}
}
