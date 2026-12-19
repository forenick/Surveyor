package dev.skysurveyor.journal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

public final class DayText {
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
	private static final DateTimeFormatter DAY_YEAR = DateTimeFormatter.ofPattern("MMM d yyyy", Locale.ENGLISH);

	private DayText() {
	}

	public static LocalDate date(long millis, ZoneId zone) {
		return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate();
	}

	public static String clock(long millis, ZoneId zone) {
		return CLOCK.format(Instant.ofEpochMilli(millis).atZone(zone));
	}

	public static String day(long millis, ZoneId zone, long now) {
		LocalDate date = date(millis, zone);
		LocalDate today = date(now, zone);
		if (date.equals(today)) return "Today";
		if (date.equals(today.minusDays(1))) return "Yesterday";
		return (date.getYear() == today.getYear() ? DAY : DAY_YEAR).format(date);
	}

	public record Sessions(Collection<Long> ids, ZoneId zone, long now) {
		public static Sessions of(List<JournalEntry> entries, ZoneId zone, long now) {
			return new Sessions(entries.stream().map(JournalEntry::sessionId).distinct().toList(), zone, now);
		}

		public String name(long id) {
			String day = day(id, zone, now);
			return shared(id) ? day + " " + clock(id, zone) : day;
		}

		public String your(long id) {
			String day = day(id, zone, now);
			String time = shared(id) ? " " + clock(id, zone) : "";
			return Character.isDigit(day.charAt(day.length() - 1)) ? "your " + day + time + " session" : day.toLowerCase(Locale.ROOT) + "'s" + time + " session";
		}

		private boolean shared(long id) {
			LocalDate date = date(id, zone);
			return ids.stream().anyMatch(other -> other != id && date(other, zone).equals(date));
		}
	}
}
