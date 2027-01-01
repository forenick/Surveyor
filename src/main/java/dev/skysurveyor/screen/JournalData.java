package dev.skysurveyor.screen;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import net.minecraft.client.Minecraft;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.card.ShareCard;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.AllTime;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.mining.EfficiencyStats;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.PristineCoins;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.review.ReviewText;
import dev.skysurveyor.review.SessionReview;
import dev.skysurveyor.util.Guard;

// the journal as an open screen shows it: it stays the same until take(), even while a shaft ends
final class JournalData {
	static final int RECENT_SESSIONS = 5;

	record Stats(List<SessionSummary> sessions, List<JournalEntry> entries, List<MiningEntry> mining, AllTime stats,
			JournalStats.Campfires campfires, Long recentSpawn, Long allTimeSpawn) {
	}

	record Money(int changes, MoneyStats money, double tax, List<Worth> sessionWorths, MoneyStats mined,
			PristineCoins pristine, Worth all) {
		long moneyMillis() {
			return all.moneyMillis();
		}

		Double perHour() {
			return all.perHour();
		}
	}

	private List<JournalEntry> entries;
	private Long allTimeSpawn;
	private Map<String, Double> usualEfficiency;
	private List<MiningEntry> mining;
	private List<BreakEntry> breaks;
	private List<SessionSummary> sessions;
	private int seenEntries;
	private JournalEntry seenFirstEntry;
	private int seenMining;
	private MiningEntry seenFirstMining;
	private int seenBreaks;
	private BreakEntry seenFirstBreak;
	private long breakAfter;
	private int seenViews;
	private Long active;
	private boolean showArchived;
	private final Map<Object, Stats> statsCache = new HashMap<>();
	private final Map<Stats, Money> moneyCache = new IdentityHashMap<>();

	JournalData() {
		take();
	}

	void take() {
		JournalRun journal = Surveyor.JOURNAL;
		seenEntries = journal.entryCount();
		seenFirstEntry = journal.firstEntry();
		seenMining = journal.miningCount();
		seenFirstMining = journal.firstMining();
		seenBreaks = journal.breakCount();
		seenFirstBreak = journal.firstBreak();
		breakAfter = breakSetting();
		seenViews = journal.views();
		active = activeNow();
		boolean all = showArchived && !journal.archived().isEmpty();
		entries = all ? journal.allEntries() : journal.entries();
		allTimeSpawn = JournalStats.averageSearch(all ? journal.entries() : entries);
		usualEfficiency = EfficiencyStats.usual(journal.entries());
		mining = all ? journal.allMining() : journal.mining(0);
		breaks = all ? journal.allBreaks() : journal.breaks();
		sessions = JournalStats.sessions(entries, mining, breaks, breakAfter, journal.sessionBook());
		statsCache.clear();
		moneyCache.clear();
	}

	boolean changed() {
		JournalRun journal = Surveyor.JOURNAL;
		return journal.entryCount() != seenEntries || journal.firstEntry() != seenFirstEntry || journal.miningCount() != seenMining
				|| journal.firstMining() != seenFirstMining || journal.breakCount() != seenBreaks || journal.firstBreak() != seenFirstBreak || journal.views() != seenViews
				|| !Objects.equals(activeNow(), active) || breakSetting() != breakAfter;
	}

	private static long breakSetting() {
		return Surveyor.SETTINGS.get().journal().tracking().breakMillis();
	}

	static Long activeNow() {
		Journal.Session now = Surveyor.JOURNAL.activeSession(System.currentTimeMillis());
		return now == null ? null : now.id();
	}

	List<JournalEntry> entries() {
		return entries;
	}

	List<MiningEntry> mining() {
		return mining;
	}

	List<BreakEntry> breaks() {
		return breaks;
	}

	List<SessionSummary> sessions() {
		return sessions;
	}

	Long allTimeSpawn() {
		return allTimeSpawn;
	}

	Double usualEfficiency(String shaftType) {
		return usualEfficiency.get(shaftType);
	}

	long breakAfter() {
		return breakAfter;
	}

	Long active() {
		return active;
	}

	boolean showArchived() {
		return showArchived;
	}

	void showArchived(boolean show) {
		showArchived = show;
	}

	static boolean archived(SessionSummary session) {
		return Surveyor.JOURNAL.archived().has(session.id());
	}

	List<SessionSummary> notArchived() {
		return showArchived ? sessions.stream().filter(s -> !archived(s)).toList() : sessions;
	}

	// null when there is none, or not yet for this rate
	SessionReview review(SessionSummary session, Double perHour) {
		return ReviewText.beside(perHour, Surveyor.REVIEWS.of(session, notArchived()));
	}

	Stats stats(StatsRange range) {
		return stats(range, range.sessions(notArchived(), System.currentTimeMillis()), range == StatsRange.ALL_TIME);
	}

	Stats stats(List<SessionSummary> picked) {
		return stats(picked.stream().map(SessionSummary::id).toList(), picked.stream().filter(s -> !archived(s)).toList(), false);
	}

	private Stats stats(Object key, List<SessionSummary> range, boolean all) {
		Stats cached = statsCache.get(key);
		// ranges like the last 7 days move with the clock, so the same key can mean other sessions
		if (cached != null && JournalStats.sameItems(cached.sessions(), range)) return cached;
		List<JournalEntry> shafts = all && !showArchived ? entries : StatsRange.flat(range, SessionSummary::entries);
		List<MiningEntry> outside = StatsRange.flat(range, SessionSummary::mining);
		Stats stats = shafts.isEmpty() ? new Stats(range, shafts, outside, null, null, null, null)
				: new Stats(range, shafts, outside,
						JournalStats.allTime(shafts, outside, StatsRange.flat(range, SessionSummary::breaks), breakAfter, Surveyor.JOURNAL.sessionBook()),
						JournalStats.campfires(shafts), JournalStats.recentAverage(notArchived(), RECENT_SESSIONS), allTimeSpawn);
		statsCache.put(key, stats);
		return stats;
	}

	Money money(Stats stats) {
		int changes = Surveyor.MONEY.changes();
		Money cached = moneyCache.get(stats);
		if (cached != null && cached.changes() == changes) return cached;
		SessionMoney sessionMoney = Surveyor.MONEY.sessionMoney();
		MoneyStats money = sessionMoney.breakdown(stats.sessions(), stats.entries(), stats.mining());
		List<Worth> worths = stats.stats().oldestFirst().stream().map(sessionMoney::of).toList();
		List<JournalEntry> minedEntries = StatsText.mined(stats.entries());
		MoneyStats mined = sessionMoney.breakdown(minedEntries, List.of());
		Worth range = sessionMoney.of(stats.sessions());
		Money fresh = new Money(changes, money, sessionMoney.tax(stats.entries(), stats.mining(), money), worths, mined,
				sessionMoney.pristine(minedEntries, entry -> GameData.defaults().sharePerCorpse(entry.perfection())), range);
		moneyCache.put(stats, fresh);
		return fresh;
	}

	// waits for the review, which can still be busy right after a session was opened
	CompletableFuture<ShareCard> shareCard(SessionSummary session) {
		List<SessionSummary> all = notArchived();
		SessionMoney money = Surveyor.MONEY.sessionMoney(Surveyor.MONEY.freshValuer());
		List<Double> rates = all.stream().map(money::of).filter(worth -> worth.moneyMillis() >= SessionReview.SHORTEST_SECONDS * 1000)
				.map(Worth::perHour).filter(Objects::nonNull).toList();
		ShareCard.Money coins = new ShareCard.Money(money.of(session), money.breakdown(session), money::withSales, rates,
				Surveyor.MONEY.settings().metalTierUsed().tier());
		// a review that takes too long is given up on another thread
		return Surveyor.REVIEWS.ask(session, all).thenApplyAsync(review -> Guard.get("card make", () -> ShareCard.of(session, coins, review), () -> null),
				Minecraft.getInstance());
	}
}
