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
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.FossilSpots;
import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.deployable.DeployableTimers;
import dev.skysurveyor.deployable.Deployables;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.hud.HudValue.Range;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.FossilYield;
import dev.skysurveyor.journal.GemYield;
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
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.RareDrops;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.skills.SkillLevels;
import dev.skysurveyor.util.Format;

public final class HudData {
	public static final HudData EXAMPLE = example();
	static final long EXAMPLE_XP = 1_033_000L;
	static final long EXAMPLE_XP_PER_HOUR = 1_038_000L;

	private record Key(HudValue value, Range range, String target) {
	}

	private final Map<Key, Object> values = new HashMap<>();
	private final Set<Key> placeholders = new HashSet<>();
	static final char PAINT = '\uE003';
	static final char BACK = '\uE002';

	private long now;
	private boolean inShaft;
	private boolean paused;
	private boolean onBreak;
	private Set<WidgetNote> notes = Set.of();
	private Character shaftColor;
	private SessionTotals session = SessionTotals.NONE;
	private final Map<HudValue, Long> maxes = new EnumMap<>(HudValue.class);
	private List<Spawn> recentSpawns = List.of();
	private List<Double> efficiencyTrack = List.of();
	private Double usualEfficiency;
	private final Map<Range, DropList> drops = new EnumMap<>(Range.class);
	private boolean pbRead;
	private HudData readFor;
	private Long rateMillis;
	private Map<String, Double> gemPrices = Map.of();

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

	private HudData shaftType(ShaftNames names, String type, String variant) {
		shaftColor = names.hudColor(type);
		put(HudValue.SHAFT_NAME, paint(shaftColor, variant == null ? names.name(type) : names.shaftName(type, variant)));
		return put(HudValue.SHAFT_TYPE, paint(shaftColor, names.name(type)));
	}

	public HudData withShaft(EntryShaft shaft, ShaftNames names) {
		HudData copy = new HudData();
		copy.values.putAll(values);
		copy.placeholders.addAll(placeholders);
		copy.maxes.putAll(maxes);
		copy.drops.putAll(drops);
		copy.now = now;
		copy.paused = paused;
		copy.onBreak = onBreak;
		copy.notes = notes;
		copy.shaftColor = shaftColor;
		copy.session = session;
		copy.recentSpawns = recentSpawns;
		copy.efficiencyTrack = efficiencyTrack;
		copy.usualEfficiency = usualEfficiency;
		copy.gemPrices = gemPrices;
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

	public Object getOrExample(HudValue value, Range range) {
		return getOrExample(value, range, null);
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
		if (value != HudValue.PERSONAL_BEST) return;
		pbRead = true;
		if (readFor != null) readFor.pbRead = true;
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

	private HudData put(HudValue value, Object v) {
		return put(value, value.defaultRange(), v);
	}

	private HudData put(HudValue value, Range range, Object v) {
		return put(value, range, null, v);
	}

	private HudData put(HudValue value, Range range, String target, Object v) {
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

		public SessionTotals withBreaks(List<BreakEntry> breaks) {
			return summary == null ? this : new SessionTotals(totals, summary.withBreaks(breaks));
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
		data.session = session;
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

	public record Money(Double shaft, Worth session, Worth allTime) {
		public static Money live(SessionMoney money, Long start, List<JournalEntry> saved, List<MiningEntry> mining, List<BreakEntry> breaks,
				long breakAfter, long now, Double inside, Double shaft, Worth allTime) {
			return live(money, start, saved, mining, breaks, breakAfter, now, inside, shaft, allTime, Set.of());
		}

		public static Money live(SessionMoney money, Long start, List<JournalEntry> saved, List<MiningEntry> mining, List<BreakEntry> breaks,
				long breakAfter, long now, Double inside, Double shaft, Worth allTime, Set<Long> withShaft) {
			return live(money, start, saved, mining, breaks, breakAfter, now, inside, null, shaft, allTime, withShaft);
		}

		public static Money live(SessionMoney money, Long start, List<JournalEntry> saved, List<MiningEntry> mining, List<BreakEntry> breaks,
				long breakAfter, long now, Double inside, RareDrops insideRare, Double shaft, Worth allTime, Set<Long> withShaft) {
			Worth session = money.live(start == null ? now : start, saved, mining, breaks, breakAfter, now, inside, insideRare);
			return new Money(shaft, session, money.allTime(allTime, withShaft, start, saved, mining, inside));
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

	public record Extra(Map<String, Long> dry, Long sessionMillis, Long sinceShaft, Long shaftsToday, Map<String, String> pbs) {
	}

	public HudData extra(Extra extra) {
		extra.pbs().forEach((key, text) -> put(HudValue.PERSONAL_BEST, null, key, text));
		extra.dry().forEach((target, count) -> put(HudValue.DRYSTREAK, null, target, count));
		put(HudValue.SESSION_TIME, extra.sessionMillis());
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

	private HudData miningXpExample() {
		SkillLevels.Level level = SkillLevels.of(622_721_426L);
		put(HudValue.MINING_XP, Range.SESSION, EXAMPLE_XP);
		put(HudValue.MINING_XP, Range.PER_HOUR, EXAMPLE_XP_PER_HOUR);
		put(HudValue.MINING_XP, Range.ALL_TIME, 1_404_000L);
		put(HudValue.MINING_LEVEL, level);
		return put(HudValue.NEXT_LEVEL, nextLevelMillis(level, (double) EXAMPLE_XP_PER_HOUR));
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

	private static HudData example() {
		HudData example = new HudData();
		example.inShaft = true;
		example.gemPrices = Map.of("JADE", 160_000.0, "ONYX", 168_000.0);
		return example
				.put(HudValue.SESSION_SHAFTS, 6L)
				.put(HudValue.PICKAXE_ABILITY, "Mining Speed Boost: 23s")
				.put(HudValue.ABILITY_NAME, "Mining Speed Boost")
				.put(HudValue.ABILITY_TIME, "23s")
				.put(HudValue.SESSION_SHAFTS, Range.ALL_TIME, 412L)
				.put(HudValue.SHAFTS_PER_HOUR, 19.4)
				.put(HudValue.AVERAGE_SPAWN, 85_000L)
				.put(HudValue.AVERAGE_SPAWN, Range.SHAFT, 102_000L)
				.put(HudValue.AVERAGE_SPAWN, Range.ALL_TIME, 91_000L)
				.put(HudValue.SESSION_POWDER, Range.SHAFT, 7_120L)
				.put(HudValue.SESSION_POWDER, 43_436L)
				.put(HudValue.SESSION_POWDER, Range.PER_HOUR, 137_166L)
				.put(HudValue.SESSION_POWDER, Range.ALL_TIME, 1_204_310L)
				.put(HudValue.SESSION_CORPSE_FINE, Range.SHAFT, 3.1)
				.put(HudValue.SESSION_CORPSE_FINE, 15.6)
				.put(HudValue.SESSION_CORPSE_FINE, Range.PER_HOUR, 49.3)
				.put(HudValue.SESSION_CORPSE_FINE, Range.ALL_TIME, 412.8)
				.put(HudValue.MINED_METAL, Range.SHAFT, 41.2)
				.put(HudValue.MINED_METAL, 301.3)
				.put(HudValue.MINED_METAL, Range.PER_HOUR, 98.6)
				.put(HudValue.MINED_METAL, Range.ALL_TIME, 2_140.7)
				.put(HudValue.FOSSIL_ESSENCE, Range.SHAFT, 283L)
				.put(HudValue.FOSSIL_ESSENCE, 1_131L)
				.put(HudValue.FOSSIL_ESSENCE, Range.PER_HOUR, 566L)
				.put(HudValue.FOSSIL_ESSENCE, Range.ALL_TIME, 6_412L)
				.put(HudValue.SPAWN_TIMER, 102_000L)
				.put(HudValue.DRYSTREAK, 12L)
				.pity(new TabListParser.Pity(1_498, 2_000))
				.efficiency(69L)
				.freezeIn(308_000L)
				.shaftGain(1_500_000.0)
				.campfireGain(-2_000_000.0)
				.closeCall(700_000.0)
				.keyCorpses("§7Tungsten §a+400.0k")
				.efficiencyTrack(List.of(0.74, 0.81, 0.78, 0.58, 0.70, 0.68, 0.69, 0.52, 0.62, 0.78, 0.62), 0.68)
				.recentSpawns(List.of(new Spawn(16_000, "UMBE"), new Spawn(4_000, "TITA"), new Spawn(79_000, "FAIR"),
						new Spawn(81_000, "JASP"), new Spawn(41_000, "TUNG"), new Spawn(42_000, "CITR"), new Spawn(80_000, "ONYX"),
						new Spawn(93_000, "JADE"), new Spawn(81_000, "UMBE"), new Spawn(91_000, "TITA"), new Spawn(78_000, "SAPP"),
						new Spawn(98_000, "JASP")))
				.put(HudValue.SINCE_LAST_SHAFT, 48_000L)
				.put(HudValue.PORTAL_LEFT, 18_000L)
				.put(HudValue.SHAFT_COOLDOWN, 12_000L)
				.put(HudValue.CORPSES_LOOTED, Range.SHAFT, 2L)
				.put(HudValue.CORPSES_LOOTED, 9L)
				.put(HudValue.CORPSES_LOOTED, Range.PER_HOUR, 28L)
				.put(HudValue.CORPSES_LOOTED, Range.ALL_TIME, 172L)
				.put(HudValue.SESSION_TIME, 1_142_000L)
				.put(HudValue.SHAFTS_TODAY, 11L)
				.pb("session_rate", "26.5")
				.pb("session_shafts", "22")
				.pb("shaft_powder", "27,429")
				.pb("shaft_gems", "391.0 Fine")
				.pb("shaft_metal", "303.3 Enchanted Tungsten")
				.pb("shaft_coins", "+10.0M")
				.pb("session_coin_rate", "+33.4M")
				.pb("drystreak_jasp", "9 (longest 18)")
				.shaftType(ShaftNames.defaults(), "JADE", "1")
				.put(HudValue.SHAFT_TIME, 134_000L)
				.put(HudValue.SHAFT_CORPSES, paint('9', "2/2 L") + " " + paint('8', "0/2 U"))
				.cold(-12)
				.put(HudValue.SHAFT_CAMPFIRES, 1L)
				.shaft(EntryShaft.examples().getFirst(), ShaftNames.defaults())
				.put(HudValue.COINS, Range.SHAFT, 2_431_000.0)
				.put(HudValue.COINS, 14_820_000.0)
				.put(HudValue.COINS, Range.PER_HOUR, 46_800_000.0)
				.put(HudValue.COINS, Range.ALL_TIME, 612_300_000.0)
				.put(HudValue.COINS_PER_SHAFT, 2_470_000.0)
				.put(HudValue.COINS_PER_SHAFT, Range.ALL_TIME, 1_486_000.0)
				.put(HudValue.OUTSIDE_COINS, 4_210_000.0)
				.put(HudValue.OUTSIDE_COINS, Range.PER_HOUR, 13_300_000.0)
				.put(HudValue.OUTSIDE_COINS, Range.ALL_TIME, 96_400_000.0)
				.goal(new Goal.Status(new Goal("divan_topaz", 0, 0, 0, false), 16_500_000.0,
						9_200_000, 19_200_000.0))
				.drops(Range.SESSION, exampleSession(1))
				.drops(Range.ALL_TIME, exampleSession(612.3 / 14.82))
				.drops(Range.SHAFT, exampleDrops(List.of(gem("Jasper", 45, 2.091), gem("Citrine", 6, 0.2), item("Suspicious Scrap", 1, 0.14)), List.of(),
						List.of(source("Mined gems", 2.091, gem("Jasper", 45, 2.091)), source("Corpse loot", 0.2, gem("Citrine", 6, 0.2)),
								source("Suspicious Scrap", 0.14, item("Suspicious Scrap", 1, 0.14)))))
				.consumables(Map.of(Consumable.PRISTINE_POTATO, 2_532_000L, Consumable.FILET_O_FORTUNE, 2_528_000L,
						Consumable.COLD_RESISTANCE, 1_814_000L, Consumable.FIESTA_FLASK, 712_000L))
				.deployable(new DeployableTimers.Shown(Deployables.defaults().byName("Will-o'-wisp"), 252_000L, true))
				.miningXpExample()
				.put(HudValue.FPS, 144L)
				.put(HudValue.PING, 42L)
				.put(HudValue.TPS, 19.9);
	}

	private static DropList exampleSession(double times) {
		DropList one = exampleDrops(List.of(gem("Jasper", 202, 9.27), item("Glossy Gemstone", 2, 2.9), gem("Jade", 78, 2.3), item("Refined Mineral", 7, 0.7),
				item("Suspicious Scrap", 5, 0.7), gem("Amber", 19, 0.6), gem("Aquamarine", 15, 0.5), gem("Citrine", 15, 0.5), gem("Sapphire", 14, 0.5),
				gem("Peridot", 9, 0.3), item("Enchanted Umber", 6, 0.2), item("Enchanted Glacite", 35, 0.1)),
				List.of(spent("Tungsten Key", 1, -3.5), spent(Consumable.PRISTINE_POTATO.item(), 1, -0.25)),
				List.of(source("Mined gems", 9.27, gem("Jasper", 202, 9.27)),
						source(DropList.OUTSIDE, 4.21, gem("Jade", 75, 2.2), item("Glossy Gemstone", 1, 1.45), item("Refined Mineral", 6, 0.56)),
						source("Corpse loot", 3.0, gem("Aquamarine", 15, 0.5), gem("Citrine", 15, 0.5), item("Suspicious Scrap", 3, 0.42)),
						source("Glossy Gemstones", 1.45, item("Glossy Gemstone", 1, 1.45)), source("Other drops", 0.36),
						source("Suspicious Scrap", 0.28, item("Suspicious Scrap", 2, 0.28))));
		return times == 1 ? one : times(one, times);
	}

	private static DropList times(DropList list, double times) {
		return new DropList(times(list.items(), times), times(list.spent(), times), list.unpriced(), list.ironman(), list.noPrices(),
				list.sources().stream().map(s -> new DropList.Source(times(s.row(), times), times(s.items(), times))).toList(), times(list.notCounted(), times));
	}

	private static List<DropList.Row> times(List<DropList.Row> rows, double times) {
		return rows.stream().map(row -> times(row, times)).toList();
	}

	private static DropList.Row times(DropList.Row row, double times) {
		return new DropList.Row(row.kind(), row.name(), row.count() * times, row.coins() * times, row.color());
	}

	private static DropList.Row spent(String name, double count, double millions) {
		return new DropList.Row(DropList.Kind.SPENT, name, count, millions * 1e6, ItemNames.current().color(name));
	}

	private static DropList exampleDrops(List<DropList.Row> items, List<DropList.Row> spent, List<DropList.Source> sources) {
		return new DropList(items, spent, 0, false, false, sources);
	}

	private static DropList.Source source(String name, double millions, DropList.Row... items) {
		return new DropList.Source(new DropList.Row(DropList.Kind.SOURCE, name, 0, millions * 1e6, 'f'), List.of(items));
	}

	private static DropList.Row gem(String gem, double fine, double millions) {
		String name = GemYield.fineName(gem);
		return new DropList.Row(DropList.Kind.GEM, name, fine, millions * 1e6, ItemNames.current().color(name));
	}

	private static DropList.Row item(String name, double count, double millions) {
		return new DropList.Row(DropList.Kind.ITEM, name, count, millions * 1e6, ItemNames.current().color(name));
	}

	private HudData pb(String key, String text) {
		return put(HudValue.PERSONAL_BEST, null, key, text);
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

	HudData set(HudValue value, Range range, Object v) {
		return put(value, range, v);
	}
}
