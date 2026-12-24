package dev.skysurveyor.review;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class LiveReviewsTest {
	private static final Path SAVE = OldSaves.ROOT.resolve("0.30.0-alpha.38");

	private final LinkedBlockingQueue<Runnable> client = new LinkedBlockingQueue<>();
	private final LiveSettings settings = new LiveSettings();
	private final LiveMoney money = new LiveMoney(settings, Runnable::run);
	private final LiveReviews reviews = new LiveReviews(client::add, money, settings);
	private final List<SessionSummary> journal = journal();
	private final SessionSummary reviewed = session(1796826246239L);

	@BeforeEach
	void prices(@TempDir Path folder) throws IOException {
		Files.copy(Path.of("src/gametest/resources/seed/prices.json"), folder.resolve("prices.json"));
		settings.start(folder, Runnable::run);
		money.start(folder, "test", Set::of);
	}

	private static List<SessionSummary> journal() {
		return JournalStats.sessions(OldSaves.journal(SAVE), OldSaves.mining(SAVE), OldSaves.breaks(SAVE), Breaks.BREAK_MILLIS, SessionBook.NONE);
	}

	private SessionSummary session(long id) {
		return journal.stream().filter(session -> session.id() == id).findFirst().orElseThrow();
	}

	private void land() throws InterruptedException {
		client.poll(30, TimeUnit.SECONDS).run();
	}

	@Test
	void aReviewIsKeptUntilTheJournalChanges() throws InterruptedException {
		assertNull(reviews.of(reviewed, journal));
		assertNull(reviews.of(reviewed, journal));
		land();
		assertEquals(1, reviews.version());
		SessionReview first = assertInstanceOf(Reviewed.class, reviews.of(reviewed, journal));
		assertSame(first, reviews.of(reviewed, List.copyOf(journal)));

		List<SessionSummary> shorter = journal.subList(0, journal.indexOf(reviewed) + 1);
		assertSame(first, reviews.of(reviewed, shorter), "the last one stays until the new one is there");
		land();
		assertEquals(2, reviews.version());
		assertInstanceOf(NotEnough.class, reviews.of(reviewed, shorter));
	}

	@Test
	void anotherBandIsAnotherReview() throws InterruptedException {
		reviews.of(reviewed, journal);
		land();
		SessionReview before = reviews.of(reviewed, journal);
		settings.change(s -> s.withCalculator(s.calculator().withTyped(NumberId.CLOSE_CALL.key(), 1e9)));
		reviews.of(reviewed, journal);
		land();
		Reviewed after = assertInstanceOf(Reviewed.class, reviews.of(reviewed, journal));
		assertNotSame(before, after);
		assertEquals(0, after.lines().get(Line.CHOICE), 1);
	}

	@Test
	void onlyTheLastSessionWaits() throws InterruptedException {
		SessionSummary last = session(1796242124531L);
		reviews.of(reviewed, journal);
		reviews.of(session(1796329097208L), journal);
		reviews.of(last, journal);
		land();
		land();
		assertInstanceOf(Reviewed.class, reviews.of(last, journal));
		assertEquals(2, reviews.version());
	}

	@Test
	void backToTheOneThatIsRunningLeavesNothingWaiting() throws InterruptedException {
		reviews.of(reviewed, journal);
		reviews.of(session(1796329097208L), journal);
		reviews.of(reviewed, journal);
		land();
		assertNull(client.poll(200, TimeUnit.MILLISECONDS));
	}

	@Test
	void aShortSessionSaysNothing() throws InterruptedException {
		SessionSummary shortest = session(1796678645123L);
		reviews.of(shortest, journal);
		land();
		assertNull(reviews.of(shortest, journal));
		assertEquals(0, client.size());
	}

	@Test
	void anAskedReviewIsNotDroppedForAnotherSession() throws InterruptedException {
		SessionSummary ended = session(1796242124531L);
		reviews.of(reviewed, journal);
		CompletableFuture<SessionReview> answer = reviews.ask(ended, journal);
		reviews.of(session(1796329097208L), journal);
		land();
		assertFalse(answer.isDone());
		land();
		assertInstanceOf(Reviewed.class, answer.getNow(null));
		assertSame(answer.getNow(null), reviews.of(ended, journal), "the page shows the same one");
		land();
		assertEquals(3, reviews.version());
		assertInstanceOf(Reviewed.class, reviews.of(session(1796329097208L), journal));
	}

	@Test
	void askingNeverGivesTheReviewFromBefore() throws InterruptedException {
		reviews.of(reviewed, journal);
		land();
		assertInstanceOf(Reviewed.class, reviews.ask(reviewed, journal).getNow(null), "kept and still right");
		CompletableFuture<SessionReview> answer = reviews.ask(reviewed, journal.subList(0, journal.indexOf(reviewed) + 1));
		assertFalse(answer.isDone());
		land();
		assertInstanceOf(NotEnough.class, answer.getNow(null));
	}

	@Test
	void aChangeWhileWaitingIsNotInTheAnswer() throws InterruptedException {
		SessionSummary ended = session(1796242124531L);
		double perHour = money.sessionMoney().of(ended).perHour();
		reviews.of(reviewed, journal);
		CompletableFuture<SessionReview> answer = reviews.ask(ended, journal);
		settings.change(s -> s.withMoney(s.money().withOldShafts(MoneySettings.OldShafts.TODAY)));
		assertNotEquals(perHour, money.sessionMoney().of(ended).perHour(), 1);
		land();
		land();
		assertEquals(perHour, assertInstanceOf(Reviewed.class, answer.getNow(null)).perHour(), 1);
	}

	@Test
	void askingForTheOneThatIsRunningIsOneReview() throws InterruptedException {
		reviews.of(reviewed, journal);
		CompletableFuture<SessionReview> answer = reviews.ask(reviewed, journal);
		land();
		assertInstanceOf(Reviewed.class, answer.getNow(null));
		assertNull(client.poll(200, TimeUnit.MILLISECONDS));
	}

	@Test
	void aLateReviewIsNotTheAnswer() throws Exception {
		CompletableFuture<SessionReview> answer = reviews.ask(reviewed, journal);
		List<SessionReview> printed = new ArrayList<>();
		answer.thenAccept(printed::add);
		assertNull(answer.get(5, TimeUnit.SECONDS));
		land();
		assertEquals(1, printed.size(), "said once");
		assertNull(printed.getFirst());
		assertInstanceOf(Reviewed.class, reviews.of(reviewed, journal));
	}
}
