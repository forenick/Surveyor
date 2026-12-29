package dev.skysurveyor.mining;

import java.util.Map;

public final class MiningStatsBuilder {
	private long millis = 700_000;
	private long setupMillis = 60_000;
	private int blocks = 1_000;
	private int spread = 100;
	private String block = "magenta_stained_glass";
	private Double ticks = 11.0;
	private Double boostTicks = 4.0;
	private long boostMillis = 140_000;
	private long pausedMillis;
	private Double blockTicks = 11.0;
	private Integer boostBlocks;
	private Double cold;
	private Map<Integer, Integer> coldRes;
	private Map<String, Integer> effects;
	private Double exactTicks;
	private Double exactBlockTicks;

	public static MiningStatsBuilder stats() {
		return new MiningStatsBuilder();
	}

	public MiningStats build() {
		return new MiningStats(millis, setupMillis, blocks, spread, block, ticks, boostTicks, boostMillis, pausedMillis, blockTicks, boostBlocks,
				cold, coldRes, effects, exactTicks, null, exactBlockTicks);
	}

	public MiningStatsBuilder millis(long value) {
		millis = value;
		return this;
	}

	public MiningStatsBuilder setup(long value) {
		setupMillis = value;
		return this;
	}

	public MiningStatsBuilder blocks(int value) {
		blocks = value;
		return this;
	}

	public MiningStatsBuilder spread(int value) {
		spread = value;
		return this;
	}

	public MiningStatsBuilder block(String value) {
		block = value;
		return this;
	}

	public MiningStatsBuilder ticks(Double value) {
		ticks = value;
		return this;
	}

	public MiningStatsBuilder boost(Double ticks, long millis) {
		boostTicks = ticks;
		boostMillis = millis;
		return this;
	}

	public MiningStatsBuilder noBoost() {
		return boost(null, 0);
	}

	public MiningStatsBuilder paused(long value) {
		pausedMillis = value;
		return this;
	}

	public MiningStatsBuilder blockTicks(Double value) {
		blockTicks = value;
		return this;
	}

	public MiningStatsBuilder exact(Double value) {
		exactTicks = value;
		exactBlockTicks = value;
		return this;
	}

	public MiningStatsBuilder boostBlocks(Integer value) {
		boostBlocks = value;
		return this;
	}

	public MiningStatsBuilder cold(Double value) {
		cold = value;
		return this;
	}

	public MiningStatsBuilder coldRes(Map<Integer, Integer> value) {
		coldRes = value;
		return this;
	}

	public MiningStatsBuilder effects(Map<String, Integer> value) {
		effects = value;
		return this;
	}
}
