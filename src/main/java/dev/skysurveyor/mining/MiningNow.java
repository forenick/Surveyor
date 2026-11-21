package dev.skysurveyor.mining;

import java.util.function.BooleanSupplier;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;

// the shaft u're in (saved w/ its entry) + the tunnel loop (hud only). plain java, client thread
// a loop = from the 1st block after a shaft till the next one, or till LOOP_GAP_MILLIS w/o mining
public final class MiningNow {
	// display choices: hud shows - till then, same gap as a journal break
	public static final int HUD_MIN_BLOCKS = 10;
	public static final long LOOP_GAP_MILLIS = 2 * 60_000L;

	private final MiningMeter shaft = new MiningMeter();
	private final MiningMeter loop = new MiningMeter();
	private final BooleanSupplier inMines;
	private boolean inShaft;
	private long enteredAt = -1;
	// 1st hit of the loop, -1 = none yet
	private long loopFrom = -1;

	public MiningNow(BooleanSupplier inMines) {
		this.inMines = inMines;
	}

	// before the journal, a shaft left reads the shaft meter
	public void onEvent(ShaftEvent event, long now) {
		shaft.onEvent(event, now);
		loop.onEvent(event, now);
		switch (event) {
			case ShaftEntered entered -> {
				inShaft = true;
				enteredAt = entered.shaft().enteredAt();
				startLoop();
			}
			case ShaftLeft left -> inShaft = false;
			default -> {
			}
		}
	}

	// after the trackers world change, so the shaft left already has its numbers
	public void onWorldChange() {
		shaft.onWorldChange();
		loop.onWorldChange();
		loopFrom = -1;
		inShaft = false;
		enteredAt = -1;
	}

	// each new block hit + every tick still on one
	public void onHit(long now) {
		MiningMeter meter = meter(now);
		if (meter != null) meter.onHit(now);
	}

	public void onBreak(long now, String block, int ticks, boolean clean, int spread) {
		MiningMeter meter = meter(now);
		if (meter != null) meter.onBreak(now, block, ticks, clean, spread);
	}

	// null = blocks here dont count (hub, garden)
	private MiningMeter meter(long now) {
		if (inShaft) return shaft;
		if (!inMines.getAsBoolean()) return null;
		long last = loop.lastAt();
		if (last >= 0 && now - last > LOOP_GAP_MILLIS) startLoop();
		if (loopFrom < 0) loopFrom = now;
		return loop;
	}

	private void startLoop() {
		loop.startOver();
		loopFrom = -1;
	}

	public boolean inShaft() {
		return inShaft;
	}

	public boolean boosting() {
		return shaft.boosting() || loop.boosting();
	}

	// the shaft just left, for its journal entry
	public MiningStats shaftStats(long entered, long ended) {
		return shaft.stats(entered, ended);
	}

	// the hud line: this shaft, or this tunnel loop. null = -
	public MiningStats current(long now) {
		if (inShaft) return enteredAt < 0 ? null : shaft.stats(enteredAt, now);
		long last = loop.lastAt();
		if (loopFrom < 0 || last < 0 || now - last > LOOP_GAP_MILLIS) return null;
		return loop.stats(loopFrom, now);
	}

	// whole percent, null = - (under HUD_MIN_BLOCKS)
	public Long percent(long now) {
		MiningStats stats = current(now);
		if (stats == null || stats.blocks() < HUD_MIN_BLOCKS) return null;
		Double efficiency = Efficiency.of(stats);
		return efficiency == null ? null : Math.round(efficiency * 100);
	}
}
