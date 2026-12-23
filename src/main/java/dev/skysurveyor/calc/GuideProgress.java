package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.mining.Efficiency;

public record GuideProgress(int spawns, boolean spawnsIn, int mined, boolean minedIn, int shafts, boolean shaftsIn) {
	public static final GuideProgress DONE = new GuideProgress(Learner.MIN_SPAWNS, true, 1, true, Learner.MIN_SHAFTS, true);
	public static final String TITLE = "Starting values";

	public static GuideProgress of(Learner.Input in, YourNumbers numbers, GameData data) {
		List<JournalEntry> range = in.teaching(StatsRange.flat(in.sessions(), SessionSummary::entries));
		List<JournalEntry> allTime = in.allTime() == null ? range : in.teaching(in.allTime());
		int mined = (int) allTime.stream().filter(entry -> Learner.mined(entry, data)).count();
		int shafts = (int) allTime.stream().filter(Learner::showedCorpses).count();
		boolean odds = shafts >= Learner.MIN_SHAFTS
				|| numbers.num(NumberId.EXTRA_CORPSE).source() == Source.SET && numbers.num(NumberId.LAPIS_SHARE).source() == Source.SET;
		return new GuideProgress(spawns(in, numbers), numbers.ownSpawns(), mined, numbers.ownPace(), shafts, odds);
	}

	private static int spawns(Learner.Input in, YourNumbers numbers) {
		int timed = Learner.timedSpawns(in);
		int coined = Learner.coinSpawns(in, numbers.fiesta());
		boolean time = numbers.num(NumberId.SPAWN).source() != Source.START;
		boolean coins = numbers.num(NumberId.COINS_PER_SPAWN).source() != Source.START;
		return time == coins ? Math.min(timed, coined) : time ? coined : timed;
	}

	public boolean shows() {
		return !spawnsIn || !minedIn || !shaftsIn;
	}

	public String line() {
		List<String> missing = new ArrayList<>();
		if (!spawnsIn) missing.add(spawnCount());
		if (!minedIn) missing.add(minedCount());
		if (!shaftsIn) missing.add(shaftCount());
		return "§7Starting values until yours are in: §f" + String.join("§7, §f", missing);
	}

	public List<String> hover() {
		long minutes = Efficiency.RECORD_MILLIS / 60_000;
		return List.of("§f" + TITLE,
				"§7Part of the list runs on general numbers",
				"§7until enough of your own is tracked",
				"§7Spawn numbers: " + state(spawnsIn, spawns >= Learner.MIN_SPAWNS, spawnCount()),
				"§7Mining numbers: " + state(minedIn, mined > 0, minedCount()),
				"§7Corpse odds: " + state(shaftsIn, shafts >= Learner.MIN_SHAFTS, shaftCount()),
				"§8Spawns count per Fiesta state, in the range at the top",
				"§8A mined shaft is " + minutes + " minutes on its own gem",
				"§8No colours or verdicts until spawns and mining are in",
				"§8Typing your own number counts too");
	}

	private static String state(boolean in, boolean tracked, String count) {
		if (!in) return "§f" + count;
		return tracked ? Mark.TRACKED.line() : Mark.SET.line();
	}

	private String spawnCount() {
		return Math.min(spawns, Learner.MIN_SPAWNS) + " of " + Learner.MIN_SPAWNS + " spawns";
	}

	private String minedCount() {
		// not the mined count: a shaft from before the newest patch teaches no ticks, it'd read 1 of 1 and still wait
		return (minedIn ? 1 : 0) + " of 1 mined shaft";
	}

	private String shaftCount() {
		return Math.min(shafts, Learner.MIN_SHAFTS) + " of " + Learner.MIN_SHAFTS + " shafts";
	}
}
