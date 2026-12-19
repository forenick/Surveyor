package dev.skysurveyor.mining;

import java.util.Map;

// saved in journal, new fields last
public record MiningStats(long millis, long setupMillis, int blocks, int spread, String block,
		Double ticks, Double boostTicks, long boostMillis, long pausedMillis, Double blockTicks, Integer boostBlocks, Double cold,
		Map<Integer, Integer> coldRes, Map<String, Integer> effects) {
	public MiningStats(long millis, long setupMillis, int blocks, int spread, String block, Double ticks, Double boostTicks, long boostMillis,
			long pausedMillis, Double blockTicks, Integer boostBlocks, Double cold, Map<Integer, Integer> coldRes) {
		this(millis, setupMillis, blocks, spread, block, ticks, boostTicks, boostMillis, pausedMillis, blockTicks, boostBlocks, cold, coldRes, null);
	}

	public MiningStats(long millis, long setupMillis, int blocks, int spread, String block, Double ticks, Double boostTicks, long boostMillis,
			long pausedMillis, Double blockTicks, Integer boostBlocks, Double cold) {
		this(millis, setupMillis, blocks, spread, block, ticks, boostTicks, boostMillis, pausedMillis, blockTicks, boostBlocks, cold, null);
	}

	public MiningStats(long millis, long setupMillis, int blocks, int spread, String block, Double ticks, Double boostTicks, long boostMillis,
			long pausedMillis) {
		this(millis, setupMillis, blocks, spread, block, ticks, boostTicks, boostMillis, pausedMillis, null, null, null);
	}

	public MiningStats(long millis, long setupMillis, int blocks, int spread, String block, Double ticks, Double boostTicks, long boostMillis,
			long pausedMillis, Double blockTicks) {
		this(millis, setupMillis, blocks, spread, block, ticks, boostTicks, boostMillis, pausedMillis, blockTicks, null, null);
	}

	public MiningStats(long millis, long setupMillis, int blocks, int spread, String block, Double ticks, Double boostTicks, long boostMillis,
			long pausedMillis, Double blockTicks, Integer boostBlocks) {
		this(millis, setupMillis, blocks, spread, block, ticks, boostTicks, boostMillis, pausedMillis, blockTicks, boostBlocks, null);
	}

	public Double shownTicks() {
		return blockTicks != null ? blockTicks : ticks;
	}
}
