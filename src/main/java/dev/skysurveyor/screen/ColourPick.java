package dev.skysurveyor.screen;

import java.util.function.IntConsumer;

import io.wispforest.owo.ui.component.ColorPickerComponent;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;

import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.Settings;

// the colour of a setting. it saves a moment after the mouse stops, the colour shown follows right away
final class ColourPick {
	private static final int HEIGHT = 60;

	private final Setting.Swatch of;
	private final SettingsHost host;
	private final IntConsumer shown;
	private ColorPickerComponent picker;
	private boolean syncing;
	private Integer pending;
	private int pickedAt;

	ColourPick(Setting.Swatch of, SettingsHost host, IntConsumer shown) {
		this.of = of;
		this.host = host;
		this.shown = shown;
	}

	static Surface square(int rgb) {
		return Surface.flat(0xFF000000 | rgb).and(Surface.outline(0xFF000000));
	}

	private int saved() {
		return of.get().applyAsInt(host.settings());
	}

	boolean isOpen() {
		return picker != null;
	}

	ColorPickerComponent open(int width) {
		picker = new ColorPickerComponent();
		picker.horizontalSizing(Sizing.fixed(width));
		picker.verticalSizing(Sizing.fixed(HEIGHT));
		picker.showAlpha(false);
		picker.selectedColor(Color.ofRgb(saved()));
		picker.onChanged().subscribe(color -> {
			if (syncing) return;
			pending = color.rgb();
			pickedAt = host.ticks();
			shown.accept(pending);
		});
		return picker;
	}

	void close() {
		flush();
		picker = null;
	}

	// the settings with the colour that isn't saved yet
	Settings with(Settings settings) {
		return pending == null ? settings : of.set().apply(settings, pending);
	}

	void poll() {
		if (pending != null && host.ticks() - pickedAt >= NumberField.TYPE_DELAY) flush();
	}

	void flush() {
		if (pending == null) return;
		int rgb = pending;
		pending = null;
		host.apply(s -> of.set().apply(s, rgb));
	}

	void refresh() {
		if (pending != null) return;
		int rgb = saved();
		shown.accept(rgb);
		if (picker == null || picker.selectedColor().rgb() == rgb) return;
		syncing = true;
		try {
			picker.selectedColor(Color.ofRgb(rgb));
		} finally {
			syncing = false;
		}
	}
}
