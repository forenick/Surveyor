package dev.skysurveyor.gametest;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;

import io.wispforest.owo.ui.component.LabelComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

// a session against the usual one. the seeded journal is from before mining was measured, so this has a newer one
final class ReviewShots {
	private static final Path JOURNAL = Path.of("skysurveyor", "review");
	static final long UNDER = 1796915276014L;
	static final long ABOVE = 1796242124531L;
	private static final long NOT_ENOUGH = 1796756929018L;

	// at the end of the heading's row
	private static final Finder INFO = child(up(r -> search(r, c -> c instanceof LabelComponent label && label.text().getString().endsWith(" usual")), 1), -1);

	private ReviewShots() {
	}

	static void perScale(ClientGameTestContext context, int scale) {
		onJournal(context, () -> shoot(context, scale, "-scale" + scale));
	}

	static void onJournal(ClientGameTestContext context, Runnable shots) {
		List<JournalEntry> shafts = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		List<MiningEntry> mining = context.computeOnClient(mc -> List.copyOf(TestJournal.shownMining()));
		List<BreakEntry> breaks = context.computeOnClient(mc -> List.copyOf(TestJournal.<BreakEntry>journalList("shownBreaks")));
		useJournal(context, new JournalFile(JOURNAL.resolve("journal.jsonl"), Runnable::run).load().join(),
				lines("mining.jsonl", MiningEntry.class, e -> e.items() != null), lines("breaks.jsonl", BreakEntry.class, e -> e.to() > e.from()));
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		shots.run();
		useJournal(context, shafts, mining, breaks);
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
	}

	private static void shoot(ClientGameTestContext context, int scale, String end) {
		open(context, UNDER);
		if (scale > 2) {
			context.waitFor(mc -> Surveyor.REVIEWS.version() > 0, 100);
			shot(context, "ui-review-strip" + end);
			clickButton(context, "Details");
		}
		waitFor(context, "Unexplained");
		shot(context, "ui-review-under" + end);
		hover(context, label("Your play"), "Your play");
		shot(context, "ui-review-play" + end);
		hover(context, label("Unexplained"), "Unexplained");
		shot(context, "ui-review-unexplained" + end);
		click(context, INFO, "info icon");
		context.waitTicks(3);
		shot(context, "ui-review-usual" + end);
		click(context, INFO, "info icon");
		open(context, ABOVE);
		waitFor(context, "Unexplained");
		shot(context, "ui-review-above" + end);
		open(context, NOT_ENOUGH);
		waitFor(context, "Against your usual");
		shot(context, "ui-review-not-enough" + end);
		if (scale > 2) clickButton(context, "Details");
	}

	static void open(ClientGameTestContext context, long id) {
		context.runOnClient(mc -> ((SurveyorScreen) mc.gui.screen()).openSession(sessions().stream().filter(s -> s.id() == id).findFirst().orElseThrow()));
		context.waitTicks(3);
	}

	// it's worked out on another thread
	private static void waitFor(ClientGameTestContext context, String text) {
		context.waitFor(mc -> label(text).find(root(mc)) != null, 100);
	}

	private static <T> List<T> lines(String file, Class<T> type, Predicate<T> complete) {
		return new JsonLinesFile<>(JOURNAL.resolve(file), type, complete, Runnable::run).load().join();
	}

	private static void useJournal(ClientGameTestContext context, List<JournalEntry> shafts, List<MiningEntry> mining, List<BreakEntry> breaks) {
		context.runOnClient(mc -> {
			swap(TestJournal.shownMining(), mining);
			swap(TestJournal.journalList("shownBreaks"), breaks);
			TestJournal.showShafts(shafts);
		});
	}

	private static <T> void swap(List<T> shown, List<T> with) {
		shown.clear();
		shown.addAll(with);
	}
}
