package dev.skysurveyor.effects;

import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;

import dev.skysurveyor.hud.AlertTitle;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.sound.AlertSound;

// client thread. title + sound on this client only, sends nothing
public final class LiveRanOut {
	private final RanOutAlert alert = new RanOutAlert(AlertTitle.SHOW_MILLIS);
	private final LiveEffects effects;
	private final BooleanSupplier inMines;
	private final BooleanSupplier on;
	private final AlertTitle title;
	// ours on screen, null = none
	private EntryTitle.Text last;

	public LiveRanOut(LiveEffects effects, BooleanSupplier inMines, BooleanSupplier on, AlertTitle title) {
		this.effects = effects;
		this.inMines = inMines;
		this.on = on;
		this.title = title;
	}

	// after the effects tick
	public void onTick(Minecraft client) {
		long now = System.currentTimeMillis();
		alert.onRanOut(effects.takeRanOut());
		if (last != null && !title.showing(last, now)) {
			alert.onHidden();
			last = null;
		}
		RanOutAlert.Alert shown = alert.tick(now, inMines.getAsBoolean(), on.getAsBoolean(), effects.left().keySet());
		if (shown == null) return;
		last = RanOutAlert.text(shown.ended(), title.titles());
		title.show(last, now);
		if (shown.sound()) title.sound(client, AlertSound.EFFECT);
	}

	public void onWorldChange() {
		alert.onWorldChange();
	}

	// screenshot test
	public void show(List<Consumable> ended) {
		title.show(RanOutAlert.text(ended, title.titles()), System.currentTimeMillis());
	}
}
