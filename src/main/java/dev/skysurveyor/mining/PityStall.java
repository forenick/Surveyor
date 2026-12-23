package dev.skysurveyor.mining;

import dev.skysurveyor.detection.TabListParser;

// a game bug: pity sometimes stops going up in the tunnels until you swap lobbies
public final class PityStall {
	static final int BLOCKS = 30;
	static final long MILLIS = 15_000;
	// a rise this soon after your portal is a late tab list, pity goes back to 0 first
	static final long PORTAL_MILLIS = 45_000;

	private long pity = -1;
	private long changedAt;
	private int blocks;
	private long portalAt;
	// skip your own portal and pity still sits at 0 for a while. how long is unconfirmed, so wait for a rise
	private boolean afterPortal;
	private boolean alerted;

	public void onPity(long now, TabListParser.Pity value) {
		long next = value == null || value.now() >= value.max() ? -1 : value.now();
		if (next == pity) return;
		if (pity >= 0 && next > pity && now - portalAt >= PORTAL_MILLIS) afterPortal = false;
		pity = next;
		changedAt = now;
		blocks = 0;
		alerted = false;
	}

	public void onBreak(String block) {
		if (pity < 0 || afterPortal || !givesPity(block)) return;
		blocks++;
	}

	public void onPortal(long now) {
		portalAt = now;
		afterPortal = true;
		blocks = 0;
	}

	public void onWorldChange() {
		pity = -1;
		blocks = 0;
		alerted = false;
		afterPortal = false;
	}

	public boolean alert(long now) {
		if (alerted || pity < 0 || afterPortal || blocks < BLOCKS || now - changedAt < MILLIS) return false;
		alerted = true;
		return true;
	}

	static boolean givesPity(String block) {
		return block != null && (block.endsWith("_stained_glass") || block.endsWith("_stained_glass_pane") || block.equals("packed_ice"));
	}
}
