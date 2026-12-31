package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.ability.AbilityTimer;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.coleweight.Standing;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.FossilSpots;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.deployable.DeployableTimers;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.hud.HudValue.Range;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.FossilYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.DropList;
import dev.skysurveyor.money.MeterView;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.RareDrops;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.skills.SkillLevels;
import dev.skysurveyor.util.Format;

public final class HudData {
	public static final HudData EXAMPLE = HudExamples.data();

	private record Key(HudValue value, Range range, String target) {
	}

	private final Map<Key, Object> values = new HashMap<>();
	private final Set<Key> placeholders = new HashSet<>();
	// colours inside a value: HudBoxText turns PAINT and a code into §code, BACK into the line's own colour
	static final char PAINT = '\uE003';
	static final char BACK = '\uE002';

	private long now;
	boolean inShaft;
	private boolean paused;
	private boolean onBreak;
	private Set<WidgetNote> notes = Set.of();
	private Character shaftColor;
	private final Map<HudValue, Long> maxes = new EnumMap<>(HudValue.class);
	private List<Spawn> recentSpawns = List.of();
	private List<Double> efficiencyTrack = List.of();
	private Double usualEfficiency;
	private final Map<Range, DropList> drops = new EnumMap<>(Range.class);
	private boolean pbRead;
	private boolean standingRead;
	private HudData readFor;
	private Long rateMillis;
	Map<String, Double> gemPrices = Map.of();
	private MeterView meter;

	HudData() {
	}

	private HudData(HudData from) {
		values.putAll(from.values);
		placeholders.addAll(from.placeholders);
		now = from.now;
		inShaft = from.inShaft;
		paused = from.paused;
		onBreak = from.onBreak;
		notes = from.notes;
		shaftColor = from.shaftColor;
		maxes.putAll(from.maxes);
		recentSpawns = from.recentSpawns;
		efficiencyTrack = from.efficiencyTrack;
		usualEfficiency = from.usualEfficiency;
		drops.putAll(from.drops);
		rateMillis = from.rateMillis;
		gemPrices = from.gemPrices;
		meter = from.meter;
	}

	public long now() {
		return now;
	}

	public boolean inShaft() {
		return inShaft;
	}

	public boolean paused() {
		return paused;
	}

	public boolean onBreak() {
		return onBreak;
	}

	public HudData onBreak(boolean value) {
		onBreak = value;
		return this;
	}

	public HudData paused(boolean value) {
		paused = value;
		return this;
	}

	public Set<WidgetNote> notes() {
		return notes;
	}

	public HudData notes(Set<WidgetNote> on) {
		notes = on.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(on));
		return this;
	}

	public Character shaftColor() {
		return shaftColor;
	}

	HudData shaftType(ShaftNames names, String type, String variant) {
		shaftColor = names.hudColor(type);
		put(HudValue.SHAFT_NAME, paint(shaftColor, variant == null ? names.name(type) : names.shaftName(type, variant)));
		return put(HudValue.SHAFT_TYPE, paint(shaftColor, names.name(type)));
	}

	public HudData withShaft(EntryShaft shaft, ShaftNames names) {
		HudData copy = new HudData(this);
		copy.inShaft = true;
		copy.readFor = this;
		return copy.shaft(shaft, names);
	}

	public static HudData of(EntryShaft shaft, ShaftNames names) {
		HudData data = new HudData();
		data.inShaft = true;
		return data.shaft(shaft, names);
	}

	public HudData shaft(EntryShaft shaft, ShaftNames names) {
		// put() skips nulls, so another shaft's values would stay in a copy
		for (HudValue value : List.of(HudValue.CORPSE_COUNT, HudValue.CORPSE_LIST, HudValue.MAYHEM, HudValue.SHAFT_EVENT, HudValue.FIESTA,
				HudValue.FOSSIL, HudValue.GEM_PRICE, HudValue.VERDICT)) {
			values.remove(key(value, null, null));
		}
		for (String type : CorpseType.ORDER) {
			String target = HudValue.targetTag(type);
			values.remove(key(HudValue.CORPSES_LEFT, null, target));
			put(HudValue.CORPSES_LEFT, null, target, shaft.left(type));
		}
		if (shaft.type() != null) shaftType(names, shaft.type(), shaft.variant());
		put(HudValue.CORPSE_COUNT, shaft.count());
		put(HudValue.CORPSE_LIST, shaft.corpseList());
		put(HudValue.MAYHEM, shaft.mayhemText());
		put(HudValue.SHAFT_EVENT, shaft.event());
		put(HudValue.FIESTA, shaft.fiesta());
		put(HudValue.FOSSIL, shaft.fossil() ? "Fossil" : null);
		put(HudValue.GEM_PRICE, shaft.type() == null ? null : gemPrices.get(shaft.type()));
		return put(HudValue.VERDICT, paintCodes(shaft.verdict()));
	}

	static String paintCodes(String text) {
		if (text == null) return null;
		return text.replace('§', PAINT) + BACK;
	}

	static String paint(Character color, String text) {
		return color == null ? text : PAINT + String.valueOf(color) + text + BACK;
	}

	public Object get(HudValue value, Range range) {
		return get(value, range, null);
	}

	public Object get(HudValue value, Range range, String target) {
		read(value);
		return values.get(key(value, range, target));
	}

	public Object getOrExample(HudValue value, Range range, String target) {
		read(value);
		Key key = key(value, range, target);
		Object v = values.get(key);
		return v != null && !placeholders.contains(key) ? v : example(key);
	}

	public Double number(HudValue value, Range range, boolean example) {
		read(value);
		Key key = key(value, range, null);
		HudData from = example && (values.get(key) == null || placeholders.contains(key)) ? EXAMPLE : this;
		return from.values.get(key) instanceof Number n ? n.doubleValue() : null;
	}

	private void read(HudValue value) {
		if (value.standing()) {
			standingRead = true;
			if (readFor != null) readFor.standingRead = true;
		}
		if (value != HudValue.PERSONAL_BEST) return;
		pbRead = true;
		if (readFor != null) readFor.pbRead = true;
	}

	public boolean standingRead() {
		return standingRead;
	}

	public boolean pbRead() {
		return pbRead;
	}

	private static Object example(Key key) {
		Object v = EXAMPLE.values.get(key);
		if (v != null || key.target() == null || key.value() == HudValue.PERSONAL_BEST) return v;
		return EXAMPLE.values.get(key(key.value(), key.range(), null));
	}

	private static Key key(HudValue value, Range range, String target) {
		return new Key(value, value.hasRange(range) ? range : value.defaultRange(), value.targetOrDefault(target));
	}

	HudData put(HudValue value, Object v) {
		return put(value, value.defaultRange(), v);
	}

	HudData put(HudValue value, Range range, Object v) {
		return put(value, range, null, v);
	}

	HudData put(HudValue value, Range range, String target, Object v) {
		if (v != null) values.put(key(value, range, target), v);
		return this;
	}

	public record Totals(long shafts, long powder, double fine, long spawnMillis, long timedSpawns, double metal,
			Map<String, Long> looted, long essence) {
		public static final Totals NONE = new Totals(0, 0, 0, 0, 0, 0, Map.of(), 0);

		public Totals plus(Totals other) {
			Map<String, Long> sum = new HashMap<>(looted);
			other.looted.forEach((type, count) -> sum.merge(type, count, Long::sum));
			return new Totals(shafts + other.shafts, powder + other.powder, fine + other.fine,
					spawnMillis + other.spawnMillis, timedSpawns + other.timedSpawns, metal + other.metal, Map.copyOf(sum),
					essence + other.essence);
		}

		public long looted(String type) {
			return looted.getOrDefault(type, 0L);
		}

		public Long averageSpawn() {
			return timedSpawns == 0 ? null : spawnMillis / timedSpawns;
		}

		public static Totals of(List<JournalEntry> entries, TextPatterns patterns) {
			long powder = 0;
			double fine = 0;
			long spawn = 0;
			long timed = 0;
			double metal = 0;
			long essence = 0;
			Map<String, Long> looted = new HashMap<>();
			for (JournalEntry entry : entries) {
				essence += entry.fossilEssence();
				addLooted(looted, CorpseCounts.of(entry));
				powder += JournalStats.powder(entry);
				fine += fine(entry.loots(), patterns);
				if (entry.metal() != null) metal += entry.metal().in(MetalYield.RAW);
				if (entry.searchMillis() != null) {
					spawn += entry.searchMillis();
					timed++;
				}
			}
			return new Totals(entries.size(), powder, fine, spawn, timed, metal, Map.copyOf(looted), essence);
		}

		public static Totals of(Shaft shaft, TextPatterns patterns) {
			MetalYield metal = MetalYield.of(shaft);
			FossilYield fossil = FossilYield.of(shaft);
			Map<String, Long> looted = new HashMap<>();
			addLooted(looted, CorpseCounts.of(shaft));
			return new Totals(1, JournalStats.powder(shaft.loots(), shaft.exitPowder()), fine(shaft.loots(), patterns), 0, 0,
					metal == null ? 0 : metal.in(MetalYield.RAW), Map.copyOf(looted),
					fossil == null ? 0 : fossil.essence());
		}

		private static void addLooted(Map<String, Long> looted, Map<String, CorpseCount> counts) {
			counts.forEach((type, count) -> {
				if (count.looted() > 0) looted.merge(type, (long) count.looted(), Long::sum);
			});
		}

		private static double fine(List<CorpseLoot> loots, TextPatterns patterns) {
			LootSummary loot = LootSummary.of(loots, patterns);
			return loot.gems() == null ? 0 : loot.gems().fine();
		}
	}

	public record SessionTotals(Totals totals, SessionSummary summary) {
		public static final SessionTotals NONE = new SessionTotals(Totals.NONE, null);

		public long shafts() {
			return totals.shafts();
		}

		public Long averageSpawn() {
			return summary == null ? null : summary.averageSearchMillis();
		}

		public SessionTotals withBreaks(List<BreakEntry> breaks, long breakAfter) {
			return summary == null ? this : new SessionTotals(totals, summary.withBreaks(breaks, breakAfter));
		}

		public static SessionTotals of(List<JournalEntry> entries, TextPatterns patterns) {
			if (entries.isEmpty()) return NONE;
			return new SessionTotals(Totals.of(entries, patterns), new SessionSummary(entries.getFirst().sessionId(), entries));
		}
	}

	public static HudData live(SessionTotals session, Totals allTime, Totals thisShaft, Long spawnTimer, Shaft shaft,
			long now, ShaftNames names, int metalTier) {
		double perTier = MetalYield.rawPer(metalTier);
		HudData data = new HudData();
		data.now = now;
		Totals totals = session.totals();
		data.put(HudValue.SESSION_SHAFTS, totals.shafts());
		data.put(HudValue.SESSION_POWDER, totals.powder());
		data.put(HudValue.SESSION_CORPSE_FINE, totals.fine());
		data.put(HudValue.MINED_METAL, totals.metal() / perTier);
		data.put(HudValue.FOSSIL_ESSENCE, totals.essence());
		if (session.summary() == null) data.placeholders(Range.SESSION);
		data.put(HudValue.SESSION_SHAFTS, Range.ALL_TIME, allTime.shafts());
		data.put(HudValue.SESSION_POWDER, Range.ALL_TIME, allTime.powder());
		data.put(HudValue.SESSION_CORPSE_FINE, Range.ALL_TIME, allTime.fine());
		data.put(HudValue.MINED_METAL, Range.ALL_TIME, allTime.metal() / perTier);
		data.put(HudValue.FOSSIL_ESSENCE, Range.ALL_TIME, allTime.essence());
		if (allTime.shafts() == 0) data.placeholders(Range.ALL_TIME);
		if (thisShaft != null) {
			data.put(HudValue.SESSION_POWDER, Range.SHAFT, thisShaft.powder());
			data.put(HudValue.SESSION_CORPSE_FINE, Range.SHAFT, thisShaft.fine());
			data.put(HudValue.MINED_METAL, Range.SHAFT, thisShaft.metal() / perTier);
			data.put(HudValue.FOSSIL_ESSENCE, Range.SHAFT, thisShaft.essence());
		}
		for (String type : CorpseType.ORDER) {
			String target = HudValue.targetTag(type);
			data.put(HudValue.CORPSES_LOOTED, Range.SESSION, target, totals.looted(type));
			data.put(HudValue.CORPSES_LOOTED, Range.ALL_TIME, target, allTime.looted(type));
			if (thisShaft != null) data.put(HudValue.CORPSES_LOOTED, Range.SHAFT, target, thisShaft.looted(type));
			if (session.summary() != null) {
				Double rate = session.summary().perHour(totals.looted(type), now);
				if (rate != null) data.put(HudValue.CORPSES_LOOTED, Range.PER_HOUR, target, Math.round(rate));
			}
		}
		data.put(HudValue.AVERAGE_SPAWN, session.averageSpawn());
		data.put(HudValue.AVERAGE_SPAWN, Range.ALL_TIME, allTime.averageSpawn());
		if (shaft != null) data.put(HudValue.AVERAGE_SPAWN, Range.SHAFT, spawnTimer);
		if (session.summary() != null) {
			SessionSummary summary = session.summary();
			data.put(HudValue.SHAFTS_PER_HOUR, summary.shaftsPerHour(now));
			Double powderPerHour = summary.perHour(totals.powder(), now);
			if (powderPerHour != null) data.put(HudValue.SESSION_POWDER, Range.PER_HOUR, Math.round(powderPerHour));
			data.put(HudValue.SESSION_CORPSE_FINE, Range.PER_HOUR, summary.perHour(totals.fine(), now));
			data.put(HudValue.MINED_METAL, Range.PER_HOUR, summary.perHour(totals.metal() / perTier, now));
			Double essencePerHour = summary.perHour(totals.essence(), now);
			if (essencePerHour != null) data.put(HudValue.FOSSIL_ESSENCE, Range.PER_HOUR, Math.round(essencePerHour));
		}
		data.put(HudValue.SPAWN_TIMER, spawnTimer);
		data.inShaft = shaft != null;
		if (shaft != null) {
			if (shaft.id() != null) {
				data.shaftType(names, shaft.id().type(), shaft.id().variant());
			}
			data.put(HudValue.SHAFT_TIME, Math.max(0, now - shaft.enteredAt()));
			data.put(HudValue.SHAFT_CORPSES, corpses(CorpseCounts.of(shaft)));
			if (shaft.cold() != null) data.cold(shaft.cold());
			data.put(HudValue.SHAFT_CAMPFIRES, (long) shaft.campfiresPlaced().size());
		}
		return data;
	}

	// time null = no session
	public record Money(Double shaft, Worth session, Worth allTime, Long time) {
		public static Money live(SessionMoney money, Long start, List<JournalEntry> saved, List<MiningEntry> mining, List<BreakEntry> breaks,
				long breakAfter, long now, Double inside, RareDrops insideRare, Double shaft, Worth allTime, Set<Long> withShaft) {
			Worth session = money.live(start == null ? now : start, saved, mining, breaks, breakAfter, now, inside, insideRare);
			return new Money(shaft, session, money.allTime(allTime, withShaft, start, saved, mining, inside), start == null ? null : session.moneyMillis());
		}
	}

	public HudData money(Money money) {
		Worth session = money.session();
		Worth allTime = money.allTime();
		rateMillis = session.rateMillis();
		put(HudValue.COINS, Range.SHAFT, money.shaft());
		real(HudValue.COINS, Range.SESSION, session.coins());
		real(HudValue.COINS, Range.ALL_TIME, allTime.coins());
		real(HudValue.OUTSIDE_COINS, Range.SESSION, session.outside());
		real(HudValue.OUTSIDE_COINS, Range.ALL_TIME, allTime.outside());
		real(HudValue.COINS, Range.PER_HOUR, session.perHour());
		put(HudValue.COINS_WITH_METER, session.withMeterPerHour());
		put(HudValue.SESSION_TIME, money.time());
		real(HudValue.OUTSIDE_COINS, Range.PER_HOUR, session.outsidePerHour());
		put(HudValue.COINS_PER_SHAFT, Range.SESSION, session.perShaft());
		put(HudValue.COINS_PER_SHAFT, Range.ALL_TIME, allTime.perShaft());
		return this;
	}

	public HudData miningXp(Long session, long allTime, SkillLevels.Level level) {
		put(HudValue.MINING_XP, Range.SESSION, session);
		if (allTime > 0) put(HudValue.MINING_XP, Range.ALL_TIME, allTime);
		Double perHour = session == null || rateMillis == null ? null : JournalStats.perHour(session, rateMillis);
		if (perHour != null) put(HudValue.MINING_XP, Range.PER_HOUR, Math.round(perHour));
		put(HudValue.MINING_LEVEL, level);
		return put(HudValue.NEXT_LEVEL, nextLevelMillis(level, perHour));
	}

	public HudData coleweight(Double session, Standing you) {
		put(HudValue.COLEWEIGHT, Range.SESSION, session);
		if (session != null && rateMillis != null) put(HudValue.COLEWEIGHT, Range.PER_HOUR, JournalStats.perHour(session, rateMillis));
		if (you == null) return this;
		put(HudValue.COLEWEIGHT_TOTAL, you.weight());
		put(HudValue.COLEWEIGHT_PLACE, (long) you.place());
		put(HudValue.COLEWEIGHT_NEXT, you.to(you.next()));
		put(HudValue.COLEWEIGHT_TIME, you.millisTo(you.next()));
		put(HudValue.COLEWEIGHT_GOAL, you.to(you.goal()));
		put(HudValue.COLEWEIGHT_GOAL_PLACE, you.goal() == null ? null : (long) you.goal().place());
		return put(HudValue.COLEWEIGHT_GOAL_TIME, you.millisTo(you.goal()));
	}

	static Long nextLevelMillis(SkillLevels.Level level, Double perHour) {
		if (level == null || perHour == null || perHour <= 0) return null;
		return Math.round(level.left() / perHour * 3_600_000);
	}

	private void real(HudValue value, Range range, Double v) {
		put(value, range, v);
		if (v != null) placeholders.remove(key(value, range, null));
	}

	public HudData lastShaft(JournalEntry last, ShaftNames names) {
		if (inShaft || last == null) return this;
		String type = last.shaftType();
		if (type != null) shaftType(names, type, last.variant());
		put(HudValue.SHAFT_TIME, last.durationMillis());
		put(HudValue.SHAFT_CORPSES, corpses(CorpseCounts.of(last)));
		if (last.coldAtExit() != null) cold(last.coldAtExit());
		put(HudValue.SHAFT_CAMPFIRES, (long) last.campfiresAt().size());
		if (type != null) shaft(EntryShaft.of(last, FossilSpots.defaults()::has, null), names);
		return put(HudValue.AVERAGE_SPAWN, Range.SHAFT, last.searchMillis());
	}

	public record Extra(Map<String, Long> dry, Long sinceShaft, Long shaftsToday, Map<String, String> pbs) {
	}

	public HudData extra(Extra extra) {
		extra.pbs().forEach((key, text) -> put(HudValue.PERSONAL_BEST, null, key, text));
		extra.dry().forEach((target, count) -> put(HudValue.DRYSTREAK, null, target, count));
		put(HudValue.SINCE_LAST_SHAFT, extra.sinceShaft());
		return put(HudValue.SHAFTS_TODAY, extra.shaftsToday());
	}

	public HudData gemPrices(PriceRules rules) {
		Map<String, Double> prices = new HashMap<>();
		if (rules != null) {
			for (GameData.Gem gem : GameData.defaults().gems()) {
				Double each = rules.gemEach(gem.name());
				if (each != null) prices.put(gem.code(), each);
			}
		}
		gemPrices = Map.copyOf(prices);
		return this;
	}

	public HudData keyCorpses(String text) {
		return put(HudValue.KEY_CORPSES, text);
	}

	public HudData campfireGain(Double coins) {
		return put(HudValue.CAMPFIRE_GAIN, coins);
	}

	public HudData shaftGain(Double coins) {
		return put(HudValue.SHAFT_GAIN, coins);
	}

	public HudData closeCall(Double coins) {
		return put(HudValue.CLOSE_CALL, coins);
	}

	public HudData freezeIn(Long millis) {
		return put(HudValue.FREEZE_IN, millis);
	}

	public HudData efficiency(Long percent) {
		return put(HudValue.EFFICIENCY, percent);
	}

	public HudData efficiencyTrack(List<Double> points, Double usual) {
		efficiencyTrack = List.copyOf(points);
		usualEfficiency = usual;
		return this;
	}

	public List<Double> efficiencyTrack(boolean example) {
		return efficiencyTrack.size() < 2 && example ? EXAMPLE.efficiencyTrack : efficiencyTrack;
	}

	public Double usualEfficiency(boolean example) {
		return efficiencyTrack.size() < 2 && example ? EXAMPLE.usualEfficiency : usualEfficiency;
	}

	public HudData consumables(Map<Consumable, Long> left) {
		for (HudValue value : HudValue.values()) {
			Long ms = value.consumable() == null ? null : left.get(value.consumable());
			if (ms != null) put(value, ms);
		}
		return this;
	}

	public HudData portalLeft(Long millis) {
		return millis == null ? this : put(HudValue.PORTAL_LEFT, up(millis) * 1000);
	}

	public HudData cooldownLeft(Long millis) {
		return millis == null ? this : put(HudValue.SHAFT_COOLDOWN, up(millis) * 1000);
	}

	public HudData deployable(DeployableTimers.Shown shown) {
		String text = deployableText(shown);
		return text == null ? this : put(HudValue.DEPLOYABLE, text);
	}

	static String deployableText(DeployableTimers.Shown shown) {
		if (shown == null) return null;
		long seconds = Math.max(0, up(shown.millis()));
		return paint(shown.kind().color(), shown.kind().name()) + ": " + HudFormat.format(HudValue.Kind.TIME, 0, seconds * 1000);
	}

	public HudData ability(AbilityTimer.View view) {
		if (view == null) return this;
		put(HudValue.ABILITY_NAME, view.ability());
		put(HudValue.ABILITY_TIME, abilityTime(view));
		return put(HudValue.PICKAXE_ABILITY, abilityText(view));
	}

	static String abilityText(AbilityTimer.View view) {
		return view == null ? null : view.ability() + ": " + abilityTime(view);
	}

	static String abilityTime(AbilityTimer.View view) {
		Long ms = view.millis();
		return switch (view.phase()) {
			case ACTIVE -> paint('e', ms == null ? "active" : "active " + up(ms) + "s");
			case COOLDOWN -> ms == null ? "..." : up(ms) + "s";
			case READY -> ms == null ? paint('a', "Ready") : paint('c', "Ready " + ms / 1000 + "s");
			case HOLD -> paint('6', "Hold for spawn");
		};
	}

	private static long up(long ms) {
		return (ms + 999) / 1000;
	}

	public HudData pity(TabListParser.Pity pity) {
		if (pity == null) return this;
		maxes.put(HudValue.PITY, pity.max());
		return put(HudValue.PITY, pity.now());
	}

	public HudData goal(Goal.Status status) {
		if (status == null || status.price() == null) return this;
		maxes.put(HudValue.GOAL, Math.round(status.price()));
		put(HudValue.GOAL, status.have());
		put(HudValue.GOAL_LEFT, status.left());
		return put(HudValue.GOAL_TIME, status.timeLeftMillis());
	}

	public Long max(HudValue value, boolean example) {
		if (values.get(key(value, null, null)) != null) return maxes.get(value);
		return example ? EXAMPLE.maxes.get(value) : null;
	}

	public record Spawn(long millis, String type) {
	}

	public static final int RECENT_SHAFTS = 12;

	public static List<Spawn> lastSpawns(List<JournalEntry> entries) {
		List<Spawn> spawns = new ArrayList<>();
		for (int i = entries.size() - 1; i >= 0 && spawns.size() < RECENT_SHAFTS; i--) {
			JournalEntry entry = entries.get(i);
			if (entry.searchMillis() != null) spawns.add(new Spawn(entry.searchMillis(), entry.shaftType()));
		}
		return List.copyOf(spawns.reversed());
	}

	public HudData recentSpawns(List<Spawn> spawns) {
		recentSpawns = List.copyOf(spawns);
		return this;
	}

	public List<Spawn> recentSpawns(boolean example) {
		return recentSpawns.isEmpty() && example ? EXAMPLE.recentSpawns : recentSpawns;
	}

	public HudData drops(Range range, DropList list) {
		if (list != null) drops.put(range, list);
		return this;
	}

	public DropList drops(Range range, boolean example) {
		DropList real = drops.get(range);
		if (!example || real != null && !real.isEmpty()) return real;
		return EXAMPLE.drops.get(range);
	}

	public HudData meter(MeterView view) {
		meter = view;
		return this;
	}

	public MeterView meter(boolean example) {
		return example && (meter == null || meter.meter().share() == null) ? EXAMPLE.meter : meter;
	}

	public record Game(Integer fps, Long ping, Double tps, String clock, String modVersion, String minecraftVersion) {
	}

	public HudData game(Game game) {
		put(HudValue.FPS, game.fps() == null ? null : game.fps().longValue());
		put(HudValue.PING, game.ping());
		put(HudValue.TPS, game.tps());
		put(HudValue.CLOCK, game.clock());
		put(HudValue.MOD_VERSION, game.modVersion());
		return put(HudValue.MINECRAFT_VERSION, game.minecraftVersion());
	}

	private void placeholders(Range range) {
		for (HudValue value : HudValue.values()) {
			if (!value.hasRange(range)) continue;
			if (value.targets().isEmpty()) placeholders.add(key(value, range, null));
			for (String target : value.targets()) placeholders.add(key(value, range, target));
		}
	}

	static String corpses(Map<String, CorpseCount> counts) {
		if (counts.isEmpty()) return null;
		List<String> painted = new ArrayList<>();
		for (CorpseCounts.Part part : CorpseCounts.parts(counts)) painted.add(paint(part.color(), part.text()));
		return String.join(" ", painted);
	}

	public static String pbText(PersonalBests.Def def, PersonalBests.Result result, int metalTier) {
		PersonalBests.Stat stat = def.type();
		Double v = result.value();
		if (stat == null || v == null) return null;
		long n = Math.round(v);
		return switch (stat) {
			case SHAFT_COINS, SESSION_COINS, SESSION_COIN_RATE -> Coins.signed(v);
			case SHAFT_POWDER, SESSION_POWDER -> Format.number(n);
			case SHAFT_GEMS -> Format.decimal(v) + " Fine";
			case SHAFT_METAL -> result.entry().metal().shortText(metalTier);
			case SHAFT_SPAWN, SHAFT_INSIDE -> Format.duration(n);
			case SESSION_SPAWN -> Format.duration(n) + " avg";
			case SHAFT_CORPSES, SHAFT_LAPIS, SESSION_SHAFTS -> Long.toString(n);
			case SHAFT_COLD -> n + "❄";
			case SHAFT_EFFICIENCY -> Format.percent(v);
			case SESSION_RATE -> Format.decimal(v);
			case DRYSTREAK -> result.current() + " (longest " + n + ")";
		};
	}

	HudData cold(int cold) {
		return put(HudValue.SHAFT_COLD, (long) cold);
	}
}
