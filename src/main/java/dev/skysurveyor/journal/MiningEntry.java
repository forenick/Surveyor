package dev.skysurveyor.journal;

import java.util.Map;

import dev.skysurveyor.mining.TunnelMeter;
import dev.skysurveyor.money.ItemPrice;

// saved file, new fields last
public record MiningEntry(int version, long sessionId, long at, Map<String, Long> items, boolean estimated,
		Map<String, ItemPrice> prices, Integer blocks, Integer spread, Double cold, Long minedMillis, Long boostMillis, String ability) {
	public static final int VERSION = 1;

	public MiningEntry(int version, long sessionId, long at, Map<String, Long> items, boolean estimated, Map<String, ItemPrice> prices) {
		this(version, sessionId, at, items, estimated, prices, null, null, null, null, null, null);
	}

	public MiningEntry withPrices(Map<String, ItemPrice> prices) {
		return new MiningEntry(version, sessionId, at, items, estimated, prices, blocks, spread, cold, minedMillis, boostMillis, ability);
	}

	public MiningEntry withTunnel(TunnelMeter.Counts counts) {
		return new MiningEntry(version, sessionId, at, items, estimated, prices, counts.blocks(), counts.spread(), counts.cold(), counts.minedMillis(),
				counts.boostMillis(), counts.ability());
	}
}
