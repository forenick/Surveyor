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
	private long miningSince = -1;
	// a title this shaft, no "none" after it
	private boolean told;
	private boolean wasInShaft;

	// own hits, mines + shafts
	public void onHit(long now) {
		if (lastHit < 0 || now - lastHit > AbilityTimer.MINING_MILLIS) miningSince = now;
		lastHit = now;
	}

	public void onWorldChange() {
		lastHit = -1;
		miningSince = -1;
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
		// hits spanning 3 s, one hit isnt mining for 3 s
		if (shown != null || told || !mining || lastHit - miningSince < NONE_AFTER_MILLIS) return null;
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
