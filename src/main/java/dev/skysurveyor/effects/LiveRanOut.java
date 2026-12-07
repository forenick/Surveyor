package dev.skysurveyor.effects;

import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;

import dev.skysurveyor.hud.AlertTitle;

// client thread. title + sound on this client only, sends nothing
public final class LiveRanOut {
	private final RanOutAlert alert = new RanOutAlert(AlertTitle.SHOW_MILLIS);
	private final LiveEffects effects;
	private final BooleanSupplier inMines;
	private final BooleanSupplier on;
	private final AlertTitle title;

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
		RanOutAlert.Alert shown = alert.tick(now, inMines.getAsBoolean(), on.getAsBoolean(), effects.left().keySet());
		if (shown == null) return;
		title.show(RanOutAlert.text(shown.ended()), now);
		if (shown.sound()) title.sound(client);
	}

	public void onWorldChange() {
		alert.onWorldChange();
	}

	// screenshot test
	public void show(List<Consumable> ended) {
		title.show(RanOutAlert.text(ended), System.currentTimeMillis());
	}
}
