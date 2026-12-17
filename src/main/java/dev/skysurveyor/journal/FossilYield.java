package dev.skysurveyor.journal;

import dev.skysurveyor.detection.Shaft;

public record FossilYield(int blocks, int samples, long shown) {
	public static final String ITEM = "Fossil Essence";

	public static FossilYield of(Shaft shaft) {
		if (shaft.fossilBlocks() == 0 && shaft.essenceSamples() == 0) return null;
		return new FossilYield(shaft.fossilBlocks(), shaft.essenceSamples(), shaft.essenceShown());
	}

	public long essence() {
		if (samples == 0) return 0;
		return Math.round((double) blocks * shown / samples);
	}
}
