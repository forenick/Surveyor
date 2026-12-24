package dev.skysurveyor.review;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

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

	private record Waiting(Asked asked, ReviewSource source, CompletableFuture<SessionReview> answer) {
	}

	// ours: ten times what a journal of 350 shafts takes, and still short enough for a line in chat
	private static final long LONGEST_WAIT_MILLIS = 1000;

	private final ExecutorService worker = Threads.single("Surveyor review");
	private final Executor client;
	private final LiveMoney money;
	private final LiveSettings settings;
	private final Map<Long, Kept> kept = new HashMap<>();
	private Asked running;
	// only the last one that was asked for: going through the sessions fast leaves nothing to catch up with
	private Asked next;
	private final List<Waiting> waiting = new ArrayList<>();
	private int version;

	public LiveReviews(Executor client, LiveMoney money, LiveSettings settings) {
		this.client = client;
		this.money = money;
		this.settings = settings;
	}

	// Reviewed, NotEnough, or null: nothing to say, or not worked out yet. after a change the one from
	// before it stays until the new one is there, so a change that moves no number doesn't make the page jump
	public SessionReview of(SessionSummary session, List<SessionSummary> journal) {
		Asked now = asked(session, journal);
		Kept had = kept.get(session.id());
		if (had == null || !had.asked().equals(now)) {
			if (running == null) start(now, source(now));
			else next = now.equals(running) ? null : now;
		}
		return had == null ? null : had.review();
	}

	// for a caller that asks once: never the review from before a change, and null when it takes too long
	public CompletableFuture<SessionReview> ask(SessionSummary session, List<SessionSummary> journal) {
		Asked now = asked(session, journal);
		Kept had = kept.get(session.id());
		if (had != null && had.asked().equals(now)) return CompletableFuture.completedFuture(had.review());
		// the source is made now, its turn can come after a price change
		Waiting question = new Waiting(now, source(now), new CompletableFuture<>());
		waiting.add(question);
		if (running == null) start(now, question.source());
		return question.answer().completeOnTimeout(null, LONGEST_WAIT_MILLIS, TimeUnit.MILLISECONDS);
	}

	private Asked asked(SessionSummary session, List<SessionSummary> journal) {
		double yellowUpTo = settings.get().calculator().typedOr(NumberId.CLOSE_CALL, GameData.defaults().start(NumberId.CLOSE_CALL.key()));
		return new Asked(session, journal, money.changes(), yellowUpTo);
	}

	private ReviewSource source(Asked asked) {
		return money.reviewSource(asked.yellowUpTo());
	}

	// goes up when a new one is there
	public int version() {
		return version;
	}

	private void start(Asked asked, ReviewSource source) {
		running = asked;
		if (asked.equals(next)) next = null;
		CompletableFuture.supplyAsync(() -> Guard.get("session review", () -> worthShowing(source.review(asked.session(), asked.journal())), () -> null), worker)
				.whenComplete((review, error) -> client.execute(() -> Guard.run("session review landed", () -> land(asked, review))));
	}

	private void land(Asked asked, SessionReview review) {
		running = null;
		kept.put(asked.session().id(), new Kept(asked, review));
		version++;
		List<Waiting> answered = waiting.stream().filter(question -> question.asked().equals(asked)).toList();
		waiting.removeAll(answered);
		if (!waiting.isEmpty()) start(waiting.getFirst().asked(), waiting.getFirst().source());
		else if (next != null) start(next, source(next));
		answered.forEach(question -> question.answer().complete(review));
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
