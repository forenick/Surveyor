package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;

public final class EntryTitle {
	static final long FADE_IN_MILLIS = 250;
	static final long FADE_OUT_MILLIS = 500;
	static final long CHAT_SETTLE_MILLIS = 1_000;
	// the tab list shows the corpses about 2 seconds after the shaft id, 5 is a guess for slow servers
	static final long CHAT_CORPSES_MILLIS = 5_000;
	public static final String CHAT_PREFIX = "§b[Surveyor] ";

	public record Text(String title, List<String> lines, float alpha) {
	}

	public record Look(Text text, List<String> key) {
	}

	private final Function<Shaft, Look> look;
	private Shaft shaft;
	private long shownAt;
	private long changedAt;
	private List<String> lastKey;
	private Shaft chatShaft;
	private long chatSince;
	private long chatChangedAt;
	private List<String> chatKey;

	public EntryTitle(ShaftNames names, Predicate<String> hasFossil) {
		this(names, hasFossil, shaft -> null);
	}

	public EntryTitle(ShaftNames names, Predicate<String> hasFossil, Function<Shaft, String> verdict) {
		this(shaft -> look(EntryTemplate.DEFAULT, HudData.of(EntryShaft.atEntry(shaft, hasFossil, null, null, null), names),
				EntryShaft.atEntry(shaft, hasFossil, null, null, shaft.corpses().isEmpty() ? null : verdict.apply(shaft)), names));
	}

	public EntryTitle(Function<Shaft, Look> look) {
		this.look = look;
	}

	public static Look look(EntryTemplate template, HudData base, EntryShaft shaft, ShaftNames names) {
		EntryTemplate.Rendered shown = template.render(base.withShaft(shaft, names));
		// news is what starts the title time over: shaft lines and a verdict showing up, but not its coins moving
		// with the prices or any other HUD value in the template
		EntryTemplate.Rendered news = template.render(HudData.of(shaft.withVerdict(shaft.verdict() == null ? null : "v"), names));
		return new Look(new Text(shown.title() == null ? "" : shown.title(), shown.shown(), 1), news.key());
	}

	public void onEvent(ShaftEvent event, long now) {
		switch (event) {
			case ShaftEntered entered -> {
				shaft = entered.shaft();
				shownAt = now;
				changedAt = now;
				lastKey = null;
				chatShaft = entered.shaft();
				chatKey = null;
			}
			case ShaftLeft left -> {
				shaft = null;
				chatShaft = null;
			}
			default -> {
			}
		}
	}

	boolean running() {
		return shaft != null;
	}

	public Text text(long now, double seconds) {
		// the Mayhem message can come before the scoreboard has the shaft id, the title waits for the id
		if (shaft == null || shaft.id() == null) return null;
		Look shown = look.apply(shaft);
		if (!shown.key().equals(lastKey)) {
			if (lastKey != null) changedAt = now;
			lastKey = shown.key();
		}
		long left = Math.round(seconds * 1000) - (now - changedAt);
		if (left <= 0) {
			shaft = null;
			return null;
		}
		Text text = shown.text();
		if (text.title().isEmpty() && text.lines().isEmpty()) return null;
		float in = Math.min(1, (now - shownAt) / (float) FADE_IN_MILLIS);
		float out = Math.min(1, left / (float) FADE_OUT_MILLIS);
		return new Text(text.title(), text.lines(), Math.max(0, Math.min(in, out)));
	}

	// a line for the player's own chat, nothing is sent
	public String chat(long now) {
		if (chatShaft == null || chatShaft.id() == null) return null;
		Look shown = look.apply(chatShaft);
		if (chatKey == null) chatSince = now;
		if (!shown.key().equals(chatKey)) {
			chatKey = shown.key();
			chatChangedAt = now;
			return null;
		}
		if (now - chatChangedAt < CHAT_SETTLE_MILLIS) return null;
		if (chatShaft.corpses().isEmpty() && now - chatSince < CHAT_CORPSES_MILLIS) return null;
		chatShaft = null;
		return chatLine(shown.text());
	}

	public static String chatLine(Text text) {
		List<String> parts = new ArrayList<>();
		if (!text.title().isEmpty()) parts.add(text.title());
		parts.addAll(text.lines());
		if (parts.isEmpty()) return null;
		return CHAT_PREFIX + String.join("§8, ", parts.stream().map(p -> p.startsWith("§") ? p : "§f" + p).toList());
	}
}
