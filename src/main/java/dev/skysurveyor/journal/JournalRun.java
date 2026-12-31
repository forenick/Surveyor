package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import java.util.regex.Matcher;

import com.google.gson.JsonObject;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.mining.MiningMeter;
import dev.skysurveyor.mining.MiningNow;
import dev.skysurveyor.util.Guard;

public final class JournalRun {
	public interface Output {
		void onShaft(JournalEntry entry);

		void onMining(MiningEntry entry);

		default void onElsewhere(MiningEntry entry) {
		}

		void onStash(StashEntry entry);

		void onBreak(BreakEntry entry);

		void onPauseEnded(boolean shaft, boolean stillPaused);

		default void onArchived(Archived archived) {
		}

		default void onSessionBook(SessionBook book) {
		}

		default void onSessionEnded(SessionSummary ended) {
		}
	}

	public enum End {
		NONE,
		AFTER_SHAFT,
		ENDED,
		SUMMARY_LATER
	}

	public interface Pricer {
		JournalEntry withPrices(JournalEntry entry);

		MiningEntry withPrices(MiningEntry entry);
	}

	private final Journal journal;
	private final TabListParser tabList;
	private final OutsideMining outside;
	private final Elsewhere elsewhere;
	private final Stash stash;
	private final Breaks breaks;
	private final Pauses pauses;
	private final MiningNow meter;
	private final Fiesta fiesta;
	private final MiningClock dropClock;
	private long transferAt = -1;
	private boolean hitsKnown;
	private final BooleanSupplier inMiningArea;
	private final BooleanSupplier inShaft;
	private final Pricer pricer;
	private final Output output;
	private final Supplier<TrackingTimes> times;
	private final List<JournalEntry> entries = new ArrayList<>();
	private final List<MiningEntry> mining = new ArrayList<>();
	private final List<MiningEntry> minedElsewhere = new ArrayList<>();
	private final List<StashEntry> stashed = new ArrayList<>();
	private final List<BreakEntry> paused = new ArrayList<>();
	private long eventAt;
	private Archived archived = Archived.NONE;
	private SessionBook book = SessionBook.NONE;
	private boolean shaftsLoaded;
	private boolean bookLoaded;
	private final Map<Long, Long> endedBeforeBook = new LinkedHashMap<>();
	private boolean endAfterShaft;
	private SessionSummary ending;
	private long endingBy;
	// without the archived sessions, for the HUD and screens. the lists above keep them, resume needs all
	private final List<JournalEntry> shown = new ArrayList<>();
	private final List<MiningEntry> shownMining = new ArrayList<>();
	private final List<BreakEntry> shownBreaks = new ArrayList<>();
	private int views; // goes up when the archive changes, only then can a count go down

	public JournalRun(TextPatterns patterns, BooleanSupplier inMiningArea, BooleanSupplier inShaft, Supplier<String> elsewherePlace, Pricer pricer,
			Output output, Supplier<TrackingTimes> times) {
		journal = new Journal(patterns, inMiningArea, this::onEntry, () -> times.get().sessionGapMillis());
		tabList = new TabListParser(patterns);
		GameData data = GameData.defaults();
		Predicate<String> gemBlock = block -> data.gemOfBlock(block) != null;
		outside = new OutsideMining(patterns, inMiningArea, journal::activeSession, this::onMining, gemBlock);
		// never both at once: one Sacks message must not be counted in two files
		elsewhere = new Elsewhere(patterns, () -> inMiningArea.getAsBoolean() ? null : elsewherePlace.get(), () -> times.get().sessionGapMillis(),
				this::onElsewhere, gemBlock);
		stash = new Stash(patterns, inMiningArea, journal::activeSession, this::onStash);
		breaks = new Breaks(inMiningArea, journal::activeSession, this::onBreak, () -> times.get().breakMillis());
		pauses = new Pauses(inMiningArea, journal::activeSession, this::onBreak, () -> times.get().pauseMillis());
		meter = new MiningNow(inMiningArea, gemBlock);
		fiesta = new Fiesta(patterns);
		dropClock = new MiningClock(MiningClock.Scope.MINES_OR_SHAFT, inMiningArea);
		this.inMiningArea = inMiningArea;
		this.inShaft = inShaft;
		this.pricer = pricer;
		this.output = output;
		this.times = times;
	}

	public void onEvent(ShaftEvent event, long now) {
		eventAt = now;
		// the journal reads the meter when a shaft ends, so the meter goes first
		Guard.run("mining meter", () -> meter.onEvent(event, now));
		Guard.run("journal", () -> journal.onEvent(event, now));
		Guard.run("outside mining", () -> outside.onEvent(event, now));
		if (event instanceof ShaftEvent.PickaxeAbility) minedHere(now);
		Guard.run("mining elsewhere", () -> elsewhere.onEvent(event, now));
		Guard.run("stash", () -> stash.onEvent(event, now));
		Guard.run("breaks", () -> breaks.onEvent(event, now));
		Guard.run("pause", () -> pauseEnded(pauses.onEvent(event, now), event instanceof ShaftEvent.ShaftEntered));
		Guard.run("fiesta", () -> {
			dropClock.onEvent(event, now);
			if (event instanceof ShaftEvent.StashTransfer) transferAt = now;
			if (event instanceof ShaftEvent.SacksChanged sacks && (inMiningArea.getAsBoolean() || inShaft.getAsBoolean())) {
				fiestaSacks(sacks, now);
			}
			if (event instanceof ShaftEvent.ShaftEntered) fiesta.onShaftEntered();
		});
		// the journal has to save the shaft in this session before the session ends
		if (endAfterShaft && event instanceof ShaftEvent.ShaftLeft) {
			endAfterShaft = false;
			Guard.run("session end", () -> {
				if (journal.activeSession(now) != null) end(now);
			});
		}
		endingCheck(now);
	}

	private void fiestaSacks(ShaftEvent.SacksChanged sacks, long now) {
		long from = OutsideMining.windowStart(sacks, now);
		boolean mined = dropClock.minedSince(from);
		if (transferAt >= 0 && transferAt >= from) return;
		// older game logs have no block hits, there a missing hit says nothing
		if (hitsKnown && !mined) return;
		fiesta.onSacks(now, mined ? from : -1, sacks.added());
	}

	public void onTabList(List<String> lines, long now) {
		fiesta.onTabList(now, lines);
		meter.onColdResistance(coldResistance(lines));
		TabListParser.Pity pity = tabList.pity(lines);
		journal.onPity(pity == null ? -1 : pity.now());
	}

	public void onEffects(Set<String> running) {
		meter.onEffects(running);
	}

	static int coldResistance(List<String> lines) {
		TextPatterns patterns = TextPatterns.defaults();
		for (String line : lines) {
			Matcher m = patterns.match("tab.stat_cold_resistance", TextPatterns.clean(line));
			if (m != null) return (int) TextPatterns.number(m.group("value"));
		}
		return -1;
	}

	// comes from the io thread, Fiesta is synchronized for this
	public void onElection(JsonObject json, long now) {
		fiesta.onElection(now, json);
	}

	public void onChat(String legacy, long now) {
		stash.onChat(now, legacy);
	}

	public void onBlockHit(long now) {
		Guard.run("journal block hit", () -> journal.onBlockHit(now));
		Guard.run("outside mining block hit", () -> outside.onBlockHit(now));
		minedHere(now);
		Guard.run("mining elsewhere block hit", () -> elsewhere.onBlockHit(now));
		hitsKnown = true;
		Guard.run("fiesta block hit", () -> dropClock.onBlockHit(now));
		Guard.run("stash block hit", () -> stash.onBlockHit(now));
		Guard.run("breaks block hit", () -> breaks.onBlockHit(now));
		Guard.run("pause block hit", () -> pauseEnded(pauses.onBlockHit(now), false));
		Guard.run("mining meter block hit", () -> meter.onHit(now));
	}

	public void onBlockBreak(String block, int ticks, boolean clean, List<String> gone, long now) {
		int spread = MiningMeter.spread(block, gone);
		Guard.run("outside mining block break", () -> outside.onBlockBreak(block, spread));
		Guard.run("mining elsewhere block break", () -> elsewhere.onBlockBreak(block, spread));
		meter.onBreak(now, block, ticks, clean, spread);
	}

	// mining in the Dwarven Mines or a shaft in between makes two visits to another island two sessions
	private void minedHere(long now) {
		if (inMiningArea.getAsBoolean() || inShaft.getAsBoolean()) Guard.run("mining elsewhere left", () -> elsewhere.end(now));
	}

	public void onStillMining(long now) {
		meter.onHit(now);
	}

	public void onWorldChange(long now) {
		journal.onWorldChange(now);
		outside.onWorldChange(now);
		Guard.run("mining elsewhere world change", () -> elsewhere.onWorldChange(now));
		meter.onWorldChange();
		endingCheck(now);
	}

	public void onTick(boolean atSpawn, boolean flask, long now) {
		Guard.run("pause tick", () -> {
			pauses.tick(now, atSpawn);
			if (pauses.paused()) journal.keepAlive(now);
		});
		Guard.run("fiesta tick", () -> fiesta.onTick(now, inShaft.getAsBoolean(), flask));
		endingCheck(now);
	}

	public Boolean togglePause(long now) {
		Boolean manual = pauses.toggle(now);
		if (manual == null) return null;
		if (pauses.paused()) journal.keepAlive(now);
		return manual;
	}

	public void newSession(long now) {
		endAfterShaft = false;
		Guard.run("mining elsewhere new session", () -> elsewhere.end(now));
		journal.newSession(now);
	}

	public End endSession(long now) {
		Guard.run("mining elsewhere end", () -> elsewhere.end(now));
		if (journal.inShaft()) {
			endAfterShaft = true;
			return End.AFTER_SHAFT;
		}
		if (journal.activeSession(now) == null) return End.NONE;
		end(now);
		return ending == null ? End.ENDED : End.SUMMARY_LATER;
	}

	private void end(long now) {
		sayEnding();
		// pause and break ask the journal which session is running, so save them before it ends
		Guard.run("pause end", () -> pauses.stop(now));
		Guard.run("break end", () -> {
			BreakEntry idle = breaks.current(now);
			if (idle != null) onBreak(idle);
		});
		Journal.Session ended = journal.endSession(now);
		Guard.run("outside mining end", () -> outside.onSessionEnd(ended, now));
		book = book.withEnded(ended.id(), now);
		if (!bookLoaded) endedBeforeBook.put(ended.id(), now);
		output.onSessionBook(book);
		ending = new SessionSummary(ended.id(), sessionEntries(ended), sessionMining(ended), sessionBreaks(ended, now), times.get().breakMillis(), now);
		endingBy = outside.owedMinedAt() < 0 ? now : outside.owedMinedAt() + Journal.PAUSE_MILLIS;
		endingCheck(now);
	}

	private void endingCheck(long now) {
		if (ending != null && (outside.owedMinedAt() < 0 || now >= endingBy)) sayEnding();
	}

	private void sayEnding() {
		SessionSummary summary = ending;
		if (summary == null) return;
		ending = null;
		output.onSessionEnded(summary);
	}

	public void close(long now) {
		Guard.run("pause close", () -> pauses.stop(now));
	}

	public void loadedShafts(List<JournalEntry> loaded) {
		entries.addAll(0, loaded);
		show();
		shaftsLoaded = true;
		resume();
	}

	public void loadedSessionBook(SessionBook loaded) {
		SessionBook merged = loaded;
		for (Map.Entry<Long, Long> end : endedBeforeBook.entrySet()) merged = merged.withEnded(end.getKey(), end.getValue());
		book = merged;
		bookLoaded = true;
		if (!endedBeforeBook.isEmpty()) output.onSessionBook(book);
		endedBeforeBook.clear();
		resume();
	}

	// an ended session must not resume, and only the session book knows it ended
	private void resume() {
		if (!shaftsLoaded || !bookLoaded) return;
		if (!entries.isEmpty() && book.ended(entries.getLast().sessionId())) return;
		Guard.run("resume journal", () -> Resume.shafts(journal, breaks, entries, mining, paused));
	}

	public void loadedMining(List<MiningEntry> loaded) {
		mining.addAll(0, loaded);
		show();
		Guard.run("resume mining", () -> Resume.activity(journal, breaks, entries, mining, paused));
	}

	public void loadedElsewhere(List<MiningEntry> loaded) {
		minedElsewhere.addAll(0, loaded);
	}

	public void loadedStash(List<StashEntry> loaded) {
		stashed.addAll(0, loaded);
	}

	public void loadedBreaks(List<BreakEntry> loaded) {
		paused.addAll(0, loaded);
		show();
		Guard.run("resume breaks", () -> Resume.activity(journal, breaks, entries, mining, paused));
	}

	public void archive(Archived now) {
		archived = now;
		views++;
		show();
	}

	public Archived archived() {
		return archived;
	}

	public void sessionBook(SessionBook now) {
		book = now;
	}

	public SessionBook sessionBook() {
		return book;
	}

	public int views() {
		return views;
	}

	private void show() {
		shown.clear();
		shownMining.clear();
		shownBreaks.clear();
		for (JournalEntry e : entries) if (!archived.has(e.sessionId())) shown.add(e);
		for (MiningEntry e : mining) if (!archived.has(e.sessionId())) shownMining.add(e);
		for (BreakEntry e : paused) if (!archived.has(e.sessionId())) shownBreaks.add(e);
	}

	private <T> void add(List<T> raw, List<T> shownList, long sessionId, T item) {
		raw.add(item);
		if (!archived.has(sessionId)) {
			shownList.add(item);
			return;
		}
		archive(archived.without(List.of(sessionId)));
		output.onArchived(archived);
	}

	private void pauseEnded(boolean ended, boolean shaft) {
		if (ended) output.onPauseEnded(shaft, pauses.paused());
	}

	private void onMining(MiningEntry found) {
		MiningEntry entry = Guard.get("mining prices", () -> pricer.withPrices(found), () -> found.withPrices(Map.of()));
		add(mining, shownMining, entry.sessionId(), entry);
		output.onMining(entry);
		if (ending != null && ending.id() == entry.sessionId()) {
			List<MiningEntry> all = new ArrayList<>(ending.mining());
			all.add(entry);
			ending = new SessionSummary(ending.id(), ending.entries(), List.copyOf(all), ending.breaks(), ending.breakAfter(), ending.endedAt());
			sayEnding();
		}
	}

	private void onElsewhere(MiningEntry found) {
		MiningEntry entry = Guard.get("mining elsewhere prices", () -> pricer.withPrices(found), () -> found.withPrices(Map.of()));
		minedElsewhere.add(entry);
		output.onElsewhere(entry);
	}

	private void onStash(StashEntry entry) {
		stashed.add(entry);
		output.onStash(entry);
	}

	private void onBreak(BreakEntry entry) {
		add(paused, shownBreaks, entry.sessionId(), entry);
		output.onBreak(entry);
	}

	private void onEntry(JournalEntry finished) {
		// each step has its own fallback, a throw in here would lose the shaft
		JournalEntry mined = Guard.get("entry mining", () -> finished.withMining(meter.shaftStats(finished.enteredAt(), finished.endedAt())), () -> finished);
		JournalEntry spawned = mined.searchMillis() == null ? mined : mined.withSpawnBlock(meter.spawnBlock());
		JournalEntry stamped = Guard.get("entry stamp", () -> spawned.withFiesta(fiesta.reading(eventAt).on(), fiesta.flaskMillis()), () -> spawned);
		JournalEntry entry = Guard.get("entry prices", () -> pricer.withPrices(stamped), () -> stamped.withPrices(Map.of()));
		add(entries, shown, entry.sessionId(), entry);
		output.onShaft(entry);
	}

	public boolean searchRunning() {
		return journal.searchRunning();
	}

	public Journal.Session session() {
		return journal.session();
	}

	public Journal.Session activeSession(long now) {
		return journal.activeSession(now);
	}

	public long lastActivity() {
		return journal.lastActivity();
	}

	public Long spawnTimerMillis(long now) {
		return journal.spawnTimerMillis(now);
	}

	public boolean paused(long now) {
		return pauses.paused(now);
	}

	public boolean onBreak(long now) {
		return breaks.onBreak(now);
	}

	public Fiesta.Reading fiesta(long now) {
		return fiesta.reading(now);
	}

	public Fiesta.State fiestaState(long now, boolean flask) {
		return fiesta.state(now, flask);
	}

	public boolean boosting() {
		return meter.boosting();
	}

	public Long efficiency(long now) {
		return meter.percent(now);
	}

	public List<Double> efficiencyTrack(long now) {
		return meter.track(now);
	}

	public int entryCount() {
		return shown.size();
	}

	public List<JournalEntry> entries() {
		return List.copyOf(shown);
	}

	public List<JournalEntry> entries(int from) {
		return List.copyOf(shown.subList(from, shown.size()));
	}

	public JournalEntry firstEntry() {
		return shown.isEmpty() ? null : shown.getFirst();
	}

	public List<JournalEntry> sessionEntries(Journal.Session session) {
		return trailing(shown, JournalEntry::sessionId, session);
	}

	public List<SessionSummary> sessions() {
		return JournalStats.sessions(entries(), mining(0), breaks(), times.get().breakMillis(), book);
	}

	public int allCount() {
		return entries.size();
	}

	public List<JournalEntry> allEntries() {
		return List.copyOf(entries);
	}

	public List<MiningEntry> allMining() {
		return List.copyOf(mining);
	}

	// on the islands without shafts, in no session of the journal
	public List<MiningEntry> elsewhere() {
		return Collections.unmodifiableList(minedElsewhere);
	}

	public List<BreakEntry> allBreaks() {
		return List.copyOf(paused);
	}

	private static <T> List<T> trailing(List<T> list, ToLongFunction<T> sessionId, Journal.Session session) {
		if (session == null) return List.of();
		int first = list.size();
		while (first > 0 && sessionId.applyAsLong(list.get(first - 1)) == session.id()) first--;
		return List.copyOf(list.subList(first, list.size()));
	}

	public int miningCount() {
		return shownMining.size();
	}

	public List<MiningEntry> mining(int from) {
		return List.copyOf(shownMining.subList(from, shownMining.size()));
	}

	public MiningEntry firstMining() {
		return shownMining.isEmpty() ? null : shownMining.getFirst();
	}

	public List<MiningEntry> sessionMining(Journal.Session session) {
		return trailing(shownMining, MiningEntry::sessionId, session);
	}

	public long stashed(long sessionId) {
		return Stash.grew(stashed, sessionId);
	}

	public int breakCount() {
		return shownBreaks.size();
	}

	public List<BreakEntry> breaks() {
		return List.copyOf(shownBreaks);
	}

	public BreakEntry firstBreak() {
		return shownBreaks.isEmpty() ? null : shownBreaks.getFirst();
	}

	public List<BreakEntry> sessionBreaks(Journal.Session session, long now) {
		if (session == null) return List.of();
		List<BreakEntry> list = new ArrayList<>(trailing(shownBreaks, BreakEntry::sessionId, session));
		BreakEntry current = breaks.current(now);
		if (current != null && current.sessionId() == session.id()) list.add(current);
		BreakEntry pause = pauses.current(now);
		if (pause != null && pause.sessionId() == session.id()) list.add(pause);
		return list;
	}
}
