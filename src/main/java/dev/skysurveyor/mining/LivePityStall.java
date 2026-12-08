package dev.skysurveyor.mining;

import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;

import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.PortalSpawned;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.AlertTitle;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.sound.AlertSound;

// client thread. title + sound on this client only, sends nothing
public final class LivePityStall {
	// display choice
	public static final EntryTitle.Text TEXT = new EntryTitle.Text("§cPity not going up", List.of("§7Switch lobbies to fix it"), 1);

	private final PityStall stall = new PityStall();
	private final TabListParser tabList = new TabListParser(TextPatterns.defaults());
	private final LiveTracker tracker;
	private final BooleanSupplier on;
	private final AlertTitle title;

	public LivePityStall(LiveTracker tracker, BooleanSupplier on, AlertTitle title) {
		this.tracker = tracker;
		this.on = on;
		this.title = title;
	}

	private boolean inTunnels() {
		return tracker.inMiningArea() && tracker.currentShaft() == null;
	}

	public void onPoll(LiveTracker.Poll poll) {
		stall.onPity(poll.at(), inTunnels() ? tabList.pity(poll.tab()) : null);
	}

	public void onBreak(String block) {
		if (inTunnels()) stall.onBreak(System.currentTimeMillis(), block);
	}

	public void onEvent(ShaftEvent event) {
		if (event instanceof PortalSpawned portal && portal.foundByYou()) stall.onPortal(System.currentTimeMillis());
	}

	public void onWorldChange() {
		stall.onWorldChange();
		title.clear();
	}

	public void onTick(Minecraft client) {
		long now = System.currentTimeMillis();
		if (!stall.alert(now) || !on.getAsBoolean()) return;
		show(now);
		title.sound(client, AlertSound.PITY);
	}

	// also the screenshot test
	public void show(long now) {
		title.show(TEXT, now);
	}
}
