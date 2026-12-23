package dev.skysurveyor.review;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.review.ReviewData.Mined;
import dev.skysurveyor.review.ReviewData.Opened;
import dev.skysurveyor.review.ReviewData.Session;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewData.Stay;

// what the prototype of this maths took in and gave back
record ReviewFixture(List<Session> sessions, Map<String, Double> gemPrices, List<Expected> reviews) {
	private static final Map<String, Stay> STAYS = Map.of("skip", Stay.SKIPPED, "part", Stay.PART, "full", Stay.FULL_SACK, "mined", Stay.MINED);
	private static final Map<String, Line> LINES = Map.ofEntries(Map.entry("types", Line.TYPES), Map.entry("corpses", Line.CORPSES),
			Map.entry("loot", Line.LOOT), Map.entry("drops", Line.DROPS), Map.entry("pristine", Line.PRISTINE), Map.entry("choice", Line.CHOICE),
			Map.entry("time", Line.TIME), Map.entry("setup", Line.SETUP), Map.entry("eff", Line.EFFICIENCY), Map.entry("boost", Line.BOOST),
			Map.entry("campfire", Line.CAMPFIRES), Map.entry("keys", Line.KEYS), Map.entry("skiptime", Line.SKIP_TIME), Map.entry("early", Line.EARLY),
			Map.entry("sack", Line.FULL_SACK), Map.entry("breaks", Line.BREAKS), Map.entry("search", Line.TO_PORTAL), Map.entry("spend", Line.SPENT),
			Map.entry("spawngem", Line.SPAWN_GEM), Map.entry("spawn", Line.SPAWN_TIME), Map.entry("tunnel", Line.TUNNEL),
			Map.entry("gpb", Line.GEMS_PER_BLOCK), Map.entry("speed", Line.SPEED), Map.entry("unmeasured", Line.NOT_MEASURED));

	record Expected(long id, double usual, double difference, Map<Line, Double> lines, Map<Line.Kind, Double> kinds, int usualSessions,
			double usualSeconds) {
	}

	static ReviewFixture read() {
		JsonObject json = JsonParser.parseString(OldSaves.read(Path.of("src/test/resources/review/session-review-fixture.json"))).getAsJsonObject();
		List<Session> sessions = new ArrayList<>();
		for (JsonElement e : json.getAsJsonArray("sessions")) sessions.add(session(e.getAsJsonObject()));
		List<Expected> reviews = new ArrayList<>();
		for (JsonElement e : json.getAsJsonArray("reviews")) reviews.add(expected(e.getAsJsonObject()));
		return new ReviewFixture(sessions, numbers(json.getAsJsonObject("prices").getAsJsonObject("perFine")), reviews);
	}

	ReviewData data(int session) {
		return new ReviewData(sessions.get(session), sessions.subList(0, session), gemPrices);
	}

	private static Expected expected(JsonObject o) {
		Map<Line, Double> lines = new HashMap<>();
		numbers(o.getAsJsonObject("lines")).forEach((key, coins) -> lines.put(LINES.get(key), coins));
		JsonObject kinds = o.getAsJsonObject("kinds");
		JsonObject usual = o.getAsJsonObject("usual");
		return new Expected(o.get("id").getAsLong(), number(o, "fair"), number(o, "diff"), lines,
				Map.of(Line.Kind.LUCK, number(kinds, "luck"), Line.Kind.PLAY, number(kinds, "play"), Line.Kind.UNEXPLAINED, number(kinds, "open")),
				usual.getAsJsonArray("sessions").size(), number(usual, "seconds"));
	}

	private static Session session(JsonObject o) {
		List<Shaft> shafts = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("shafts")) shafts.add(shaft(e.getAsJsonObject()));
		return new Session(o.get("id").getAsLong(), number(o, "T"), number(o, "Cout"), number(o, "Gout"), number(o, "idle"), number(o, "spent"), shafts);
	}

	private static Shaft shaft(JsonObject o) {
		Map<String, CorpseCount> corpses = new LinkedHashMap<>();
		o.getAsJsonObject("present").entrySet()
				.forEach(e -> corpses.put(e.getKey(), new CorpseCount(o.getAsJsonObject("looted_of").get(e.getKey()).getAsInt(), e.getValue().getAsInt())));
		List<Opened> opened = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("corpses")) {
			JsonObject corpse = e.getAsJsonObject();
			opened.add(new Opened(corpse.get("type").getAsString(), number(corpse, "loot"), number(corpse, "key")));
		}
		Double toPortal = o.get("search").isJsonNull() ? null : Double.valueOf(number(o, "search") / 1000);
		return new Shaft(o.get("code").getAsString(), text(o, "layout"), text(o, "state") == null ? null : Fiesta.State.valueOf(text(o, "state")),
				STAYS.get(o.get("kind").getAsString()), number(o, "t"), toPortal, text(o, "spawn_gem"), corpses, opened, number(o, "mined"),
				number(o, "drops"), number(o, "camp"), o.has("f") ? mined(o.getAsJsonObject("f")) : null);
	}

	private static Mined mined(JsonObject f) {
		JsonArray ticks = f.getAsJsonArray("ticks");
		return new Mined(number(f, "millis"), number(f, "setup"), number(f, "b"), ticks.get(0).getAsDouble(), ticks.get(1).getAsDouble(),
				number(f, "eff"), number(f, "sp"), number(f, "q"), number(f, "fl"));
	}

	private static Map<String, Double> numbers(JsonObject o) {
		Map<String, Double> numbers = new HashMap<>();
		o.entrySet().forEach(e -> numbers.put(e.getKey(), e.getValue().getAsDouble()));
		return numbers;
	}

	private static double number(JsonObject o, String key) {
		return o.get(key).getAsDouble();
	}

	private static String text(JsonObject o, String key) {
		return o.get(key).isJsonNull() ? null : o.get(key).getAsString();
	}
}
