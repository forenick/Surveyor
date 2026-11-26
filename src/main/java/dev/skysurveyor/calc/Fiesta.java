package dev.skysurveyor.calc;

import java.util.List;
import java.util.regex.Matcher;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.TextPatterns;

// is coles mining fiesta on (Docs/calculator-design.md, "Next slice"). read only, any thread
// election data names the perk, a fiesta only drop proves it, the tab list only knows whos in office
public final class Fiesta {
	// the 3 states gems per block, other drops + coins per spawn are kept apart for
	public enum State {
		// the perk decides, not who is in office: a minister cole can have another perk
		NONE("No Fiesta", ""),
		COLE("Fiesta", "_cole"),
		FLASK("Fiesta + flask", "_flask");

		private final String displayName;
		private final String keySuffix;

		State(String displayName, String keySuffix) {
			this.displayName = displayName;
			this.keySuffix = keySuffix;
		}

		public String displayName() {
			return displayName;
		}
	}

	public enum Source {
		ELECTION,
		DROP,
		TAB_LIST
	}

	// on null = unknown. at = when it was read
	public record Reading(Boolean on, Source source, long at) {
		static final Reading UNKNOWN = new Reading(null, null, 0);
	}

	// display choices: how long a reading counts. a term is 124 h
	static final long ELECTION_MAX_AGE = 2 * 3_600_000L;
	static final long OTHER_MAX_AGE = 6 * 3_600_000L;
	// flask share of the time inside. over = flask, under = cole, between = neither. display choices
	static final double FLASK_MOST = 0.9;
	static final double FLASK_LITTLE = 0.1;
	// a lag spike isnt flask time
	private static final long MAX_STEP = 1_000;

	private final TextPatterns patterns;
	private Boolean election;
	private long electionAt;
	private long dropAt = -1;
	private Boolean tab;
	private long tabAt;
	private long flaskMillis;
	private long lastTick = -1;

	public Fiesta(TextPatterns patterns) {
		this.patterns = patterns;
	}

	// api.hypixel.net/v2/resources/skyblock/election. a body w/o a mayor says nothing
	public synchronized void onElection(long now, JsonObject json) {
		Boolean perk = perk(json, patterns);
		if (perk == null) return;
		election = perk;
		electionAt = now;
	}

	// null = not election data. mayor.perks[].name + mayor.minister.perk.name (read 2026-11-25)
	static Boolean perk(JsonObject json, TextPatterns patterns) {
		JsonElement mayor = json.get("mayor");
		if (mayor == null || !mayor.isJsonObject()) return null;
		JsonObject m = mayor.getAsJsonObject();
		JsonElement perks = m.get("perks");
		if (perks != null && perks.isJsonArray()) {
			for (JsonElement perk : perks.getAsJsonArray()) {
				if (isFiesta(perk, patterns)) return true;
			}
		}
		JsonElement minister = m.get("minister");
		return minister != null && minister.isJsonObject() && isFiesta(minister.getAsJsonObject().get("perk"), patterns);
	}

	private static boolean isFiesta(JsonElement perk, TextPatterns patterns) {
		if (perk == null || !perk.isJsonObject()) return false;
		JsonElement name = perk.getAsJsonObject().get("name");
		return name != null && name.isJsonPrimitive() && patterns.matches("fiesta.perk", TextPatterns.strip(name.getAsString()));
	}

	// glossy gemstones + refined minerals only drop w/ the fiesta on (CW Glossy_Gemstone, Refined_Mineral). never says off
	public synchronized void onSacks(long now, List<ItemCount> added) {
		for (ItemCount item : added) {
			if (patterns.matches("fiesta.drop", item.item())) dropAt = now;
		}
	}

	// election widget, only on islands where the player has it. no cole = off, cole = on but the perk isnt named
	public synchronized void onTabList(long now, List<String> lines) {
		boolean seen = false;
		boolean cole = false;
		for (String line : lines) {
			String text = TextPatterns.clean(line);
			Matcher m = patterns.match("tab.mayor", text);
			if (m == null) m = patterns.match("tab.minister", text);
			if (m == null) continue;
			seen = true;
			if (patterns.matches("fiesta.candidate", m.group("name"))) cole = true;
		}
		if (!seen) return;
		tab = cole;
		tabAt = now;
	}

	public synchronized Reading reading(long now) {
		if (election != null && now - electionAt <= ELECTION_MAX_AGE) return new Reading(election, Source.ELECTION, electionAt);
		boolean drop = dropAt >= 0 && now - dropAt <= OTHER_MAX_AGE;
		boolean tabList = tab != null && now - tabAt <= OTHER_MAX_AGE;
		// newest wins, a drop also over a tab list w/o cole from before it
		if (drop && (!tabList || dropAt >= tabAt || tab)) return new Reading(true, Source.DROP, dropAt);
		if (tabList) return new Reading(tab, Source.TAB_LIST, tabAt);
		return Reading.UNKNOWN;
	}

	// null = unknown. the flask does nothing w/o the fiesta (CW Fiesta_Flask)
	public State state(long now, boolean flask) {
		Boolean on = reading(now).on();
		if (on == null) return null;
		return !on ? State.NONE : flask ? State.FLASK : State.COLE;
	}

	// every client tick. flask = its timer is running
	public synchronized void onTick(long now, boolean inShaft, boolean flask) {
		if (inShaft && flask && lastTick >= 0) flaskMillis += Math.max(0, Math.min(MAX_STEP, now - lastTick));
		lastTick = now;
	}

	public synchronized void onShaftEntered() {
		flaskMillis = 0;
	}

	// time w/ the flask running since the shaft was entered
	public synchronized long flaskMillis() {
		return flaskMillis;
	}

	// a saved shafts state. null = unknown, or the flask ran for part of it
	public static State of(Boolean fiesta, Long flaskMillis, long durationMillis) {
		if (fiesta == null) return null;
		if (!fiesta) return State.NONE;
		double share = flaskMillis == null || durationMillis <= 0 ? 0 : (double) flaskMillis / durationMillis;
		return share >= FLASK_MOST ? State.FLASK : share <= FLASK_LITTLE ? State.COLE : null;
	}

	// numbers kept per state
	public static boolean perState(NumberId id) {
		return id == NumberId.GEMS_PER_BLOCK || id == NumberId.OTHER || id == NumberId.COINS_PER_SPAWN;
	}

	// the number a typed key belongs to, null = not one of ours
	public static NumberId idOf(String key) {
		NumberId id = NumberId.byKey(key);
		if (id != null) return id;
		for (State state : State.values()) {
			if (state.keySuffix.isEmpty() || !key.endsWith(state.keySuffix)) continue;
			NumberId base = NumberId.byKey(key.substring(0, key.length() - state.keySuffix.length()));
			if (base != null && perState(base)) return base;
		}
		return null;
	}

	// config.json key of a typed number. the plain key = no cole, also while the fiesta is unknown
	public static String typedKey(NumberId id, State state) {
		return state == null || !perState(id) ? id.key() : id.key() + state.keySuffix;
	}
}
