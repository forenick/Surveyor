package dev.skysurveyor.mining;

import java.util.Map;

// saved in journal.jsonl: old lines use these field names, add new ones at the end
public record MiningStats(long millis, long setupMillis, int blocks, int spread, String block,
		Double ticks, Double boostTicks, long boostMillis, long pausedMillis, Double blockTicks, Integer boostBlocks, Double cold,
		Map<Integer, Integer> coldRes, Map<String, Integer> effects) {
	public Double shownTicks() {
		return blockTicks != null ? blockTicks : ticks;
	}
}
