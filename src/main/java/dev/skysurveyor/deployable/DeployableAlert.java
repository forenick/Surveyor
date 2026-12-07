package dev.skysurveyor.deployable;

import java.util.List;

import dev.skysurveyor.ability.AbilityTimer;
import dev.skysurveyor.deployable.Deployables.Kind;
import dev.skysurveyor.hud.EntryTitle;

// shaft only, u carry one (0.28.4 design). memory only
public final class DeployableAlert {
	// checklist-design B, display choice
	static final long NONE_AFTER_MILLIS = 3_000;

	public enum Type {
		RAN_OUT, NONE
	}

	public record Alert(Type type, String name) {
		public boolean sound() {
			return type == Type.RAN_OUT;
		}
	}

	private long lastHit = -1;
	// gem (+ metal) hits only, for "none" (nick 12-07)
	private long gemHit = -1;
	private long gemSince = -1;
	// a title this shaft, no "none" after it
	private boolean told;
	private boolean wasInShaft;

	// own hits, mines + shafts. gem = deployable_blocks.txt says it counts
	public void onHit(long now, boolean gem) {
		lastHit = now;
		if (!gem) return;
		if (gemHit < 0 || now - gemHit > AbilityTimer.MINING_MILLIS) gemSince = now;
		gemHit = now;
	}

	public void onWorldChange() {
		lastHit = -1;
		gemHit = -1;
		gemSince = -1;
		told = false;
		wasInShaft = false;
	}

	// every tick. carried null = none in the inventory, ranOut = the shown one just ran out. null = no title
	public Alert tick(long now, boolean inShaft, boolean on, Kind carried, DeployableTimers.Shown shown, Kind ranOut) {
		if (inShaft != wasInShaft) {
			wasInShaft = inShaft;
			told = false;
		}
		if (!inShaft || !on || carried == null) return null;
		boolean mining = lastHit >= 0 && now - lastHit <= AbilityTimer.MINING_MILLIS;
		if (ranOut != null && shown == null) {
			if (!mining) return null;
			told = true;
			return new Alert(Type.RAN_OUT, ranOut.name());
		}
		// gem hits spanning 3 s, stone + wool on the way to the corpses dont count (12-06 log)
		boolean gems = gemHit >= 0 && now - gemHit <= AbilityTimer.MINING_MILLIS && gemHit - gemSince >= NONE_AFTER_MILLIS;
		if (shown != null || told || !gems) return null;
		told = true;
		return new Alert(Type.NONE, carried.name());
	}

	// display choices
	public static EntryTitle.Text text(Alert alert) {
		return switch (alert.type()) {
			case RAN_OUT -> new EntryTitle.Text("§c" + alert.name() + " ran out", List.of(), 1);
			case NONE -> new EntryTitle.Text("§cNo " + alert.name(), List.of("§7None active in this shaft"), 1);
		};
	}
}
