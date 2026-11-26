package dev.skysurveyor.calc;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.Patches;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LiveJournal;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;

// the guide for the entry title + hud, same range as the guide tab. redone when the journal, prices or typed numbers change. client thread
public final class LiveGuide {
	// kept while the game runs, not saved. ur play changes, so recent sessions
	private static StatsRange range = StatsRange.LAST_5_SESSIONS;
	// display choice
	private static final long AGE_MILLIS = 3_600_000;
	// item id, recording 2026-11-22_14-07-41 (held item)
	private static final String GLOSSY = "GLOSSY_GEMSTONE";

	private int entries = -1;
	private JournalEntry firstEntry;
	private int mining = -1;
	private MiningEntry firstMining;
	private int changes = -1;
	private Map<String, Double> typed;
	private KeyLoot keyLoot;
	private StatsRange builtRange;
	private Fiesta.State fiesta;
	private boolean built;
	private long builtAt;
	private YourNumbers numbers;
	private ShaftModel.Guide guide;

	public static StatsRange range() {
		return range;
	}

	public static void range(StatsRange value) {
		range = value;
	}

	public YourNumbers numbers() {
		update();
		return numbers;
	}

	// null = no prices yet
	public ShaftModel.Guide guide() {
		update();
		return guide;
	}

	// last built, no rebuild. for the render thread, the hud tick keeps it fresh. null = not built yet
	public YourNumbers cachedNumbers() {
		return numbers;
	}

	public ShaftModel.Guide cachedGuide() {
		return guide;
	}

	private void update() {
		LiveJournal journal = Surveyor.JOURNAL;
		Map<String, Double> nowTyped = Surveyor.SETTINGS.get().calculator().typed();
		KeyLoot nowKeyLoot = Surveyor.SETTINGS.get().calculator().keyLoot();
		int nowChanges = Surveyor.MONEY.changes();
		long now = System.currentTimeMillis();
		Fiesta.State nowFiesta = Surveyor.fiestaState();
		// last 7 days drops old sessions w/o a journal change
		boolean aged = range == StatsRange.LAST_7_DAYS && now - builtAt >= AGE_MILLIS;
		if (!aged && journal.entryCount() == entries && journal.firstEntry() == firstEntry && journal.miningCount() == mining
				&& journal.firstMining() == firstMining && nowChanges == changes && nowTyped.equals(typed) && nowKeyLoot == keyLoot
				&& builtRange == range && built && nowFiesta == fiesta) {
			return;
		}
		fiesta = nowFiesta;
		built = true;
		entries = journal.entryCount();
		firstEntry = journal.firstEntry();
		mining = journal.miningCount();
		firstMining = journal.firstMining();
		changes = nowChanges;
		typed = nowTyped;
		keyLoot = nowKeyLoot;
		builtRange = range;
		builtAt = now;
		List<SessionSummary> sessions = JournalStats.sessions(journal.entries(), journal.mining(0), journal.breaks());
		numbers = learn(range.sessions(sessions, now), nowTyped, journal.entries());
		PriceRules rules = Surveyor.MONEY.rules();
		if (rules != null) numbers = withKeyLoot(numbers, rules);
		guide = run(numbers);
	}

	public static YourNumbers learn(List<SessionSummary> inRange, Map<String, Double> typed, List<JournalEntry> allTime) {
		Patches.Patch patch = Patches.defaults().newest();
		PriceRules rules = Surveyor.MONEY.rules();
		return Learner.learn(new Learner.Input(inRange, Surveyor.MONEY::value, Surveyor.MONEY::value, typed,
				patch == null ? 0 : patch.startMillis(), TextPatterns.defaults(), Surveyor.fiestaState(),
				rules == null ? null : rules.sell(GLOSSY), allTime), GameData.defaults());
	}

	// null = no prices yet. numbers w/ the key loot already picked (withKeyLoot)
	public static ShaftModel.Guide run(YourNumbers numbers) {
		PriceRules rules = Surveyor.MONEY.rules();
		if (rules == null) return null;
		Map<String, Double> prices = new HashMap<>();
		for (GameData.Gem gem : GameData.defaults().gems()) {
			Double perFine = rules.gemPerFine(gem.name());
			if (perFine != null) prices.put(gem.code(), perFine);
		}
		if (prices.isEmpty()) return null;
		Map<String, Double> keys = new HashMap<>();
		for (CorpseType type : List.of(CorpseType.UMBER, CorpseType.TUNGSTEN)) {
			Double key = rules.key(CorpseType.key(type.label()));
			if (key != null) keys.put(type.label(), key);
		}
		return ShaftModel.run(numbers, prices, rules.campfireCost(), keys, GameData.defaults());
	}

	// the key loot setting picks the wiki table, ur own average or none. typed always wins
	static YourNumbers withKeyLoot(YourNumbers numbers, PriceRules rules) {
		YourNumbers.Num own = numbers.num(NumberId.KEY_LOOT);
		if (own.source() == YourNumbers.Source.SET) return numbers;
		KeyLoot choice = Surveyor.SETTINGS.get().calculator().keyLoot();
		if (choice == KeyLoot.OWN && own.source() == YourNumbers.Source.TRACKED) return numbers;
		double value = choice == KeyLoot.PRISTINE_ONLY ? 0 : wiki(rules, numbers.get(NumberId.EXTRA_ROLL));
		Map<NumberId, YourNumbers.Num> map = new EnumMap<>(numbers.numbers());
		map.put(NumberId.KEY_LOOT, new YourNumbers.Num(value, YourNumbers.Source.CALCULATED, own.tracked(), own.basis(), own.basisText()));
		return new YourNumbers(map, numbers.spawnGem(), numbers.fiesta());
	}

	// gems + crystals by the gem tier + crystal settings, like corpse loot in a shaft. the rest by id
	static double wiki(PriceRules rules, double extraRoll) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(CorpseType.UMBER.label());
		return CorpseLootTable.value(table, row -> {
			Double each = rules.each(row.name());
			return each != null ? each : rules.sell(row.id());
		}, extraRoll).worth();
	}
}
