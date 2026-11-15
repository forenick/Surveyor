package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.SummarySettings;
import dev.skysurveyor.util.DataFolder;

// summary only goes to local chat or a toast, nothing sent to the server
public final class LiveJournal {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private final Journal journal;
	private final OutsideMining outside;
	private final Stash stash;
	private final PriceCheck priceCheck = new PriceCheck();
	private final Breaks breaks;
	private final LiveMoney money;
	private final LiveSettings settings;
	// client thread only
	private final List<JournalEntry> entries = new ArrayList<>();
	private JournalFile file;
	// client thread only
	private final List<MiningEntry> mining = new ArrayList<>();
	private JsonLinesFile<MiningEntry> miningFile;
	// client thread only
	private final List<StashEntry> stashed = new ArrayList<>();
	private JsonLinesFile<StashEntry> stashFile;
	// client thread only
	private final List<BreakEntry> paused = new ArrayList<>();
	private JsonLinesFile<BreakEntry> breaksFile;
	private Consumer<ToastText> toasts = text -> {
	};
	private final List<Consumer<JournalEntry>> entryListeners = new ArrayList<>();

	public LiveJournal(BooleanSupplier inMiningArea, LiveMoney money, LiveSettings settings) {
		journal = new Journal(TextPatterns.defaults(), inMiningArea, this::onEntry);
		outside = new OutsideMining(TextPatterns.defaults(), inMiningArea, journal::activeSession, this::onMining);
		stash = new Stash(TextPatterns.defaults(), inMiningArea, journal::activeSession, this::onStash);
		breaks = new Breaks(inMiningArea, journal::activeSession, this::onBreak);
		this.money = money;
		this.settings = settings;
	}

	public void onToast(Consumer<ToastText> listener) {
		toasts = listener;
	}

	public void addEntryListener(Consumer<JournalEntry> listener) {
		entryListeners.add(listener);
	}

	public void start(Minecraft client) {
		file = new JournalFile(DataFolder.in(client.gameDirectory.toPath()).resolve("journal.jsonl"));
		file.load().thenAccept(entries -> client.execute(() -> {
			this.entries.addAll(0, entries);
			journal.resume(this.entries);
			resumeBreaks();
			LOGGER.info("Loaded {} journal entries from {}", entries.size(), file.path());
		}));
		miningFile = new JsonLinesFile<>(file.path().resolveSibling("mining.jsonl"), MiningEntry.class,
				entry -> entry.items() != null, "Surveyor mining", "Mining");
		miningFile.load().thenAccept(entries -> client.execute(() -> {
			mining.addAll(0, entries);
			resumeBreaks();
			LOGGER.info("Loaded {} mining entries from {}", entries.size(), miningFile.path());
		}));
		stashFile = new JsonLinesFile<>(file.path().resolveSibling("stash.jsonl"), StashEntry.class, entry -> entry.grew() > 0,
				"Surveyor stash", "Stash");
		stashFile.load().thenAccept(entries -> client.execute(() -> stashed.addAll(0, entries)));
		breaksFile = new JsonLinesFile<>(file.path().resolveSibling("breaks.jsonl"), BreakEntry.class, entry -> entry.to() > entry.from(),
				"Surveyor breaks", "Breaks");
		breaksFile.load().thenAccept(entries -> client.execute(() -> paused.addAll(0, entries)));
	}

	// a restart mid session is a gap too
	private void resumeBreaks() {
		Journal.Session session = journal.session();
		if (session == null) return;
		long last = -1;
		if (!entries.isEmpty() && entries.getLast().sessionId() == session.id()) last = entries.getLast().endedAt();
		if (!mining.isEmpty() && mining.getLast().sessionId() == session.id()) last = Math.max(last, mining.getLast().at());
		if (last >= 0) breaks.resume(session.id(), last);
	}

	public void onEvent(ShaftEvent event) {
		boolean wasRunning = journal.searchRunning();
		long now = System.currentTimeMillis();
		journal.onEvent(event, now);
		outside.onEvent(event, now);
		stash.onEvent(event, now);
		breaks.onEvent(event, now);
		// prices age in a long shaft too
		if (priceCheck.onEvent(event, now)) money.refresh();
		logTimerStart(wasRunning);
	}

	public void onChat(String legacy) {
		stash.onChat(System.currentTimeMillis(), legacy);
	}

	public void onBlockHit() {
		boolean wasRunning = journal.searchRunning();
		long now = System.currentTimeMillis();
		journal.onBlockHit(now);
		outside.onBlockHit(now);
		stash.onBlockHit(now);
		priceCheck.onBlockHit(now);
		breaks.onBlockHit(now);
		logTimerStart(wasRunning);
	}

	public void onWorldChange() {
		outside.onWorldChange(System.currentTimeMillis());
	}

	private void logTimerStart(boolean wasRunning) {
		if (!wasRunning && journal.searchRunning()) LOGGER.info("Spawn timer started");
	}

	// only goes up, change = new entries. client thread only
	public int entryCount() {
		return entries.size();
	}

	public List<JournalEntry> entries() {
		return List.copyOf(entries);
	}

	public List<JournalEntry> entries(int from) {
		return List.copyOf(entries.subList(from, entries.size()));
	}

	// changes when the file loads (loaded entries go in front). client thread only
	public JournalEntry firstEntry() {
		return entries.isEmpty() ? null : entries.getFirst();
	}

	// new object on every change
	public Journal.Session activeSession(long now) {
		return journal.activeSession(now);
	}

	public List<JournalEntry> sessionEntries(Journal.Session session) {
		if (session == null) return List.of();
		int first = entries.size();
		while (first > 0 && entries.get(first - 1).sessionId() == session.id()) first--;
		return List.copyOf(entries.subList(first, entries.size()));
	}

	// only goes up, change = new entries. client thread only
	public int miningCount() {
		return mining.size();
	}

	public List<MiningEntry> mining(int from) {
		return List.copyOf(mining.subList(from, mining.size()));
	}

	// changes when the file loads (loaded entries go in front). client thread only
	public MiningEntry firstMining() {
		return mining.isEmpty() ? null : mining.getFirst();
	}

	public List<MiningEntry> sessionMining(Journal.Session session) {
		if (session == null) return List.of();
		int first = mining.size();
		while (first > 0 && mining.get(first - 1).sessionId() == session.id()) first--;
		return List.copyOf(mining.subList(first, mining.size()));
	}

	// items that went to the material stash in that session. client thread only
	public long stashed(long sessionId) {
		return Stash.grew(stashed, sessionId);
	}

	public List<BreakEntry> breaks() {
		return List.copyOf(paused);
	}

	// saved + the one going on now, for live rates. client thread only
	public List<BreakEntry> sessionBreaks(Journal.Session session, long now) {
		if (session == null) return List.of();
		List<BreakEntry> list = new ArrayList<>();
		for (BreakEntry entry : paused) if (entry.sessionId() == session.id()) list.add(entry);
		BreakEntry current = breaks.current(now);
		if (current != null && current.sessionId() == session.id()) list.add(current);
		return list;
	}

	public Long spawnTimerMillis(long now) {
		return journal.spawnTimerMillis(now);
	}

	public void newSession() {
		journal.newSession(System.currentTimeMillis());
	}

	public void close() {
		if (file != null) file.close();
		if (miningFile != null) miningFile.close();
		if (stashFile != null) stashFile.close();
		if (breaksFile != null) breaksFile.close();
	}

	// keeps prices fresh while mining, fetches only whats stale
	private void onMining(MiningEntry found) {
		MiningEntry entry = money.withPrices(found);
		mining.add(entry);
		if (miningFile != null) miningFile.append(entry);
		money.refresh();
	}

	private void onBreak(BreakEntry entry) {
		paused.add(entry);
		if (breaksFile != null) breaksFile.append(entry);
	}

	private void onStash(StashEntry entry) {
		stashed.add(entry);
		if (stashFile != null) stashFile.append(entry);
	}

	private void onEntry(JournalEntry finished) {
		JournalEntry entry = money.withPrices(finished);
		entries.add(entry);
		if (file != null) file.append(entry);
		entryListeners.forEach(listener -> listener.accept(entry));
		SummarySettings.Show show = settings.get().summary().show();
		if (show.chat()) {
			var chat = Minecraft.getInstance().gui.hud.getChat();
			for (String line : SummaryText.lines(entry, journal.session(), money.value(entry), money.settings())) {
				chat.addClientSystemMessage(Component.literal(line));
			}
		}
		if (show.toast()) toasts.accept(ToastText.of(entry, journal.session(), money.value(entry), money.settings().isIronman()));
	}
}
