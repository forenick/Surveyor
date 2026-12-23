package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudData;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.journal.PersonalBests.Def;
import dev.skysurveyor.journal.PersonalBests.Result;

// the saved list of personal bests, and what each one is over some sessions
final class PbResults {
	private List<JournalEntry> entries = List.of();
	private List<SessionSummary> sessions = List.of();
	private final Map<Def, Result> cache = new HashMap<>();
	private List<Object> cacheKey = List.of();

	void over(List<JournalEntry> entries, List<SessionSummary> sessions) {
		this.entries = entries;
		this.sessions = sessions;
		List<Object> key = Arrays.asList(entries.size(), entries.isEmpty() ? null : entries.getFirst(),
				entries.isEmpty() ? null : entries.getLast(), sessions.size(), Surveyor.MONEY.changes());
		if (key.equals(cacheKey)) return;
		cache.clear();
		cacheKey = key;
	}

	void forget() {
		cache.clear();
		cacheKey = List.of();
	}

	Result of(Def def) {
		return cache.computeIfAbsent(def, d -> PersonalBests.best(d, entries, sessions, Surveyor.MONEY.sessionMoney()));
	}

	List<Def> list() {
		return Surveyor.SETTINGS.get().personalBests().list();
	}

	void save(List<Def> list) {
		Surveyor.SETTINGS.change(s -> s.withPersonalBests(s.personalBests().withList(list)));
	}

	void remove(Def def) {
		List<Def> list = new ArrayList<>(list());
		if (list.remove(def)) save(list);
	}

	void put(Def original, Def def) {
		List<Def> list = new ArrayList<>(list());
		int index = original == null ? -1 : list.indexOf(original);
		if (index < 0) list.add(def);
		else list.set(index, def);
		save(list);
	}

	void move(int from, int to) {
		save(moved(list(), from, to));
	}

	// to is the gap it lands in, counted with the moved one still in its place
	static List<Def> moved(List<Def> list, int from, int to) {
		List<Def> out = new ArrayList<>(list);
		Def moved = out.remove(from);
		out.add(to > from ? to - 1 : to, moved);
		return out;
	}

	static int metalTier() {
		return Surveyor.MONEY.settings().metalTierUsed().tier();
	}

	static String text(Def def, Result result) {
		return HudData.pbText(def, result, metalTier());
	}

	static String colour(Def def, Result result) {
		return switch (def.type()) {
			case SHAFT_COINS, SESSION_COINS, SESSION_COIN_RATE -> Math.round(result.value()) < 0 ? "§c" : "§6";
			case SHAFT_POWDER, SESSION_POWDER, SHAFT_COLD -> "§b";
			case SHAFT_SPAWN, SESSION_SPAWN -> "§a";
			case SHAFT_LAPIS -> "§9";
			default -> "§f";
		};
	}

	static Runnable open(PageHost host, Result result) {
		if (result.entry() != null) return () -> host.openShaft(result.entry());
		return result.session() == null ? null : () -> host.openSession(result.session());
	}
}
