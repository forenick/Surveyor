package dev.skysurveyor.journal;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.SacksChanged;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;

public final class PriceCheck {
	private final MiningClock clock = new MiningClock(MiningClock.Scope.SHAFT, () -> false);

	public void onBlockHit(long now) {
		clock.onBlockHit(now);
	}

	public boolean onEvent(ShaftEvent event, long now) {
		clock.onEvent(event, now);
		if (event instanceof ShaftEntered) clock.reset();
		return event instanceof SacksChanged sacks && clock.inShaft() && !sacks.added().isEmpty()
				&& clock.minedSince(OutsideMining.windowStart(sacks, now));
	}
}
