package dev.skysurveyor.journal;

import java.util.HashMap;
import java.util.Map;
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
	private final TextPatterns patterns;
	private final Supplier<String> place;
	private final LongSupplier sessionGap;
	private final Consumer<MiningEntry> listener;
	private final Predicate<String> gemBlock;
	// one per place: what the compactor still owes in one place must not come off the mining in another
	private final Map<String, OutsideMining> places = new HashMap<>();
	private Journal.Session session;
	private String sessionPlace;
	private long lastMined;

	Elsewhere(TextPatterns patterns, Supplier<String> place, LongSupplier sessionGap, Consumer<MiningEntry> listener, Predicate<String> gemBlock) {
		this.patterns = patterns;
		this.place = place;
		this.sessionGap = sessionGap;
		this.listener = listener;
		this.gemBlock = gemBlock;
	}

	void onBlockHit(long now) {
		OutsideMining here = here();
		if (here == null) return;
		mined(now);
		here.onBlockHit(now);
	}

	void onBlockBreak(String block, int spread) {
		OutsideMining here = here();
		if (here != null) here.onBlockBreak(block, spread);
	}

	void onEvent(ShaftEvent event, long now) {
		// a shaft's compaction shortfall comes off the mining on its own island
		if (event instanceof ShaftEntered || event instanceof ShaftLeft) return;
		if (here() != null && event instanceof PickaxeAbility) mined(now);
		for (OutsideMining mining : places.values()) mining.onEvent(event, now);
	}

	void onWorldChange(long now) {
		for (OutsideMining mining : places.values()) mining.onWorldChange(now);
	}

	void end(long now) {
		Journal.Session ended = active(now);
		session = null;
		if (ended != null) places.get(sessionPlace).onSessionEnd(ended, now);
	}

	// made at the first event in a place, so it has the zone before the first hit
	private OutsideMining here() {
		String name = place.get();
		if (name == null) return null;
		return places.computeIfAbsent(name, made -> new OutsideMining(patterns, () -> made.equals(place.get()),
				now -> made.equals(sessionPlace) ? active(now) : null, listener, gemBlock));
	}

	private Journal.Session active(long now) {
		return session == null || now - lastMined > sessionGap.getAsLong() ? null : session;
	}

	private void mined(long now) {
		String here = place.get();
		if (active(now) == null || !here.equals(sessionPlace)) session = new Journal.Session(now, 0, 0, 0);
		sessionPlace = here;
		lastMined = now;
	}
}
