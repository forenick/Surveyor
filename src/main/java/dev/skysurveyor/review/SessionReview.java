package dev.skysurveyor.review;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.review.ReviewData.Session;
import dev.skysurveyor.review.ReviewData.Shaft;

// a gain is coins minus the usual rate times the time they took. a session's gains add up to its difference
// with the usual, so splitting them up by cause can't lose or invent coins
public sealed interface SessionReview {
	// shorter than this the lines are one or two shafts blown up to an hour
	double SHORTEST_SECONDS = 20 * 60;
	int FEWEST_SHAFTS = 3;
	// luck the usual sessions had too, it comes off the usual so a lucky week doesn't make the next session look bad
	Set<Line> USUAL_LUCK = EnumSet.of(Line.TYPES, Line.CORPSES, Line.LOOT, Line.DROPS);

	// coins per hour. usual is at average luck, state is null when it isn't known
	record Reviewed(double perHour, double usual, Map<Line, Double> lines, Fiesta.State state, int usualSessions, double usualSeconds)
			implements SessionReview {
		public double difference() {
			return perHour - usual;
		}

		public double total(Line.Kind kind) {
			return lines.entrySet().stream().filter(e -> e.getKey().kind() == kind).mapToDouble(Map.Entry::getValue).sum();
		}
	}

	record TooShort() implements SessionReview {
	}

	record NotEnough(Fiesta.State state, double seconds, int mined) implements SessionReview {
	}

	record NoPrices() implements SessionReview {
	}

	static SessionReview of(ReviewData input) {
		Session session = input.session();
		if (session.seconds() < SHORTEST_SECONDS || session.shafts().size() < FEWEST_SHAFTS) return new TooShort();
		GameData data = GameData.defaults();
		// before the usual: without prices no shaft counts as mined, so that would say too few shafts
		if (data.gems().stream().anyMatch(gem -> input.gemPrices().get(gem.name()) == null)) return new NoPrices();
		Usual.Pool pool = Usual.Pool.of(session, input.before());
		if (!pool.enough()) return new NotEnough(session.state(), pool.seconds(), pool.mined());
		return review(session, pool, new Usual(session, pool, input.before(), data), input.gemPrices(), data);
	}

	private static Reviewed review(Session session, Usual.Pool pool, Usual usual, Map<String, Double> gemPrices, GameData data) {
		ShaftWalk walk = new ShaftWalk(usual, gemPrices, data);
		double hours = session.seconds() / 3600;
		int shafts = session.shafts().size();
		Map<Line, Double> gains = outside(session, usual);
		for (Shaft shaft : session.shafts()) walk.of(shaft).forEach((line, coins) -> gains.merge(line, coins, Double::sum));

		double usualLuck = (usual.tunnelGlossy - usual.glossyLuck) * session.tunnelSeconds();
		for (Map.Entry<Line, Double> e : walk.average(usual.shafts).entrySet()) {
			if (USUAL_LUCK.contains(e.getKey())) usualLuck += shafts * e.getValue();
			else gains.merge(e.getKey(), -shafts * e.getValue(), Double::sum);
		}
		gains.replaceAll((line, coins) -> coins / hours);
		double perHour = (usual.rate + usual.spent + usual.sold) * 3600 - usualLuck / hours;
		return new Reviewed(session.perHour(), perHour, gains, session.state(), pool.sessions().size(), pool.seconds());
	}

	private static Map<Line, Double> outside(Session session, Usual usual) {
		Map<Line, Double> gains = new EnumMap<>(Line.class);
		double tunnel = session.tunnelSeconds();
		List<Double> timed = session.shafts().stream().map(Shaft::search).filter(seconds -> seconds != null).toList();
		double extraSearch = timed.stream().mapToDouble(Double::doubleValue).sum() - timed.size() * usual.search;
		double secondsPerShaft = usual.tunnelSeconds / usual.shafts.size();
		double shaftGain = usual.shafts.stream().mapToDouble(usual::gain).sum() / usual.shafts.size();
		gains.put(Line.TUNNEL, session.tunnelCoins() - usual.tunnelCoins * tunnel);
		gains.put(Line.BREAKS, -usual.rate * (session.idle() - usual.idle * tunnel));
		gains.put(Line.SEARCH, -shaftGain * extraSearch / secondsPerShaft);
		gains.put(Line.SPAWN_TIME, shaftGain * (session.shafts().size() - (tunnel - extraSearch) / secondsPerShaft));
		gains.put(Line.SPENT, session.spent() - usual.spent * session.seconds());
		gains.put(Line.SOLD, session.sold() - usual.sold * session.seconds());
		gains.put(Line.DROPS, session.tunnelGlossy() - usual.glossyLuck * tunnel);
		return gains;
	}
}
