package dev.skysurveyor.mining;

import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.PortalSpawned;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.hud.EntryTitleOverlay;
import dev.skysurveyor.hud.LiveHud;

// client thread. title + sound on this client only, sends nothing
public final class LivePityStall {
	// display choices
	public static final long SHOW_MILLIS = 5_000;
	private static final long FADE_MILLIS = 500;
	private static final float PITCH = 0.7f;
	private static final float VOLUME = 0.8f;
	public static final EntryTitle.Text TEXT = new EntryTitle.Text("§cPity not going up", List.of("§7Switch lobbies to fix it"), 1);

	private final PityStall stall = new PityStall();
	private final TabListParser tabList = new TabListParser(TextPatterns.defaults());
	private final LiveTracker tracker;
	private final BooleanSupplier on;
	private long shownAt = Long.MIN_VALUE;

	public LivePityStall(LiveTracker tracker, BooleanSupplier on) {
		this.tracker = tracker;
		this.on = on;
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
		shownAt = Long.MIN_VALUE;
	}

	public void onTick(Minecraft client) {
		long now = System.currentTimeMillis();
		if (!stall.alert(now) || !on.getAsBoolean()) return;
		show(now);
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), PITCH, VOLUME));
	}

	// also the screenshot test
	public void show(long now) {
		shownAt = now;
	}

	public void render(GuiGraphicsExtractor graphics) {
		Minecraft client = Minecraft.getInstance();
		long left = shownAt == Long.MIN_VALUE ? 0 : SHOW_MILLIS - (System.currentTimeMillis() - shownAt);
		if (left <= 0 || client.gui.hud.isHidden() || LiveHud.modScreenOpen()) return;
		float alpha = Math.min(1, left / (float) FADE_MILLIS);
		EntryTitle.Text text = new EntryTitle.Text(TEXT.title(), TEXT.lines(), alpha);
		EntryTitleOverlay.draw(graphics, client.font, text, graphics.guiWidth() / 2f, graphics.guiHeight() / 2f, graphics.guiWidth() - 20, 1);
	}
}
