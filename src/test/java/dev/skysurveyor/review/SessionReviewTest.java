package dev.skysurveyor.review;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.review.ReviewData.Session;
import dev.skysurveyor.review.ReviewData.Shaft;
import dev.skysurveyor.review.ReviewData.Stay;
import dev.skysurveyor.review.ReviewFixture.Expected;
import dev.skysurveyor.review.SessionReview.NoPrices;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.review.SessionReview.TooShort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionReviewTest {
	private static final ReviewFixture FIXTURE = ReviewFixture.read();
	private static final double YELLOW_UP_TO = GameData.defaults().start("close_call");
	private static final long LEFT_AN_AMBER_EARLY = 1797628899956L;

	private static SessionReview review(ReviewData data) {
		return SessionReview.of(data, YELLOW_UP_TO);
	}

	@Test
	void sameReviewsAsThePrototype() {
		Map<Long, Reviewed> reviews = new HashMap<>();
		for (int i = 0; i < FIXTURE.sessions().size(); i++) {
			if (review(FIXTURE.data(i)) instanceof Reviewed review) reviews.put(FIXTURE.sessions().get(i).id(), review);
		}
		assertEquals(FIXTURE.reviews().stream().map(Expected::id).sorted().toList(), reviews.keySet().stream().sorted().toList());
		for (Expected expected : FIXTURE.reviews()) {
			Reviewed review = reviews.get(expected.id());
			assertEquals(expected.usual(), review.usual(), 1, "usual " + expected.id());
			assertEquals(expected.difference(), review.difference(), 1, "difference " + expected.id());
			assertEquals(expected.usualSessions(), review.usualSessions());
			assertEquals(expected.usualSeconds(), review.usualSeconds(), 1e-6);
			for (Line line : Line.values()) {
				double was = expected.lines().getOrDefault(line, 0.0);
				double now = review.lines().getOrDefault(line, 0.0);
				assertEquals(was, now, 1, line + " " + expected.id());
			}
			expected.kinds().forEach((kind, coins) -> assertEquals(coins, review.total(kind), 1, kind + " " + expected.id()));
		}
	}

	private static ReviewData data(long id) {
		return FIXTURE.data(FIXTURE.sessions().stream().map(Session::id).toList().indexOf(id));
	}

	private static ReviewData reviewed() {
		return data(FIXTURE.reviews().getLast().id());
	}

	@Test
	void noReviewOfAShortSession() {
		ReviewData data = reviewed();
		Session s = data.session();
		Session tooShort = new Session(s.id(), SessionReview.SHORTEST_SECONDS - 1, s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), 0, 0, s.shafts());
		assertInstanceOf(TooShort.class, review(new ReviewData(tooShort, data.before(), data.gemPrices())));
		Session twoShafts = new Session(s.id(), s.seconds(), s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), 0, 0, s.shafts().subList(0, 2));
		assertInstanceOf(TooShort.class, review(new ReviewData(twoShafts, data.before(), data.gemPrices())));
	}

	@Test
	void saysHowMuchUsualThereIs() {
		ReviewData data = reviewed();
		Session last = data.before().reversed().stream().filter(s -> s.state() == data.session().state() && s.seconds() >= Usual.SHORTEST_SECONDS)
				.findFirst().orElseThrow();
		NotEnough missing = assertInstanceOf(NotEnough.class, review(new ReviewData(data.session(), List.of(last), data.gemPrices())));
		assertEquals(new NotEnough(data.session().state(), last.seconds(), last.mined()), missing);
	}

	@Test
	void theUsualDoesNotLeanOnTheSession() {
		ReviewData data = reviewed();
		Session s = data.session();
		Session slower = new Session(s.id(), s.seconds(), s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), 0, 0, s.shafts().subList(0, 3));
		Reviewed whole = (Reviewed) review(data);
		Reviewed fewer = (Reviewed) review(new ReviewData(slower, data.before(), data.gemPrices()));
		assertEquals(whole.usual(), fewer.usual(), 0.01);
		assertEquals(fewer.difference(), fewer.lines().values().stream().mapToDouble(Double::doubleValue).sum(), 1);
	}

	@Test
	void leavingAShaftNotWorthMiningIsNoEarlyExit() {
		ReviewData data = data(LEFT_AN_AMBER_EARLY);
		assertTrue(((Reviewed) review(data)).lines().containsKey(Line.EARLY));
		Map<String, Double> prices = new HashMap<>(data.gemPrices());
		prices.put("Amber", 0.0);
		Reviewed worthless = (Reviewed) review(new ReviewData(data.session(), data.before(), prices));
		assertEquals(0, worthless.lines().getOrDefault(Line.EARLY, 0.0));
	}

	@Test
	void aRareDropIsLuckOfItsOwn() {
		ReviewData data = reviewed();
		Session s = data.session();
		Session lucky = new Session(s.id(), s.seconds(), s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), s.sold(), 30_000_000, s.shafts());
		Reviewed plain = (Reviewed) review(data);
		Reviewed with = (Reviewed) review(new ReviewData(lucky, data.before(), data.gemPrices()));
		double hourly = 30_000_000.0 * 3600 / s.seconds();
		assertEquals(hourly, with.lines().get(Line.RARE_DROPS), 1);
		assertEquals(plain.total(Line.Kind.LUCK) + hourly, with.total(Line.Kind.LUCK), 1);
		assertEquals(plain.total(Line.Kind.PLAY), with.total(Line.Kind.PLAY), 1);
		assertEquals(plain.usual(), with.usual(), 0.01);
	}

	private static Session withPet(Session s, double flawedPerCorpse) {
		List<Shaft> shafts = s.shafts().stream().map(x -> new Shaft(x.type(), x.layout(), x.state(), x.stay(), x.seconds(), x.spawnGem(), x.corpses(),
				x.opened(), flawedPerCorpse, x.gems(), x.drops(), x.campfires(), x.mined())).toList();
		return new Session(s.id(), s.seconds(), s.tunnelCoins(), s.tunnelGlossy(), s.idle(), s.spent(), s.sold(), s.rareLuck(), shafts);
	}

	private static Shaft notMined(Shaft s, Stay stay) {
		return new Shaft(s.type(), s.layout(), s.state(), stay, s.seconds(), s.spawnGem(), s.corpses(), s.opened(), s.flawedPerCorpse(), s.gems(),
				s.drops(), s.campfires(), null);
	}

	@Test
	void anotherPetIsNoPlay() {
		ReviewData data = reviewed();
		List<Session> golem = data.before().stream().map(s -> withPet(s, 0.01)).toList();
		Reviewed with = (Reviewed) review(new ReviewData(withPet(data.session(), 0.01), golem, data.gemPrices()));
		Reviewed without = (Reviewed) review(new ReviewData(withPet(data.session(), 0), golem, data.gemPrices()));
		assertEquals(0, with.lines().get(Line.PET), 1);
		assertTrue(without.lines().get(Line.PET) < -1_000_000, "pet " + without.lines().get(Line.PET));
		assertEquals(with.difference(), without.difference(), 1);
		assertEquals(without.difference(), without.lines().values().stream().mapToDouble(Double::doubleValue).sum(), 1);
	}

	@Test
	void aCloseCallCountsMoreTheFurtherItIsOff() {
		assertEquals(0, ShaftWalk.counted(4, 5), 1e-9);
		assertEquals(0, ShaftWalk.counted(5, 5), 1e-9);
		assertEquals(0.5, ShaftWalk.counted(7.5, 5), 1e-9);
		assertEquals(1, ShaftWalk.counted(10, 5), 1e-9);
		assertEquals(1, ShaftWalk.counted(50, 5), 1e-9);
	}

	@Test
	void aCloseCallIsWithinThePlayersOwnBand() {
		ReviewData data = data(LEFT_AN_AMBER_EARLY);
		Map<Line, Double> normal = ((Reviewed) review(data)).lines();
		Map<Line, Double> noBand = ((Reviewed) SessionReview.of(data, 0)).lines();
		Map<Line, Double> coins = ((Reviewed) SessionReview.of(data, 1e9)).lines();
		double both = normal.get(Line.CHOICE) + normal.get(Line.CLOSE_CALLS);
		assertTrue(normal.get(Line.CHOICE) < -1_000_000);
		assertEquals(0, noBand.get(Line.CLOSE_CALLS), 1);
		assertEquals(both, noBand.get(Line.CHOICE), 1);
		assertEquals(0, coins.get(Line.CHOICE), 1);
		assertEquals(both, coins.get(Line.CLOSE_CALLS), 1);
	}

	@Test
	void luckDoesNotDependOnTheChoice() {
		GameData game = GameData.defaults();
		for (Expected review : FIXTURE.reviews()) {
			ReviewData data = data(review.id());
			Usual usual = new Usual(data.session(), Usual.Pool.of(data.session(), data.before()), data.before(), game);
			ShaftWalk walk = new ShaftWalk(usual, data.gemPrices(), game, YELLOW_UP_TO);
			for (Shaft s : data.session().shafts()) {
				Map<Line, Double> stayed = walk.of(notMined(s, Stay.PART));
				Map<Line, Double> skipped = walk.of(notMined(s, Stay.SKIPPED));
				assertEquals(stayed.get(Line.TYPES), skipped.get(Line.TYPES));
				assertEquals(stayed.get(Line.CORPSES), skipped.get(Line.CORPSES));
			}
		}
	}

	@Test
	void sessionsWithoutTunnelsAreNoUsual() {
		ReviewData data = reviewed();
		List<Session> onlyInside = data.before().stream().map(s -> new Session(s.id(), s.shafts().stream().mapToDouble(Shaft::seconds).sum(),
				0, 0, 0, s.spent(), 0, 0, s.shafts())).toList();
		assertInstanceOf(NotEnough.class, review(new ReviewData(data.session(), onlyInside, data.gemPrices())));
	}

	@Test
	void noReviewWithoutEveryGemPrice() {
		ReviewData data = reviewed();
		Map<String, Double> prices = new HashMap<>(data.gemPrices());
		prices.remove("Opal");
		assertInstanceOf(NoPrices.class, review(new ReviewData(data.session(), data.before(), prices)));
	}

	private static Shaft lasting(Shaft s, double seconds) {
		return new Shaft(s.type(), s.layout(), s.state(), s.stay(), seconds, s.spawnGem(), s.corpses(), s.opened(), s.flawedPerCorpse(), s.gems(),
				s.drops(), s.campfires(), s.mined());
	}

	@Test
	void whatDoublesLeaveIsNoTunnelTime() {
		Session session = reviewed().session();
		Session noTunnels = new Session(1, 1111.005, 0, 0, 31.005, 0, 0, 0, session.shafts().subList(0, 2).stream().map(s -> lasting(s, 540)).toList());
		assertEquals(0, noTunnels.tunnelSeconds(), 1e-9);
		assertTrue(noTunnels.tunnelSeconds() > 0);
		assertEquals(List.of(), Usual.Pool.of(session, List.of(noTunnels)).sessions());
	}

	@Test
	void linesAddUpWhenTheShaftsAreLongerThanTheSession() {
		ReviewData data = reviewed();
		Session s = data.session();
		Session shorter = new Session(s.id(), s.shafts().stream().mapToDouble(Shaft::seconds).sum() - 180, s.tunnelCoins(), s.tunnelGlossy(), 0,
				s.spent(), 0, 0, s.shafts());
		Reviewed review = (Reviewed) review(new ReviewData(shorter, data.before(), data.gemPrices()));
		assertEquals(review.difference(), review.lines().values().stream().mapToDouble(Double::doubleValue).sum(), 1);
	}

	@Test
	void minedMetalIsNoQuickSkip() {
		ReviewData data = reviewed();
		GameData game = GameData.defaults();
		Usual usual = new Usual(data.session(), Usual.Pool.of(data.session(), data.before()), data.before(), game);
		ShaftWalk walk = new ShaftWalk(usual, data.gemPrices(), game, YELLOW_UP_TO);
		Shaft s = data.session().shafts().getFirst();
		Shaft metal = new Shaft("TUNG", "TUNG_1", s.state(), Stay.PART, 600, null, Map.of(), List.of(), 0, 0, 40_000_000, 0, null);
		assertFalse(walk.of(metal).containsKey(Line.SKIP_TIME));
		assertTrue(walk.of(metal).get(Line.NOT_MEASURED) > 0);
	}

	@Test
	void anUnmeasuredShaftWasNotLeftEarly() {
		ReviewData data = reviewed();
		GameData game = GameData.defaults();
		Usual usual = new Usual(data.session(), Usual.Pool.of(data.session(), data.before()), data.before(), game);
		ShaftWalk walk = new ShaftWalk(usual, data.gemPrices(), game, YELLOW_UP_TO);
		for (Shaft s : data.session().shafts()) {
			Map<Line, Double> lines = walk.of(notMined(lasting(s, 60), Stay.UNMEASURED));
			assertTrue(lines.containsKey(Line.NOT_MEASURED));
			assertFalse(lines.containsKey(Line.EARLY) || lines.containsKey(Line.SKIP_TIME));
		}
	}
}
