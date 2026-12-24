package dev.skysurveyor.journal;

import java.util.Map;

import dev.skysurveyor.data.MiningPlaces;
import dev.skysurveyor.detection.ShaftEvent.ZoneChanged;
import dev.skysurveyor.mining.TunnelMeter;
import dev.skysurveyor.money.ItemPrice;

// saved in mining.jsonl and elsewhere.jsonl: old lines use these field names, add new ones at the end
public record MiningEntry(int version, long sessionId, long at, Map<String, Long> items, boolean estimated,
		Map<String, ItemPrice> prices, Integer blocks, Integer spread, Double cold, Long minedMillis, Long boostMillis, String ability,
		String area, String zone) {
	public static final int VERSION = 1;
	private static final long TAIL_SLACK = 50;

	public MiningEntry(int version, long sessionId, long at, Map<String, Long> items, boolean estimated, Map<String, ItemPrice> prices) {
		this(version, sessionId, at, items, estimated, prices, null, null, null, null, null, null, null, null);
	}

	public boolean before(JournalEntry shaft) {
		// an estimated tail is saved while entering the shaft, so it can be a moment later than enteredAt
		return shaft.enteredAt() >= (estimated ? at - TAIL_SLACK : at);
	}

	public MiningEntry withPrices(Map<String, ItemPrice> prices) {
		return new MiningEntry(version, sessionId, at, items, estimated, prices, blocks, spread, cold, minedMillis, boostMillis, ability, area, zone);
	}

	public MiningEntry withTunnel(TunnelMeter.Counts counts) {
		return new MiningEntry(version, sessionId, at, items, estimated, prices, counts.blocks(), counts.spread(), counts.cold(), counts.minedMillis(),
				counts.boostMillis(), counts.ability(), area, zone);
	}

	public MiningEntry withZone(ZoneChanged minedIn) {
		if (minedIn == null) return this;
		return new MiningEntry(version, sessionId, at, items, estimated, prices, blocks, spread, cold, minedMillis, boostMillis, ability,
				minedIn.area(), minedIn.zone());
	}

	// lines from before the area was saved count as the tunnels
	public String place(MiningPlaces places) {
		return area == null ? places.withoutArea() : places.place(area, zone);
	}
}
