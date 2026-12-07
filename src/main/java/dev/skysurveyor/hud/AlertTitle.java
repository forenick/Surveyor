package dev.skysurveyor.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

// client thread. pity + effect alerts, newest wins. this client only, sends nothing
public final class AlertTitle {
	// display choices
	public static final long SHOW_MILLIS = 5_000;
	private static final long FADE_MILLIS = 500;
	private static final float PITCH = 0.7f;
	private static final float VOLUME = 0.8f;

	private EntryTitle.Text text;
	private long shownAt = Long.MIN_VALUE;

	// also the screenshot test
	public void show(EntryTitle.Text text, long now) {
		this.text = text;
		shownAt = now;
	}

	// false = another alert took over, or its time is up
	public boolean showing(EntryTitle.Text text, long now) {
		return this.text == text && shownAt != Long.MIN_VALUE && now - shownAt < SHOW_MILLIS;
	}

	public void sound(Minecraft client) {
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), PITCH, VOLUME));
	}

	public void clear() {
		shownAt = Long.MIN_VALUE;
	}

	public void render(GuiGraphicsExtractor graphics) {
		Minecraft client = Minecraft.getInstance();
		long left = shownAt == Long.MIN_VALUE || text == null ? 0 : SHOW_MILLIS - (System.currentTimeMillis() - shownAt);
		if (left <= 0 || client.gui.hud.isHidden() || LiveHud.modScreenOpen()) return;
		float alpha = Math.min(1, left / (float) FADE_MILLIS);
		EntryTitle.Text faded = new EntryTitle.Text(text.title(), text.lines(), alpha);
		EntryTitleOverlay.draw(graphics, client.font, faded, graphics.guiWidth() / 2f, graphics.guiHeight() / 2f, graphics.guiWidth() - 20, 1);
	}
}
