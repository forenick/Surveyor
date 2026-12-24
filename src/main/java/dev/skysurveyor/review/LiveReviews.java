package dev.skysurveyor.review;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;

import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Threads;

// a review values every earlier shaft again, too slow for the client thread, so a worker does it once
public final class LiveReviews {
	private record Asked(SessionSummary session, List<SessionSummary> journal, int money, double yellowUpTo) {
	}

	private record Kept(Asked asked, SessionReview review) {
	}

	private final ExecutorService worker = Threads.single("Surveyor review");
	private final Executor client;
	private final LiveMoney money;
	private final LiveSettings settings;
	private final Map<Long, Kept> kept = new HashMap<>();
	private Asked running;
	// only the last one that was asked for: going through the sessions fast leaves nothing to catch up with
	private Asked next;
	private int version;

	public LiveReviews(Executor client, LiveMoney money, LiveSettings settings) {
		this.client = client;
		this.money = money;
		this.settings = settings;
	}

	// Reviewed, NotEnough, or null: nothing to say, or not worked out yet. after a change the one from
	// before it stays until the new one is there, else the page would jump twice
	public SessionReview of(SessionSummary session, List<SessionSummary> journal) {
		double yellowUpTo = settings.get().calculator().typedOr(NumberId.CLOSE_CALL, GameData.defaults().start(NumberId.CLOSE_CALL.key()));
		Asked now = new Asked(session, journal, money.changes(), yellowUpTo);
		Kept had = kept.get(session.id());
		if (had == null || !had.asked().equals(now)) ask(now);
		return had == null ? null : had.review();
	}

	// goes up when a new one is there
	public int version() {
		return version;
	}

	private void ask(Asked asked) {
		if (running != null) {
			next = asked.equals(running) ? null : asked;
			return;
		}
		ReviewSource source = money.reviewSource(asked.yellowUpTo());
		running = asked;
		CompletableFuture.supplyAsync(() -> Guard.get("session review", () -> worthShowing(source.review(asked.session(), asked.journal())), () -> null), worker)
				.whenComplete((review, error) -> client.execute(() -> Guard.run("session review landed", () -> land(asked, review))));
	}

	private void land(Asked asked, SessionReview review) {
		running = null;
		kept.put(asked.session().id(), new Kept(asked, review));
		version++;
		if (next == null) return;
		Asked then = next;
		next = null;
		ask(then);
	}

	// without a known Fiesta state the usual could be any session, with or without one
	private static SessionReview worthShowing(SessionReview review) {
		return switch (review) {
			case Reviewed r when r.state() != null -> r;
			case NotEnough n when n.state() != null -> n;
			default -> null;
		};
	}
}
