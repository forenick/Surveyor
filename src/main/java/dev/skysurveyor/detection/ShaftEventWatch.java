package dev.skysurveyor.detection;

import java.util.Locale;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;

public final class ShaftEventWatch {
	// the banner comes before the shaft id shows, and events in the mines use the same one
	// so outside a shaft only one right after a world change counts, 5 s is our pick
	static final long AFTER_WORLD_CHANGE_MILLIS = 5_000;

	private final TextPatterns patterns;
	private boolean inShaft;
	private long worldChangeAt = Long.MIN_VALUE;
	private String waiting;
	private String current;

	public ShaftEventWatch(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public void onWorldChange(long now) {
		worldChangeAt = now;
		inShaft = false;
		waiting = null;
		current = null;
	}

	public void onEvent(ShaftEvent event) {
		switch (event) {
			case ShaftEntered entered -> {
				inShaft = true;
				current = waiting;
				waiting = null;
			}
			case ShaftLeft left -> {
				inShaft = false;
				waiting = null;
				current = null;
			}
			default -> {
			}
		}
	}

	public void onChat(String legacy, long now) {
		Matcher m = patterns.match("shaft.event", TextPatterns.clean(legacy).strip());
		if (m == null) return;
		if (inShaft) current = name(m.group("name"));
		else if (worldChangeAt != Long.MIN_VALUE && now - worldChangeAt <= AFTER_WORLD_CHANGE_MILLIS) waiting = name(m.group("name"));
	}

	public String current() {
		return current;
	}

	static String name(String raw) {
		String text = raw.strip();
		if (!text.equals(text.toUpperCase(Locale.ROOT))) return text;
		StringBuilder out = new StringBuilder();
		boolean start = true;
		for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
			out.append(start && Character.isLetter(c) ? Character.toUpperCase(c) : c);
			start = c == ' ';
		}
		return out.toString();
	}
}
