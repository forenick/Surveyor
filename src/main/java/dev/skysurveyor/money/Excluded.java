package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Breaks;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;

// shafts left out of the money (excluded.json), immutable so any thread reads it
// key = enteredAt: set once on entry, never rewritten, 2 shafts cant share a ms
// money sums take counted(), a shafts own coins (row, detail, toast) dont
public final class Excluded {
	public static final String FILE = "excluded.json";
	public static final Excluded NONE = new Excluded(Set.of(), new JsonObject());
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	private final Set<Long> shafts;
	// unknown keys, kept on save
	private final JsonObject rest;

	private Excluded(Set<Long> shafts, JsonObject rest) {
		this.shafts = shafts;
		this.rest = rest;
	}

	public static Excluded of(Set<Long> enteredAt) {
		return new Excluded(Collections.unmodifiableSet(new LinkedHashSet<>(enteredAt)), new JsonObject());
	}

	public boolean has(JournalEntry entry) {
		return shafts.contains(entry.enteredAt());
	}

	public boolean isEmpty() {
		return shafts.isEmpty();
	}

	public Set<Long> shafts() {
		return shafts;
	}

	// exit null = still inside, outside mining isnt a JournalEntry at all
	public static boolean canExclude(JournalEntry entry) {
		return entry != null && entry.exit() != null;
	}

	// same if it cant be excluded
	public Excluded toggle(JournalEntry entry) {
		if (!canExclude(entry)) return this;
		Set<Long> now = new LinkedHashSet<>(shafts);
		if (!now.remove(entry.enteredAt())) now.add(entry.enteredAt());
		return new Excluded(Collections.unmodifiableSet(now), rest);
	}

	// null for excluded ones, like a shaft w/o prices
	public <V> Function<JournalEntry, V> counted(Function<JournalEntry, V> values) {
		if (shafts.isEmpty()) return values;
		return entry -> has(entry) ? null : values.apply(entry);
	}

	// the ones in the money
	public List<JournalEntry> counted(List<JournalEntry> entries) {
		if (shafts.isEmpty()) return entries;
		return entries.stream().filter(entry -> !has(entry)).toList();
	}

	public int count(List<JournalEntry> entries) {
		if (shafts.isEmpty()) return 0;
		int count = 0;
		for (JournalEntry entry : entries) if (has(entry)) count++;
		return count;
	}

	// time inside the excluded ones
	public long insideMillis(List<JournalEntry> entries) {
		if (shafts.isEmpty()) return 0;
		long millis = 0;
		for (JournalEntry entry : entries) if (has(entry)) millis += entry.durationMillis();
		return millis;
	}

	// coins / h divide by this, the rest keeps rateMillis
	public long moneyMillis(SessionSummary session) {
		return moneyMillis(session, session.end());
	}

	public long moneyMillis(SessionSummary session, long now) {
		return Math.max(0, session.rateMillis(now) - offMillis(session, now));
	}

	// excluded time inside not already a break or pause, else a pause in one counts twice
	public long offMillis(SessionSummary session, long now) {
		if (shafts.isEmpty()) return 0;
		long until = Math.max(session.end(), now);
		List<BreakEntry> all = new ArrayList<>(session.breaks());
		for (JournalEntry entry : session.entries()) {
			// as a pause = counts whole
			if (has(entry)) all.add(new BreakEntry(BreakEntry.VERSION, entry.sessionId(), entry.enteredAt(), entry.endedAt(), "excluded"));
		}
		return Breaks.counted(all, session.start(), until) - Breaks.counted(session.breaks(), session.start(), until);
	}

	public long moneyMillis(long rateMillis, List<JournalEntry> entries) {
		return Math.max(0, rateMillis - insideMillis(entries));
	}

	public long moneyMillis(List<SessionSummary> sessions) {
		long millis = 0;
		for (SessionSummary session : sessions) millis += moneyMillis(session);
		return millis;
	}

	// null under JournalStats.MIN_RATE_MILLIS
	public Double perHour(SessionSummary session, double coins) {
		return perHour(session, coins, session.end());
	}

	public Double perHour(SessionSummary session, double coins, long now) {
		return JournalStats.perHour(coins, moneyMillis(session, now));
	}

	// throws on a broken file. odd items in the list skipped
	public static Excluded fromJson(String text) {
		JsonElement parsed = JsonParser.parseString(text);
		if (parsed == null || parsed.isJsonNull()) return NONE;
		if (!parsed.isJsonObject()) throw new JsonParseException("not an object");
		JsonObject json = parsed.getAsJsonObject().deepCopy();
		JsonElement list = json.remove("shafts");
		Set<Long> shafts = new LinkedHashSet<>();
		if (list != null && list.isJsonArray()) {
			for (JsonElement item : list.getAsJsonArray()) {
				if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isNumber()) shafts.add(item.getAsLong());
			}
		}
		return new Excluded(Collections.unmodifiableSet(shafts), json);
	}

	public String toJson() {
		JsonObject json = new JsonObject();
		JsonArray list = new JsonArray();
		for (long at : shafts) list.add(at);
		json.add("shafts", list);
		for (String key : rest.keySet()) json.add(key, rest.get(key).deepCopy());
		return GSON.toJson(json);
	}
}
