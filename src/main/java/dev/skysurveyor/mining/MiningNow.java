package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.PortalSpawned;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;

public final class MiningNow {
	public static final int HUD_MIN_BLOCKS = 10;
	public static final long LOOP_GAP_MILLIS = 2 * 60_000L;
	public static final long WINDOW_MILLIS = 60_000;
	public static final long STEP_MILLIS = 10_000;
	public static final int MAX_POINTS = 90;
	private static final long KEEP_MILLIS = 1_000;

	private final MiningMeter shaft = new MiningMeter();
	private final MiningMeter loop = new MiningMeter();
	private final BooleanSupplier inMines;
	private boolean inShaft;
	private long enteredAt = -1;
	private long loopFrom = -1;
	private MiningStats kept;
	private long keptAt;
	private final List<Double> points = new ArrayList<>();
	private long pointsKey = -1;
	private long lastPoint = -1;
	private final Predicate<String> gemBlock;
	private String lastGem; // the last block decides the odds of the shaft type, not the most mined one
	private String portalBlock; // taken when the portal spawns, the world change clears the loop
	private String spawnBlock;

	public MiningNow(BooleanSupplier inMines, Predicate<String> gemBlock) {
		this.inMines = inMines;
		this.gemBlock = gemBlock;
	}

	public void onEvent(ShaftEvent event, long now) {
		kept = null;
		shaft.onEvent(event, now);
		loop.onEvent(event, now);
		switch (event) {
			case PortalSpawned spawned when spawned.foundByYou() -> {
				portalBlock = inShaft || current(now) == null ? null : lastGem;
			}
			case ShaftEntered entered -> {
				inShaft = true;
				enteredAt = entered.shaft().enteredAt();
				spawnBlock = portalBlock;
				portalBlock = null;
				startLoop();
			}
			case ShaftLeft left -> inShaft = false;
			default -> {
			}
		}
	}

	public void onColdResistance(int value) {
		shaft.onColdResistance(value);
	}

	public void onEffects(Set<String> running) {
		shaft.onEffects(running);
	}

	public void onWorldChange() {
		kept = null;
		shaft.onWorldChange();
		loop.onWorldChange();
		lastGem = null;
		loopFrom = -1;
		inShaft = false;
		enteredAt = -1;
	}

	public void onHit(long now) {
		MiningMeter meter = meter(now);
		if (meter != null) meter.onHit(now);
	}

	public void onBreak(long now, String block, int ticks, boolean clean, int spread) {
		MiningMeter meter = meter(now);
		if (meter == null) return;
		meter.onBreak(now, block, ticks, clean, spread);
		if (meter == loop && gemBlock.test(block)) lastGem = block;
	}

	private MiningMeter meter(long now) {
		if (inShaft) return shaft;
		if (!inMines.getAsBoolean()) return null;
		long last = loop.lastAt();
		if (last >= 0 && now - last > LOOP_GAP_MILLIS) startLoop();
		if (loopFrom < 0) loopFrom = now;
		return loop;
	}

	private void startLoop() {
		kept = null;
		loop.startOver();
		lastGem = null;
		loopFrom = -1;
	}

	public boolean inShaft() {
		return inShaft;
	}

	public boolean boosting() {
		return shaft.boosting() || loop.boosting();
	}

	public String spawnBlock() {
		return spawnBlock;
	}

	public MiningStats shaftStats(long entered, long ended) {
		return shaft.stats(entered, ended);
	}

	public MiningStats current(long now) {
		if (inShaft) return enteredAt < 0 ? null : shaft.stats(enteredAt, now);
		long last = loop.lastAt();
		if (loopFrom < 0 || last < 0 || now - last > LOOP_GAP_MILLIS) return null;
		return loop.stats(loopFrom, now);
	}

	// the stats go through every block so far, late in a shaft that is too much for each HUD refresh
	// few blocks are quick, and there the HUD waits for the tenth
	private MiningStats recent(long now) {
		if (kept != null && kept.blocks() >= HUD_MIN_BLOCKS && now >= keptAt && now - keptAt < KEEP_MILLIS) return kept;
		kept = current(now);
		keptAt = now;
		return kept;
	}

	public List<Double> track(long now) {
		MiningStats stats = recent(now);
		long key = inShaft ? enteredAt : loopFrom;
		if (stats == null || key != pointsKey) {
			points.clear();
			pointsKey = stats == null ? -1 : key;
			lastPoint = -1;
		}
		if (stats == null || stats.blocks() < HUD_MIN_BLOCKS || lastPoint >= 0 && now - lastPoint < STEP_MILLIS) return List.copyOf(points);
		stats = current(now);
		// another block can be the main one by now, with fewer blocks
		if (stats == null || stats.blocks() < HUD_MIN_BLOCKS) return List.copyOf(points);
		long start = now - stats.millis();
		Double efficiency = (inShaft ? shaft : loop).window(Math.max(start, now - WINDOW_MILLIS), now, stats.block(), stats.ticks(), stats.boostTicks());
		if (efficiency != null) {
			points.add(capped(efficiency));
			if (points.size() > MAX_POINTS) points.removeFirst();
			lastPoint = now;
		}
		return List.copyOf(points);
	}

	public Long percent(long now) {
		MiningStats stats = recent(now);
		if (stats == null || stats.blocks() < HUD_MIN_BLOCKS) return null;
		Double efficiency = Efficiency.of(stats);
		return efficiency == null ? null : Math.round(capped(efficiency) * 100);
	}

	// a block now and then breaks a tick early, on few blocks that adds up to more than nonstop
	// only for the HUD: the calculator leaves out a saved shaft that is over
	private static double capped(double efficiency) {
		return Math.min(1, efficiency);
	}
}
