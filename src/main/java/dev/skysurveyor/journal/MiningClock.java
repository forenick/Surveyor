package dev.skysurveyor.journal;

import java.util.function.BooleanSupplier;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;

public final class MiningClock {
	public enum Scope {
		SHAFT,
		MINES_OUTSIDE_SHAFT,
		MINES_OR_SHAFT
	}

	private final Scope scope;
	private final BooleanSupplier inMiningArea;
	private boolean inShaft;
	private long lastAt = -1;

	public MiningClock(Scope scope, BooleanSupplier inMiningArea) {
		this.scope = scope;
		this.inMiningArea = inMiningArea;
	}

	public boolean onBlockHit(long now) {
		return mined(now);
	}

	public boolean onEvent(ShaftEvent event, long now) {
		switch (event) {
			case PickaxeAbility ability -> {
				return mined(now);
			}
			case ShaftEntered entered -> inShaft = true;
			case ShaftLeft left -> inShaft = false;
			default -> {
			}
		}
		return false;
	}

	public boolean inShaft() {
		return inShaft;
	}

	// the tab list lags a world change, so this can still be true just after entering a shaft
	public boolean inMines() {
		return inMiningArea.getAsBoolean();
	}

	public boolean inScope() {
		return switch (scope) {
			case SHAFT -> inShaft;
			case MINES_OUTSIDE_SHAFT -> !inShaft && inMines();
			case MINES_OR_SHAFT -> inShaft || inMines();
		};
	}

	public long lastAt() {
		return lastAt;
	}

	public boolean minedSince(long from) {
		return lastAt >= 0 && lastAt >= from;
	}

	public void reset() {
		lastAt = -1;
	}

	private boolean mined(long now) {
		if (!inScope()) return false;
		lastAt = now;
		return true;
	}
}
