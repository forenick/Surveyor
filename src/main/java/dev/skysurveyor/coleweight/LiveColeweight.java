package dev.skysurveyor.coleweight;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.skills.LiveSkills;
import dev.skysurveyor.util.Net;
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
	private Weights weights = Weights.defaults();
	private WeightBoard ownFrom;
	private WeightBoard.Row own;
	private final Kept inShaft = new Kept();
	private final Kept inSession = new Kept();
	private final Kept gained = new Kept();
	private final Kept pace = new Kept();

	public LiveColeweight(JournalRun journal, LiveSkills skills, LiveSettings settings, Supplier<Shaft> shaft, Supplier<String> name) {
		this.journal = journal;
		this.skills = skills;
		this.settings = settings;
		this.shaft = shaft;
		this.name = name;
	}

	public void start(Path folder, String version) {
		feed = new BoardFeed(() -> RemoteText.get(BoardFeed.source(Net.OWN_SERVER), version, MAX_BYTES), folder.resolve(BoardFeed.CACHE),
				task -> Threads.daemon("Surveyor Coleweight").newThread(task).start());
	}

	public boolean on() {
		return settings.get().skills().isColeweightList();
	}

	// for as long as something on screen needs the list
	public void wanted() {
		if (on() && feed != null) feed.wanted(System.currentTimeMillis());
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
			weights = Weights.of(board.costs());
		}
		return weights;
	}

	public double session(SessionSummary session) {
		return weights().session(session.entries(), session.mining(), skills.session(session.id()));
	}

	// the running one, with the shaft you're in
	public double session(long id, List<JournalEntry> shafts, List<MiningEntry> mined) {
		Weights by = weights();
		Long xp = skills.session(id);
		return inSession.get(() -> by.session(shafts, mined, null), by, shafts, mined) + (xp == null ? 0 : by.xp(xp)) + inShaft();
	}

	private double inShaft() {
		Shaft now = shaft.get();
		if (now == null) return 0;
		Weights by = weights();
		return inShaft.get(() -> by.shaft(JournalEntry.of(now, 0, null, TextPatterns.defaults())), by, now, now.version());
	}

	// null = not on the list
	public Standing standing() {
		WeightBoard board = board();
		WeightBoard.Row own = board == null ? null : own(board);
		if (own == null) return null;
		Weights by = weights();
		long since = own.since();
		double mined = gained.get(() -> by.session(journal.allEntries().stream().filter(e -> e.endedAt() >= since).toList(),
				journal.allMining().stream().filter(e -> e.at() >= since).toList(), null),
				by, since, journal.entryCount(), journal.miningCount(), journal.views());
		return Standing.of(board, own, mined + by.xp(skills.since(since)) + inShaft(), pace());
	}

	private WeightBoard.Row own(WeightBoard board) {
		if (board != ownFrom) {
			ownFrom = board;
			own = board.find(name.get());
		}
		return own;
	}

	// Coleweight an hour over your last sessions, null before the first one
	public Double pace() {
		Weights by = weights();
		double perHour = pace.get(() -> {
			List<SessionSummary> last = journal.sessions().stream().limit(PACE_SESSIONS).toList();
			Double rate = JournalStats.perHour(last.stream().mapToDouble(this::session).sum(), last.stream().mapToLong(SessionSummary::rateMillis).sum());
			return rate == null ? 0 : rate;
		}, by, journal.entryCount(), journal.views());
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
