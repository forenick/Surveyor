package dev.skysurveyor.review;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.stream.Stream;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ConsumableUse;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.ItemIds;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.MiningValue;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.Sale;
import dev.skysurveyor.money.Sales;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.money.Spend;
import dev.skysurveyor.money.Valuation;
import dev.skysurveyor.money.Valuer;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.review.ReviewData.Mined;
import dev.skysurveyor.review.ReviewData.Opened;
import dev.skysurveyor.review.ReviewData.Session;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewData.Stay;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.OldShafts;

// today = null without any prices yet. yellowUpTo is the Calculator's, a call within it is nobody's mistake
public record ReviewSource(ShaftValue.Prices today, MoneySettings settings, ItemIds ids, Excluded excluded, List<ConsumableUse> uses,
		List<Sale> sales, double yellowUpTo) {
	// a session that starts with a shaft starts when the scoreboard shows it, about a second in. the 10 is ours
	private static final long STARTS_LATE_MILLIS = 10_000;

	public SessionReview review(SessionSummary session, List<SessionSummary> journal) {
		return SessionReview.of(data(session, journal), yellowUpTo);
	}

	// the session is valued like the player sees it, everything before it at the prices of that time,
	// so a price that moved between two days never looks like luck or play
	ReviewData data(SessionSummary session, List<SessionSummary> journal) {
		ShaftValue.Prices known = today == null ? id -> null : today;
		ShaftValue.Prices then = settings.oldShafts() == OldShafts.THAT_DAY ? ShaftValue.layered(saved(session, journal), known) : known;
		MoneySettings onePrice = settings.withOldShafts(OldShafts.TODAY);
		PriceRules rules = new PriceRules(then, onePrice, ids, TextPatterns.defaults());
		Map<String, Double> gemPrices = new HashMap<>();
		for (GameData.Gem gem : GameData.defaults().gems()) gemPrices.put(gem.name(), rules.gemPerFine(gem.name()));

		Double pet = averagePet(session, journal);
		Reader before = new Reader(new Valuation(then, onePrice, ids), then, onePrice, gemPrices, pet);
		List<Session> earlier = journal.stream().filter(other -> other.start() < session.start())
				.sorted(Comparator.comparingLong(SessionSummary::start)).map(before::session).toList();
		return new ReviewData(new Reader(new Valuation(today, settings, ids), today, settings, gemPrices, pet).session(session), earlier, gemPrices);
	}

	// a shaft only saves prices of what dropped in it, so the rest comes from the shaft nearest in time that has one
	private static Map<String, ItemPrice> saved(SessionSummary session, List<SessionSummary> journal) {
		Map<String, ItemPrice> own = new HashMap<>();
		for (MiningEntry entry : session.mining()) if (entry.prices() != null) own.putAll(entry.prices());
		for (JournalEntry entry : session.entries()) if (entry.prices() != null) own.putAll(entry.prices());
		// then the session itself is shown at today's prices, so the usual has to be too
		if (own.isEmpty()) return own;
		Map<String, ItemPrice> saved = new HashMap<>();
		Map<String, Long> away = new HashMap<>();
		for (SessionSummary other : journal) {
			if (other.id() == session.id()) continue;
			for (MiningEntry entry : other.mining()) nearest(saved, away, entry.prices(), distance(session, entry.at()));
			for (JournalEntry entry : other.entries()) nearest(saved, away, entry.prices(), distance(session, entry.endedAt()));
		}
		saved.putAll(own);
		return saved;
	}

	// null = no mined shaft has a known pet
	private static Double averagePet(SessionSummary session, List<SessionSummary> journal) {
		OptionalDouble average = Stream.concat(Stream.of(session), journal.stream().filter(other -> other.id() != session.id()))
				.flatMap(other -> other.entries().stream()).filter(entry -> Learner.mined(entry) && petKnown(entry))
				.mapToDouble(JournalEntry::perfection).average();
		return average.isPresent() ? average.getAsDouble() : null;
	}

	private static boolean petKnown(JournalEntry entry) {
		return entry.perfection() != null && entry.perfection() >= 0;
	}

	private static long distance(SessionSummary session, long at) {
		return at < session.start() ? session.start() - at : at - session.end();
	}

	private static void nearest(Map<String, ItemPrice> saved, Map<String, Long> away, Map<String, ItemPrice> prices, long distance) {
		if (prices == null) return;
		prices.forEach((id, price) -> {
			if (distance >= away.getOrDefault(id, Long.MAX_VALUE)) return;
			saved.put(id, price);
			away.put(id, distance);
		});
	}

	private final class Reader {
		private final Valuer valuer;
		private final SessionMoney money;
		private final Map<String, Double> gemPrices;
		private final Double pet;

		Reader(Valuer valuer, ShaftValue.Prices prices, MoneySettings settings, Map<String, Double> gemPrices, Double pet) {
			this.valuer = valuer;
			this.gemPrices = gemPrices;
			this.pet = pet;
			money = new SessionMoney(valuer, excluded, Spend.of(uses, settings, prices).withSales(Sales.of(sales, settings)));
		}

		Session session(SessionSummary session) {
			Worth worth = money.of(session);
			List<long[]> off = money.off(session);
			List<Shaft> shafts = money.inMoney(session.entries()).stream().map(entry -> shaft(entry, session, off)).toList();
			double seconds = worth.moneyMillis() / 1000.0;
			double glossy = 0;
			for (MiningEntry entry : session.mining()) {
				List<ShaftValue.Line> lines = valuer.lines(entry);
				if (lines != null) glossy += MiningValue.total(lines.stream().filter(line -> line.part() == Part.GLOSSY).toList());
			}
			return new Session(session.id(), seconds, (worth.outside() == null ? 0 : worth.outside()) - glossy, glossy,
					Math.min(idle(session, off), Session.outside(seconds, shafts)), worth.spent() == null ? 0 : worth.spent(),
					worth.sold() == null ? 0 : worth.sold(), worth.rare() == null ? 0 : worth.rare().luck(), shafts);
		}

		private double idle(SessionSummary session, List<long[]> off) {
			double idle = 0;
			for (BreakEntry entry : session.breaks()) {
				if (entry.paused()) continue;
				long until = Math.min(Math.min(entry.to(), entry.from() + session.breakAfter()), session.end());
				idle += counted(Math.max(entry.from(), session.start()), until, off);
			}
			return idle;
		}

		private Shaft shaft(JournalEntry entry, SessionSummary session, List<long[]> off) {
			ShaftValue value = valuer.value(entry);
			if (value == null) value = new ShaftValue(List.of(), List.of(), null);
			double gems = value.total(Part.MINED);
			double campfires = value.total(Part.CAMPFIRES);
			List<Opened> opened = value.corpses().stream().map(corpse -> new Opened(corpse.type(), corpse.averageLoot(), corpse.key())).toList();
			double corpses = value.corpses().stream().mapToDouble(ShaftValue.CorpseValue::net).sum();
			double drops = value.net() - gems - campfires - corpses;

			// a new session can start inside a shaft, and Coins / h only counts from there
			boolean cut = session.start() - entry.enteredAt() > STARTS_LATE_MILLIS;
			double seconds = counted(Math.max(entry.enteredAt(), session.start()), entry.endedAt(), off);
			Mined mined = Learner.mined(entry) && !entry.sackFull() && !cut ? mined(entry, gems, seconds, off) : null;
			Stay stay = mined != null ? Stay.MINED : notMeasured(entry, seconds, cut);
			GameData.Gem spawnGem = GameData.defaults().gemOfBlock(entry.spawnBlock());
			return new Shaft(entry.shaftType(), entry.shaftId(), Fiesta.of(entry.fiesta(), entry.flaskMillis(), entry.durationMillis()), stay,
					mined == null ? seconds : mined.seconds() + mined.setup(), spawnGem == null ? null : spawnGem.code(), CorpseCounts.of(entry), opened,
					flawedPerCorpse(entry), gems, drops, campfires, mined);
		}

		private static Stay notMeasured(JournalEntry entry, double seconds, boolean cut) {
			if (cut) return entry.durationMillis() >= Learner.SKIPPED_MILLIS ? Stay.UNMEASURED : Stay.SKIPPED;
			if (Learner.mined(entry)) return entry.sackFull() ? Stay.FULL_SACK : Stay.UNMEASURED;
			return seconds * 1000 >= Learner.SKIPPED_MILLIS ? Stay.PART : Stay.SKIPPED;
		}

		// older shafts don't have their pet saved, those get the player's average
		private double flawedPerCorpse(JournalEntry entry) {
			return GameData.defaults().sharePerCorpse(petKnown(entry) ? entry.perfection() : pet) / 100;
		}

		// null when its gems have no coins to measure with, or a pause leaves no time to measure
		private Mined mined(JournalEntry entry, double gems, double seconds, List<long[]> off) {
			Double perFine = gemPrices.get(GameData.defaults().gem(entry.shaftType()).name());
			if (perFine == null || perFine <= 0 || gems <= 0) return null;
			MiningStats mining = entry.mining();
			double ticks = mining.blockTicks();
			double boostTicks = mining.boostTicks() == null ? ticks : mining.boostTicks();
			long start = entry.enteredAt() + mining.setupMillis();
			// the meter runs on in a pause, Coins / h doesn't
			long millis = mining.millis() - Breaks.within(off, start, start + mining.millis());
			double nonstop = Efficiency.nonstop(millis, mining.boostMillis(), ticks, boostTicks);
			if (nonstop <= 0) return null;
			double boost = Math.min(1, (double) mining.boostMillis() / millis);
			double efficiency = mining.blocks() / nonstop;
			double inside = millis / 1000.0;
			// at 1 gem per block first, the real number is what makes the coins right
			Mined mined = new Mined(inside, Math.max(0, seconds - inside), boost, ticks, boostTicks, efficiency,
					(double) mining.spread() / mining.blocks(), 1, entry.flawedShare());
			Mined real = mined.withGems(gems / perFine / mined.fine());
			return real.finite() ? real : null;
		}
	}

	private static double counted(long from, long to, List<long[]> off) {
		return Math.max(0, to - from - Breaks.within(off, from, to)) / 1000.0;
	}
}
