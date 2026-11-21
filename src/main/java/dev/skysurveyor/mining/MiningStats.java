package dev.skysurveyor.mining;

// saved w/ a journal entry (Docs/efficiency-design.md), new fields at the end
// millis = from the 1st block of the main kind to leaving, setupMillis = entering to that
// blocks = own, spread = gemstone spread on top. every kind
// ticks, boostTicks = break time averaged over the blocks, null = none broken in it
// boostMillis, pausedMillis both inside millis
public record MiningStats(long millis, long setupMillis, int blocks, int spread, String block,
		Double ticks, Double boostTicks, long boostMillis, long pausedMillis) {
}
