package dev.skysurveyor.coleweight;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.skills.LiveSkills;
import dev.skysurveyor.util.RemoteText;
import dev.skysurveyor.util.Threads;

public final class LiveColeweight {
	private static final int MAX_BYTES = 2 * 1024 * 1024;
	private static final int PACE_SESSIONS = 5;

	private final JournalRun journal;
	private final LiveSkills skills;
	private final LiveSettings settings;
	private final Supplier<Shaft> shaft;
	private final Supplier<String> name;
	private BoardFeed feed;
	private WeightBoard weighed;
	private Weights weights = new Weights(Map.of());
	private WeightBoard ownFrom;
	private WeightBoard.Row ownRow;
	private final Kept shaftKept = new Kept();
	private final Kept sessionKept = new Kept();
	private final Kept gainedKept = new Kept();
	private final Kept paceKept = new Kept();

	public LiveColeweight(JournalRun journal, LiveSkills skills, LiveSettings settings, Supplier<Shaft> shaft, Supplier<String> name) {
		this.journal = journal;
		this.skills = skills;
		this.settings = settings;
		this.shaft = shaft;
		this.name = name;
	}

	public void start(Path folder, String version) {
		feed = new BoardFeed(() -> RemoteText.get(BoardFeed.LIST, version, MAX_BYTES), folder.resolve(BoardFeed.CACHE),
				task -> Threads.daemon("Surveyor Coleweight").newThread(task).start());
	}

	public boolean on() {
		return settings.get().skills().isColeweightList();
	}

	// for as long as something on screen needs the list
	public void wanted() {
		// the setting reads as on until the file is read, and someone may have turned it off
		if (on() && settings.skillsReadCleanly() && feed != null) feed.wanted(System.currentTimeMillis());
	}

	public WeightBoard board() {
		return on() && feed != null ? feed.board() : null;
	}

	public boolean failed() {
		return feed != null && feed.failed();
	}

	public String name() {
		return name.get();
	}

	private Weights weights() {
		WeightBoard board = board();
		if (board != null && board != weighed) {
			weighed = board;
			weights = new Weights(board.costs());
		}
		return weights;
	}

	public double session(SessionSummary session) {
		return weights().session(session.entries(), session.mining()) + xp(session.id());
	}

	// the running one, with the shaft you're in
	public double session(long id, List<JournalEntry> shafts, List<MiningEntry> mined) {
		Weights by = weights();
		return sessionKept.get(() -> by.session(shafts, mined), by, shafts, mined) + xp(id) + inShaft();
	}

	private double xp(long session) {
		Long xp = skills.session(session);
		return xp == null ? 0 : weights().xp(xp);
	}

	private double inShaft() {
		Shaft now = shaft.get();
		if (now == null) return 0;
		Weights by = weights();
		return shaftKept.get(() -> by.shaft(JournalEntry.of(now, 0, null, TextPatterns.defaults())), by, now, now.version());
	}

	// null = not on the list
	public Standing standing() {
		WeightBoard board = board();
		WeightBoard.Row row = board == null ? null : own(board);
		if (row == null) return null;
		Weights by = weights();
		long since = row.since();
		double mined = gainedKept.get(() -> mined(since), by, since, journal.entryCount(), journal.miningCount(), journal.elsewhere().size(), journal.views());
		Shaft now = shaft.get();
		double running = now == null ? 0 : inShaft() * Weights.after(since, now.enteredAt(), System.currentTimeMillis());
		return Standing.of(board, row, mined + by.xp(skills.since(since)) + running, pace());
	}

	private double mined(long since) {
		return weights().since(since, journal.allEntries(), journal.allMining()) + weights().since(since, List.of(), journal.elsewhere());
	}

	public record Counted(double weight, long from) {
	}

	// all of it Surveyor saw, for who isn't on the list. null = nothing yet
	public Counted counted() {
		List<JournalEntry> shafts = journal.allEntries();
		long from = Stream.of(shafts.stream().map(JournalEntry::enteredAt), journal.allMining().stream().map(MiningEntry::at),
				journal.elsewhere().stream().map(MiningEntry::at)).flatMap(times -> times).min(Long::compare).orElse(0L);
		return from == 0 ? null : new Counted(mined(Long.MIN_VALUE) + weights().xp(skills.allTime()) + inShaft(), from);
	}

	// null = no session going on
	public Double thisSession() {
		Journal.Session now = journal.activeSession(System.currentTimeMillis());
		return now == null ? null : session(now.id(), journal.sessionEntries(now), journal.sessionMining(now));
	}

	private WeightBoard.Row own(WeightBoard board) {
		if (board != ownFrom) {
			ownFrom = board;
			ownRow = board.find(name.get());
		}
		return ownRow;
	}

	// Coleweight an hour over your last sessions, null before the first one
	public Double pace() {
		Weights by = weights();
		double perHour = paceKept.get(() -> {
			List<SessionSummary> last = journal.sessions().stream().limit(PACE_SESSIONS).toList();
			Double rate = JournalStats.perHour(last.stream().mapToDouble(this::session).sum(), last.stream().mapToLong(SessionSummary::rateMillis).sum());
			return rate == null ? 0 : rate;
		}, by, journal.entryCount(), journal.miningCount(), journal.breakCount(), journal.views());
		return perHour > 0 ? perHour : null;
	}

	// keeps an answer until one of the objects or numbers it was made from is another one
	private static final class Kept {
		private Object[] from;
		private double value;

		double get(Supplier<Double> work, Object... now) {
			if (from == null || !same(from, now)) {
				value = work.get();
				from = now;
			}
			return value;
		}

		private static boolean same(Object[] a, Object[] b) {
			for (int i = 0; i < a.length; i++) {
				if (a[i] != b[i] && !(a[i] instanceof Number && a[i].equals(b[i]))) return false;
			}
			return true;
		}
	}
}
