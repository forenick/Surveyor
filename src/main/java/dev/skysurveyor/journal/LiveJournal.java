package dev.skysurveyor.journal;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.review.LiveReviews;
import dev.skysurveyor.review.ReviewText;
import dev.skysurveyor.review.SessionReview;
import dev.skysurveyor.settings.DevSettings;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.SummarySettings;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Listeners;
import dev.skysurveyor.util.SmallFile;
import dev.skysurveyor.util.Threads;

public final class LiveJournal {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private final JournalRun run;
	private final PriceCheck priceCheck = new PriceCheck();
	private final FirstRunHint firstRun = new FirstRunHint();
	private final LiveMoney money;
	private final LiveSettings settings;
	private final LiveReviews reviews;
	private final ExecutorService io = Threads.single("Surveyor journal");
	private final Saved<JournalEntry> saved = new Saved<>();
	private final Saved<MiningEntry> savedMining = new Saved<>();
	// only written so far: no screen reads the islands without shafts yet
	private final Saved<MiningEntry> savedElsewhere = new Saved<>();
	private final Saved<StashEntry> savedStash = new Saved<>();
	private final Saved<BreakEntry> savedBreaks = new Saved<>();
	private Consumer<ToastText> toasts = text -> {
	};
	private final Listeners<JournalEntry> entryListeners = new Listeners<>("entry listener");
	private Path archivedFile;
	// false = the file is broken and couldn't be moved aside, so never write over it
	private volatile boolean canSaveArchived = true;
	private Path sessionsFile;
	private boolean sessionsLoaded;
	private volatile boolean canSaveSessions;

	public LiveJournal(BooleanSupplier inMiningArea, BooleanSupplier inShaft, Supplier<String> elsewherePlace, LiveMoney money, LiveSettings settings,
			LiveReviews reviews) {
		this.money = money;
		this.settings = settings;
		this.reviews = reviews;
		JournalRun.Pricer pricer = new JournalRun.Pricer() {
			@Override
			public JournalEntry withPrices(JournalEntry entry) {
				return money.withPrices(entry);
			}

			@Override
			public MiningEntry withPrices(MiningEntry entry) {
				return money.withPrices(entry);
			}
		};
		JournalRun.Output output = new JournalRun.Output() {
			@Override
			public void onShaft(JournalEntry entry) {
				onEntry(entry);
			}

			@Override
			public void onMining(MiningEntry entry) {
				savedMining.append(entry);
				money.refresh();
			}

			@Override
			public void onElsewhere(MiningEntry entry) {
				savedElsewhere.append(entry);
				money.refresh();
			}

			@Override
			public void onStash(StashEntry entry) {
				savedStash.append(entry);
			}

			@Override
			public void onBreak(BreakEntry entry) {
				savedBreaks.append(entry);
			}

			@Override
			public void onArchived(Archived archived) {
				saveArchived(archived);
			}

			@Override
			public void onSessionBook(SessionBook book) {
				saveSessions(book);
			}

			@Override
			public void onSessionEnded(SessionSummary ended) {
				Guard.run("session end summary", () -> sessionEnded(ended));
			}

			@Override
			public void onPauseEnded(boolean shaft, boolean stillPaused) {
				Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(Pauses.endedText(shaft, stillPaused)));
			}
		};
		run = new JournalRun(TextPatterns.defaults(), inMiningArea, inShaft, elsewherePlace, pricer, output, () -> settings.get().journal().tracking());
	}

	public void archive(Archived now) {
		run.archive(now);
		saveArchived(now);
	}

	private void saveArchived(Archived now) {
		Path file = archivedFile;
		if (file == null) return;
		io.execute(() -> {
			if (canSaveArchived) SmallFile.write(file, now.toJson());
		});
	}

	public boolean sessionBook(SessionBook now) {
		if (!sessionsLoaded) return false;
		run.sessionBook(now);
		saveSessions(now);
		return true;
	}

	private void saveSessions(SessionBook now) {
		Path file = sessionsFile;
		if (file == null || !sessionsLoaded) return;
		io.execute(() -> {
			if (canSaveSessions) SmallFile.write(file, now.toJson());
		});
	}

	public JournalRun.End endSession() {
		return run.endSession(System.currentTimeMillis());
	}

	private void sessionEnded(SessionSummary summary) {
		// taken now: prices can change while the review is worked out, and with other rates chat leaves it out
		Worth worth = money.sessionMoney().of(summary);
		Guard.get("session end review", () -> reviews.ask(summary, run.sessions()), () -> CompletableFuture.<SessionReview>completedFuture(null))
				.thenAcceptAsync(review -> Guard.run("session end summary", () -> printEnded(summary, worth, review)), Minecraft.getInstance());
	}

	private static void printEnded(SessionSummary summary, Worth worth, SessionReview review) {
		List<String> reviewed = Guard.get("session end review text", () -> ReviewText.chat(worth.perHour(), review), List::of);
		var chat = Minecraft.getInstance().gui.hud.getChat();
		for (String line : SummaryText.sessionEnded(summary.lengthMillis(), worth.coins(), worth.perHour(), reviewed)) {
			chat.addClientSystemMessage(Component.literal(line));
		}
	}

	public JournalRun run() {
		return run;
	}

	public void onToast(Consumer<ToastText> listener) {
		toasts = listener;
	}

	public void addEntryListener(Consumer<JournalEntry> listener) {
		entryListeners.add(listener);
	}

	public void addEntryListener(String step, Consumer<JournalEntry> listener) {
		entryListeners.add(step, listener);
	}

	public void start(Minecraft client) {
		money.journal(run::allEntries, run::allMining);
		Path folder = DataFolder.in(client.gameDirectory.toPath());
		archivedFile = folder.resolve(Archived.FILE);
		// queued before the lists on the same thread, so archived sessions never flash up
		io.execute(() -> {
			Archived read = SmallFile.read(archivedFile, Archived::fromJson, Archived.NONE, "archived sessions");
			canSaveArchived = read != null;
			Archived loaded = read == null ? Archived.NONE : read;
			if (!loaded.isEmpty()) client.execute(() -> Guard.run("load archived", () -> run.archive(loaded)));
		});
		sessionsFile = folder.resolve(SessionBook.FILE);
		io.execute(() -> {
			SessionBook read = SmallFile.read(sessionsFile, SessionBook::fromJson, SessionBook::toJson, SessionBook.NONE, "session names");
			canSaveSessions = read != null;
			SessionBook loaded = read == null ? SessionBook.NONE : read;
			client.execute(() -> Guard.run("load sessions", () -> {
				// the merge below can save, and saveSessions() does nothing until this is set
				sessionsLoaded = true;
				run.loadedSessionBook(loaded);
			}));
		});
		saved.load(client, new JournalFile(folder.resolve("journal.jsonl"), io), shafts -> {
			run.loadedShafts(shafts);
			money.journalRead();
		});
		savedMining.load(client, new JsonLinesFile<>(folder.resolve("mining.jsonl"), MiningEntry.class, entry -> entry.items() != null, io), mining -> {
			run.loadedMining(mining);
			money.journalRead();
		});
		savedElsewhere.file = new JsonLinesFile<>(folder.resolve("elsewhere.jsonl"), MiningEntry.class, entry -> entry.items() != null, io);
		savedStash.load(client, new JsonLinesFile<>(folder.resolve("stash.jsonl"), StashEntry.class, entry -> entry.grew() > 0, io),
				run::loadedStash);
		savedBreaks.load(client, new JsonLinesFile<>(folder.resolve("breaks.jsonl"), BreakEntry.class, entry -> entry.to() > entry.from(), io),
				run::loadedBreaks);
	}

	public boolean shaftsAllRead() {
		return saved.complete && saved.file.allRead();
	}

	private static final class Saved<T> {
		boolean complete;
		private JsonLinesFile<T> file;

		void load(Minecraft client, JsonLinesFile<T> file, Consumer<List<T>> handIn) {
			this.file = file;
			file.load().thenAccept(loaded -> client.execute(() -> {
				complete = !file.failed();
				LOGGER.info("Loaded {} entries from {}", loaded.size(), file.path());
				Guard.run("load " + file.path().getFileName(), () -> handIn.accept(loaded));
			}));
		}

		void append(T entry) {
			if (file != null) file.append(entry);
		}
	}

	public void onEvent(ShaftEvent event) {
		boolean wasRunning = run.searchRunning();
		long now = System.currentTimeMillis();
		run.onEvent(event, now);
		Guard.run("price check", () -> {
			if (priceCheck.onEvent(event, now)) money.refresh();
		});
		logTimerStart(wasRunning);
	}

	public void onChat(String legacy) {
		run.onChat(legacy, System.currentTimeMillis());
	}

	public void onBlockHit() {
		boolean wasRunning = run.searchRunning();
		long now = System.currentTimeMillis();
		run.onBlockHit(now);
		Guard.run("price check block hit", () -> priceCheck.onBlockHit(now));
		logTimerStart(wasRunning);
	}

	public void tick(boolean atSpawn, boolean flask) {
		run.onTick(atSpawn, flask, System.currentTimeMillis());
	}

	public void onTabList(List<String> lines) {
		run.onTabList(lines, System.currentTimeMillis());
	}

	public void onEffects(Set<String> running) {
		run.onEffects(running);
	}

	public void onElection(JsonObject json) {
		run.onElection(json, System.currentTimeMillis());
	}

	public Boolean togglePause() {
		return run.togglePause(System.currentTimeMillis());
	}

	public void onTick(boolean inMines, boolean inPlace) {
		if (firstRun.check(inMines, saved.complete, run.entryCount())) {
			Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(FirstRunHint.TEXT));
		}
		if (firstRun.checkLog(inMines || inPlace, saved.complete, run.entryCount())
				&& settings.get().dev().autoRecord() == DevSettings.AutoRecord.MINING_AREAS) {
			Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(FirstRunHint.RECORDING));
		}
	}

	public void onBlockBreak(String block, int ticks, boolean clean, List<String> gone) {
		run.onBlockBreak(block, ticks, clean, gone, System.currentTimeMillis());
	}

	public void onStillMining() {
		run.onStillMining(System.currentTimeMillis());
	}

	public void onWorldChange(long now) {
		run.onWorldChange(now);
	}

	private void logTimerStart(boolean wasRunning) {
		if (!wasRunning && run.searchRunning()) LOGGER.info("Spawn timer started");
	}

	private List<JsonLinesFile<?>> files() {
		List<JsonLinesFile<?>> files = new ArrayList<>();
		for (Saved<?> part : List.of(saved, savedMining, savedElsewhere, savedStash, savedBreaks)) if (part.file != null) files.add(part.file);
		return files;
	}

	public Map<String, Integer> skippedLines() {
		Map<String, Integer> skipped = new LinkedHashMap<>();
		for (JsonLinesFile<?> file : files()) skipped.put(file.path().getFileName().toString(), file.skipped());
		return skipped;
	}

	public int unwrittenLines() {
		return files().stream().mapToInt(JsonLinesFile::unwritten).sum();
	}

	public List<String> unreadFiles() {
		return files().stream().filter(JsonLinesFile::failed).map(file -> file.path().getFileName().toString()).toList();
	}

	public void newSession() {
		run.newSession(System.currentTimeMillis());
	}

	public void close() {
		run.close(System.currentTimeMillis());
		files().forEach(JsonLinesFile::retry);
		io.shutdown();
		try {
			if (!io.awaitTermination(5, TimeUnit.SECONDS)) LOGGER.warn("Journal writes did not finish in time");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void onEntry(JournalEntry entry) {
		saved.append(entry);
		entryListeners.each(entry);
		// said once and never corrected, so not from values that are still being worked out again
		SummarySettings.Show show = settings.get().summary().show();
		if (show.chat()) {
			Guard.run("chat summary", () -> {
				var chat = Minecraft.getInstance().gui.hud.getChat();
				for (String line : SummaryText.lines(entry, run.session(), money.freshValuer().value(entry), money.settings())) {
					chat.addClientSystemMessage(Component.literal(line));
				}
			});
		}
		if (show.toast()) {
			Guard.run("toast", () -> toasts.accept(ToastText.of(entry, run.session(), money.freshValuer().value(entry), money.settings().isIronman())));
		}
	}
}
