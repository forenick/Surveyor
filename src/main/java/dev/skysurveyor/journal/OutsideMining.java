package dev.skysurveyor.journal;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.Predicate;
import java.util.regex.Matcher;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.Compaction;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;
import dev.skysurveyor.detection.ShaftEvent.Pristine;
import dev.skysurveyor.detection.ShaftEvent.SacksChanged;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.ShaftEvent.StashTransfer;
import dev.skysurveyor.detection.ShaftEvent.Supercraft;
import dev.skysurveyor.detection.ShaftEvent.ZoneChanged;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mining.TunnelMeter;

public final class OutsideMining {
	private static final long SLACK_MILLIS = 2_000L;

	private final TextPatterns patterns;
	private final MiningClock clock;
	private final LongFunction<Journal.Session> session;
	private final Consumer<MiningEntry> listener;
	private final Map<String, Long> pristineSinceSacks = new LinkedHashMap<>();
	private final Map<String, Long> crafted = new HashMap<>();
	private final Compaction compaction = new Compaction();
	private final Map<String, long[]> reported = new HashMap<>();
	private long transferAt = -1;
	private long sacksAt = -1;
	private final TunnelMeter tunnel = new TunnelMeter(Journal.PAUSE_MILLIS);
	private final Predicate<String> gemBlock;
	private Owed owed;
	private ZoneChanged zone;
	// the zone of the last counted hit: by the time the Sacks message comes the player can be somewhere else
	private ZoneChanged minedIn;
	private long hitAt = -1;

	// mined before a session ended but not in a Sacks message yet: the next message goes to that session
	private record Owed(Journal.Session session, long at, long minedAt, Map<String, Long> pristine, ZoneChanged minedIn) {
	}

	public OutsideMining(TextPatterns patterns, BooleanSupplier inMiningArea, LongFunction<Journal.Session> session,
			Consumer<MiningEntry> listener, Predicate<String> gemBlock) {
		this.patterns = patterns;
		this.clock = new MiningClock(MiningClock.Scope.MINES_OUTSIDE_SHAFT, inMiningArea);
		this.session = session;
		this.listener = listener;
		this.gemBlock = gemBlock;
	}

	public void onBlockHit(long now) {
		if (!clock.onBlockHit(now)) return;
		tunnel.onMined(now);
		hitAt = now;
		minedIn = zone;
	}

	public void onBlockBreak(String block, int spread) {
		if (clock.inScope() && gemBlock.test(block)) tunnel.onBreak(spread);
	}

	public void onSessionEnd(Journal.Session ended, long now) {
		owed = clock.lastAt() > sacksAt ? new Owed(ended, now, clock.lastAt(), new LinkedHashMap<>(pristineSinceSacks), minedIn) : null;
	}

	public long owedMinedAt() {
		return owed == null ? -1 : owed.minedAt();
	}

	public void onEvent(ShaftEvent event, long now) {
		tunnel.onEvent(event, now);
		if (clock.onEvent(event, now)) {
			tunnel.onMined(now);
			// an ability counts as mining, but a block hit since the last Sacks message knows better where
			if (hitAt <= sacksAt) minedIn = zone;
			if (event instanceof PickaxeAbility used) tunnel.onAbility(used.ability());
		}
		switch (event) {
			case ShaftEntered entered -> {
				pristineSinceSacks.clear();
				crafted.clear();
				owed = null;
			}
			case ShaftLeft left -> {
				clock.reset();
				tunnel.onShaftLeft();
				compaction.owe(left.shaft().compactionOwed());
			}
			case Pristine pristine -> {
				if (clock.inScope()) add(pristineSinceSacks, pristine.gems());
			}
			case Supercraft craft -> {
				if (!clock.inShaft()) add(crafted, craft.result());
			}
			case StashTransfer transfer -> transferAt = now;
			case ZoneChanged moved -> zone = moved;
			case SacksChanged sacks -> onSacks(sacks, now);
			default -> {
			}
		}
	}

	public static Map<String, Double> fineGems(List<MiningEntry> mining, TextPatterns patterns) {
		Map<String, Double> gems = new HashMap<>();
		for (MiningEntry entry : mining) GemYield.fineByGem(entry.items(), patterns).forEach((gem, fine) -> gems.merge(gem, fine, Double::sum));
		Map<String, Double> sorted = new LinkedHashMap<>();
		gems.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed())
				.forEach(e -> sorted.put(e.getKey(), e.getValue()));
		return sorted;
	}

	public void onWorldChange(long now) {
		Owed late = owed;
		owed = null;
		if (!clock.inShaft() && !pristineSinceSacks.isEmpty() && clock.minedSince(now - Journal.PAUSE_MILLIS)) {
			Map<String, Long> before = late == null ? Map.of() : late.pristine();
			Map<String, Long> after = new LinkedHashMap<>();
			pristineSinceSacks.forEach((item, count) -> {
				long left = count - before.getOrDefault(item, 0L);
				if (left > 0) after.put(item, left);
			});
			if (late != null) emitTail(now, before, late);
			emitTail(now, after, null);
		}
		pristineSinceSacks.clear();
		crafted.clear();
		tunnel.onWorldChange();
		zone = null;
	}

	private void onSacks(SacksChanged sacks, long now) {
		if (!clock.inScope()) return;
		sacksAt = now;
		Map<String, Long> compacted = Compaction.of(sacks, crafted);
		Map<String, Long> items = new LinkedHashMap<>();
		for (ItemCount item : sacks.added()) {
			long count = item.count() - crafted.getOrDefault(item.item(), 0L);
			if (count > 0) items.merge(item.item(), count, Long::sum);
		}
		crafted.clear();
		pristineSinceSacks.clear();
		long from = windowStart(sacks, now);
		Owed late = owed != null && owed.minedAt() >= from ? owed : null;
		owed = null;
		// after a stash transfer the message can't tell what was mined, so none of it counts
		boolean transfer = transferAt >= 0 && transferAt >= from;
		if (transfer || !clock.minedSince(from)) {
			// not counted but in the sacks, so compacting them later must not take off mined items
			compaction.free(Compaction.own(sacks, compacted));
			tunnel.take();
			return;
		}
		if (items.isEmpty()) return;
		Compaction.beforeCompacting(items, compacted).forEach(this::remember);
		Map<String, Long> net = compaction.net(items, compacted);
		if (!net.isEmpty()) emit(now, net, false, late);
		else tunnel.take();
	}

	static long windowStart(SacksChanged sacks, long now) {
		return now - sacks.windowSeconds() * 1000L - SLACK_MILLIS;
	}

	private void emit(long now, Map<String, Long> items, boolean estimated, Owed late) {
		TunnelMeter.Counts counts = tunnel.take();
		Journal.Session current = late != null ? late.session() : session.apply(now);
		if (current == null) return;
		long at = late != null ? late.at() : now;
		listener.accept(new MiningEntry(MiningEntry.VERSION, current.id(), at, Collections.unmodifiableMap(new LinkedHashMap<>(items)), estimated,
				null).withTunnel(counts).withZone(late != null ? late.minedIn() : minedIn));
	}

	private void emitTail(long now, Map<String, Long> pristine, Owed late) {
		Map<String, Long> tail = tail(pristine);
		if (!tail.isEmpty()) emit(now, tail, true, late);
	}

	private Map<String, Long> tail(Map<String, Long> pristine) {
		Map<String, Long> tail = new LinkedHashMap<>();
		pristine.forEach((item, flawed) -> {
			tail.merge(item, flawed, Long::sum);
			Matcher m = patterns.match("gem.item", item);
			if (m == null || !"Flawed".equals(m.group("quality"))) return;
			long[] seen = reported.get(m.group("gem"));
			if (seen == null) return;
			long rough = GemYield.tailRough(flawed, seen[0], seen[1]);
			if (rough > 0) tail.merge(Ladder.gem().name(0, m.group("gem")), rough, Long::sum);
		});
		return tail;
	}

	private void remember(String item, long count) {
		Matcher m = patterns.match("gem.item", item);
		if (m == null) return;
		Integer tier = Ladder.gem().tier(item, m.group("gem"));
		if (tier != null && tier <= 1) reported.computeIfAbsent(m.group("gem"), gem -> new long[2])[tier] += count;
	}

	private static void add(Map<String, Long> totals, ItemCount item) {
		totals.merge(item.item(), item.count(), Long::sum);
	}
}
