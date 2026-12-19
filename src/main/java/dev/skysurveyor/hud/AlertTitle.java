package dev.skysurveyor.hud;

import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.TitleSettings;
import dev.skysurveyor.sound.AlertSound;

public final class AlertTitle {
	public static final long SHOW_MILLIS = 5_000;
	private static final long FADE_MILLIS = 500;

	private final Supplier<TitleSettings> titles;
	private AlertText alert;
	private EntryTitle.Text text;
	private long shownAt = Long.MIN_VALUE;
	private long showFor = SHOW_MILLIS;
	private TitleSettings exampleFor;
	private EntryTitle.Text example;

	public AlertTitle(Supplier<TitleSettings> titles) {
		this.titles = titles;
	}

	public TitleSettings titles() {
		return titles.get();
	}

	public void show(AlertText alert, EntryTitle.Text text, long now) {
		show(alert, text, now, SHOW_MILLIS);
	}

	public void show(AlertText alert, EntryTitle.Text text, long now, long millis) {
		this.alert = alert;
		this.text = text;
		shownAt = now;
		showFor = millis;
	}

	public boolean showing(AlertText alert, long now) {
		return this.alert == alert && shownAt != Long.MIN_VALUE && now - shownAt < showFor;
	}

	public static EntryTitle.Text example(TitleSettings titles) {
		return titles.text(AlertText.READY, "Mining Speed Boost");
	}

	public void sound(Minecraft client, AlertSound alert) {
		Surveyor.SOUNDS.play(client, alert);
	}

	public void clear() {
		shownAt = Long.MIN_VALUE;
	}

	public void render(GuiGraphicsExtractor graphics) {
		Minecraft client = Minecraft.getInstance();
		long left = shownAt == Long.MIN_VALUE || text == null ? 0 : showFor - (System.currentTimeMillis() - shownAt);
		if (left <= 0 || client.gui.hud.isHidden() || LiveHud.modScreenOpen()) return;
		float alpha = Math.min(1, left / (float) FADE_MILLIS);
		EntryTitle.Text faded = new EntryTitle.Text(text.title(), text.lines(), alpha);
		HudLayout.Box spot = Surveyor.HUD.layout().alerts;
		if (spot == null) {
			EntryTitleOverlay.draw(graphics, client.font, faded, graphics.guiWidth() / 2f, graphics.guiHeight() / 2f, graphics.guiWidth() - 20, 1);
			return;
		}
		TitleSettings shown = titles.get();
		if (shown != exampleFor) {
			exampleFor = shown;
			example = example(shown);
		}
		EntryTitleOverlay.drawAt(graphics, client.font, faded, example, spot);
	}
}
