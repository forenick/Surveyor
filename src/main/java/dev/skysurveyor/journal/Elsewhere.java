package dev.skysurveyor.journal;

import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.TextPatterns;

// mining on the islands without shafts, kept apart so nothing the shaft journal counts changes
final class Elsewhere {
	private final Supplier<String> place;
	private final LongSupplier sessionGap;
	private final OutsideMining mining;
	private Journal.Session session;
	private String sessionPlace;
	private long lastMined;

	Elsewhere(TextPatterns patterns, Supplier<String> place, LongSupplier sessionGap, Consumer<MiningEntry> listener, Predicate<String> gemBlock) {
		this.place = place;
		this.sessionGap = sessionGap;
		mining = new OutsideMining(patterns, () -> place.get() != null, this::active, listener, gemBlock);
	}

	void onBlockHit(long now) {
		mined(now);
		mining.onBlockHit(now);
	}

	void onBlockBreak(String block, int spread) {
		mining.onBlockBreak(block, spread);
	}

	void onEvent(ShaftEvent event, long now) {
		// a shaft's compaction shortfall comes off the mining on its own island
		if (event instanceof ShaftEntered || event instanceof ShaftLeft) return;
		if (event instanceof PickaxeAbility) mined(now);
		mining.onEvent(event, now);
	}

	void onWorldChange(long now) {
		mining.onWorldChange(now);
	}

	void end(long now) {
		Journal.Session ended = active(now);
		session = null;
		if (ended != null) mining.onSessionEnd(ended, now);
	}

	private Journal.Session active(long now) {
		return session == null || now - lastMined > sessionGap.getAsLong() ? null : session;
	}

	private void mined(long now) {
		String here = place.get();
		if (here == null) return;
		if (active(now) == null || !here.equals(sessionPlace)) session = new Journal.Session(now, 0, 0, 0);
		sessionPlace = here;
		lastMined = now;
	}
}
