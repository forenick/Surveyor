package dev.skysurveyor.recorder;

import java.util.List;

public final class SoundFilter {
	private static final List<String> BLOCK_NOISE = List.of(".step", ".hit", ".break", ".place", ".fall");

	private SoundFilter() {
	}

	public static boolean keep(String id) {
		if (id.startsWith("ambient.") || id.startsWith("music.") || id.endsWith(".step")) return false;
		// Hypixel uses note block sounds as pings (Organ Donor), so those stay
		if (id.startsWith("block.") && !id.startsWith("block.note_block.")) {
			for (String noise : BLOCK_NOISE) {
				if (id.endsWith(noise)) return false;
			}
		}
		return true;
	}
}
