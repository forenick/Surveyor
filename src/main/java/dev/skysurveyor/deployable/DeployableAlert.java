package dev.skysurveyor.deployable;

import dev.skysurveyor.ability.AbilityTimer;
import dev.skysurveyor.deployable.Deployables.Kind;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.settings.TitleSettings;

public final class DeployableAlert {
	static final long NONE_AFTER_MILLIS = 3_000;

	public enum Type {
		RAN_OUT, NONE
	}

	public record Alert(Type type, String name) {
		public boolean sound() {
			return type == Type.RAN_OUT;
		}

		public AlertText title() {
			return type == Type.RAN_OUT ? AlertText.DEPLOYABLE_OUT : AlertText.DEPLOYABLE_NONE;
		}
	}

	private long lastHit = -1;
	private long gemHit = -1;
	private long gemSince = -1;
	private boolean told;
	private boolean wasInShaft;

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
		boolean gems = gemHit >= 0 && now - gemHit <= AbilityTimer.MINING_MILLIS && gemHit - gemSince >= NONE_AFTER_MILLIS;
		if (shown != null || told || !gems) return null;
		told = true;
		return new Alert(Type.NONE, carried.name());
	}

	public static EntryTitle.Text text(Alert alert, TitleSettings titles) {
		return titles.text(alert.title(), alert.name());
	}
}
