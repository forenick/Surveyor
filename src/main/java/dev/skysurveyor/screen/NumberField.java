package dev.skysurveyor.screen;

import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.settings.Setting;

// the box a number is typed in. it saves a moment after the last letter, or when it loses the focus
final class NumberField {
	static final int TYPE_DELAY = 10;
	private static final int LEAST = 44;
	private static final int PAD = 16;

	final TextBoxComponent box;
	private final Setting.Number number;
	private final SettingsHost host;
	private final Runnable changed; // what is typed can or can't be read now
	private String last;
	private boolean pending;
	private int typedAt;
	private boolean wasFocused;

	NumberField(Setting.Number number, SettingsHost host, int width, Runnable changed) {
		this.number = number;
		this.host = host;
		this.changed = changed;
		box = UIComponents.textBox(Sizing.fixed(width));
		box.verticalSizing(Sizing.fixed(PackButton.HEIGHT));
		box.setMaxLength(24);
		box.text(number.show(saved()));
		// the box cuts long text, so compare with what it holds
		last = box.getValue();
	}

	static int width(Font font, Setting.Number number) {
		int widest = Math.max(font.width(Setting.Number.format(number.max())), font.width(number.defaultText()));
		return Math.max(LEAST, widest + PAD);
	}

	private double saved() {
		return number.get().applyAsDouble(host.settings());
	}

	// Caxton cancels onValueChange, so owo's onChanged never fires: poll the text
	void poll() {
		boolean focused = box.isFocused();
		if (!box.getValue().equals(last)) {
			last = box.getValue();
			pending = true;
			typedAt = host.ticks();
			changed.run();
		}
		if (pending && (!focused || host.ticks() - typedAt >= TYPE_DELAY)) flush();
		else if (wasFocused && !focused) changed.run();
		wasFocused = focused;
	}

	void flush() {
		if (!pending && box.getValue().equals(last)) return;
		last = box.getValue();
		pending = false;
		Double value = number.parse(last);
		if (value == null || !host.apply(s -> number.set().apply(s, value))) changed.run();
	}

	// what's wrong with the text, or null when it can be read
	String refresh(boolean active) {
		box.setEditable(active);
		double value = saved();
		Double typed = number.parse(box.getValue());
		if (!box.isFocused() && (typed == null || typed != value)) {
			box.setValue(number.show(value));
			last = box.getValue();
			pending = false;
			typed = value;
		}
		return typed == null ? "§c" + number.hint() + ", still using " + number.show(value) : null;
	}
}
