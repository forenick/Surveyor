package dev.skysurveyor.settings;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.hud.EntryTemplate;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.within;

public record EntryTitleSettings(Boolean show, Double seconds, Boolean verdict, ShowIn showIn, String title, List<String> lines,
		String rules) {
	public static final double MIN_SECONDS = 1;
	public static final double MAX_SECONDS = 30;
	public static final EntryTitleSettings DEFAULTS = new EntryTitleSettings(null, null, null, null, null, null, null);

	public enum ShowIn {
		@SerializedName("title")
		TITLE("Title", "On screen when you enter."),
		@SerializedName("chat")
		CHAT("Chat", "A chat line only you see."),
		@SerializedName("both")
		BOTH("Both", "On screen and a chat line only you see.");

		public final String label;
		public final String tip;

		ShowIn(String label, String tip) {
			this.label = label;
			this.tip = tip;
		}

		public boolean title() {
			return this != CHAT;
		}

		public boolean chat() {
			return this != TITLE;
		}
	}

	public EntryTitleSettings {
		show = or(show, true);
		seconds = within(seconds, MIN_SECONDS, MAX_SECONDS, 5.0);
		verdict = or(verdict, true);
		showIn = or(showIn, ShowIn.TITLE);
		if (title != null || lines != null || rules != null) {
			EntryTemplate fallback = EntryTemplate.DEFAULT;
			EntryTemplate own = cut(new EntryTemplate(or(title, fallback.title()), or(lines, fallback.lines()), or(rules, fallback.rules())));
			boolean kept = !own.equals(fallback);
			title = kept ? own.title() : null;
			lines = kept ? own.lines() : null;
			rules = kept ? own.rules() : null;
		}
	}

	public boolean isShow() {
		return show;
	}

	public boolean isVerdict() {
		return verdict;
	}

	public EntryTemplate template() {
		EntryTemplate fallback = EntryTemplate.DEFAULT;
		return new EntryTemplate(title == null ? fallback.title() : title, lines == null ? fallback.lines() : lines,
				rules == null ? fallback.rules() : rules);
	}

	public EntryTitleSettings withShow(boolean value) {
		return new EntryTitleSettings(value, seconds, verdict, showIn, title, lines, rules);
	}

	public EntryTitleSettings withSeconds(double value) {
		return new EntryTitleSettings(show, value, verdict, showIn, title, lines, rules);
	}

	public EntryTitleSettings withVerdict(boolean value) {
		return new EntryTitleSettings(show, seconds, value, showIn, title, lines, rules);
	}

	public EntryTitleSettings withShowIn(ShowIn value) {
		return new EntryTitleSettings(show, seconds, verdict, value, title, lines, rules);
	}

	public EntryTitleSettings withTemplate(EntryTemplate template) {
		return new EntryTitleSettings(show, seconds, verdict, showIn, template.title(), template.lines(), template.rules());
	}

	private static EntryTemplate cut(EntryTemplate template) {
		List<String> lines = new ArrayList<>();
		for (String line : template.lines()) {
			if (lines.size() == EntryTemplate.MAX_LINES) break;
			lines.add(cut(line == null ? "" : line, EntryTemplate.TEXT_LIMIT));
		}
		return new EntryTemplate(cut(template.title(), EntryTemplate.TEXT_LIMIT), List.copyOf(lines), cut(template.rules(), EntryTemplate.RULES_LIMIT));
	}

	private static String cut(String text, int limit) {
		return text.length() > limit ? text.substring(0, limit) : text;
	}
}
