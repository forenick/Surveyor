package dev.skysurveyor.ability;

import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.mining.MiningMeter;
import dev.skysurveyor.settings.TitleSettings;

// a boost used now would still be on cooldown at the freeze, and that cooldown goes on after you leave
public final class BoostHold {
	public record Step(boolean holding, boolean title, boolean readyNow) {
	}

	private boolean titled;
	private boolean hold;

	public Step tick(long now, Long left, AbilityTimer timer, boolean on, boolean inMines) {
		AbilityTimer.View view = timer.view(now);
		Long cooldown = view == null ? null : timer.shaftLength(view.ability());
		hold = on && left != null && cooldown != null && left < cooldown;
		if (!hold) titled = false;
		boolean ready = view != null && view.phase() == AbilityTimer.Phase.READY;
		boolean title = hold && ready && !titled;
		if (title) titled = true;
		boolean readyNow = !hold && timer.alert(now, inMines);
		return new Step(hold && ready, title, readyNow);
	}

	public boolean holds() {
		return hold;
	}

	public static EntryTitle.Text text(String ability, TitleSettings titles) {
		String name = ability == null || MiningMeter.BOOST.equals(ability) ? "boost" : ability;
		return titles.text(AlertText.HOLD, name);
	}
}
