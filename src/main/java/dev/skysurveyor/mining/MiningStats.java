package dev.skysurveyor.mining;

import java.util.Map;

// saved in journal.jsonl: old lines use these field names, add new ones at the end
public record MiningStats(long millis, long setupMillis, int blocks, int spread, String block,
		Double ticks, Double boostTicks, long boostMillis, long pausedMillis, Double blockTicks, Integer boostBlocks, Double cold,
		Map<Integer, Integer> coldRes, Map<String, Integer> effects, Double exactTicks, Double exactBoostTicks, Double exactBlockTicks) {
	// null exact ticks = the same as the whole count, or too few blocks to tell
	public MiningStats exact() {
		return new MiningStats(millis, setupMillis, blocks, spread, block, exactTicks != null ? exactTicks : ticks,
				exactBoostTicks != null ? exactBoostTicks : boostTicks, boostMillis, pausedMillis, exactBlockTicks != null ? exactBlockTicks : blockTicks,
				boostBlocks, cold, coldRes, effects, null, null, null);
	}

	public Double shownTicks() {
		return blockTicks != null ? blockTicks : ticks;
	}
}
