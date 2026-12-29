package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.Fiesta.State;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ShaftValue;

import static dev.skysurveyor.calc.LearnerInputBuilder.input;
import static dev.skysurveyor.journal.SessionBuilder.session;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SpawnGemsTest {
	private static final GameData DATA = GameData.defaults();
	private static final String GEM = "Rough Peridot Gemstone";
	private static final Map<String, Double> PRICES = Map.of(GEM, 100.0, ShaftValue.GLOSSY, 1_000_000.0, FiestaScale.MINERAL, 50_000.0);
	private static final Function<MiningEntry, Double> COINS = entry -> entry.items().entrySet().stream()
			.mapToDouble(e -> PRICES.get(e.getKey()) * e.getValue()).sum();

	private static SessionSummary spawns(long session, int count, State state, Map<String, Long> items) {
		List<JournalEntry> shafts = new ArrayList<>();
		List<MiningEntry> mining = new ArrayList<>();
		for (int i = 1; i <= count; i++) {
			long at = session + i * 100_000L;
			shafts.add(EntryBuilder.entry().sessionId(session).enteredAt(at).durationMillis(10_000).searchMillis(60_000L)
					.fiesta(state != State.NONE, state == State.FLASK ? 10_000L : 0L).build());
			mining.add(new MiningEntry(MiningEntry.VERSION, session, at - 5_000, items, false, null));
		}
		return session(session, shafts).mining(mining).build();
	}

	private static double share(State now, Map<String, Double> typed, SessionSummary... sessions) {
		Learner.Input in = input(List.of(sessions)).outside(COINS).typed(typed).state(now).build();
		return SpawnGems.share(in, Learner.learn(in, DATA), DATA);
	}

	private static double share(State now, SessionSummary... sessions) {
		return share(now, Map.of(), sessions);
	}

	private static final Map<String, Long> FIESTA = Map.of(GEM, 30_000L, ShaftValue.GLOSSY, 1L, FiestaScale.MINERAL, 20L);

	@Test
	void glossyAndMineralsAreNotGems() {
		assertEquals(0.6, share(State.COLE, spawns(1_000_000, 10, State.COLE, FIESTA)), 1e-9);
		assertEquals(0.6, share(State.FLASK, spawns(1_000_000, 10, State.FLASK, FIESTA)), 1e-9);
		assertEquals(1, share(State.NONE, spawns(1_000_000, 10, State.NONE, Map.of(GEM, 30_000L))), 1e-9);
		assertEquals(0.6, share(null, spawns(1_000_000, 10, State.COLE, FIESTA)), 1e-9);
	}

	@Test
	void startingValueCountsAsGems() {
		assertEquals(1, share(State.COLE));
		assertEquals(1, share(State.COLE, spawns(1_000_000, 4, State.COLE, FIESTA)));
	}

	@Test
	void anotherStateIsScaledLikeItsCoins() {
		double gems = FiestaScale.byFortune(3_000_000, State.COLE, State.FLASK, DATA);
		double all = FiestaScale.coinsPerSpawn(5_000_000, 1_000_000, 1_000_000, State.COLE, State.FLASK, FiestaScale.Perks.NONE, DATA);
		assertEquals(gems / all, share(State.FLASK, spawns(1_000_000, 10, State.COLE, FIESTA)), 1e-9);
		assertEquals(1, share(State.COLE, spawns(1_000_000, 10, State.NONE, Map.of(GEM, 30_000L))), 1e-9);
	}

	@Test
	void mixedLikeCoinsPerSpawn() {
		SessionSummary cole = spawns(1_000_000, 30, State.COLE, FIESTA);
		SessionSummary flask = spawns(50_000_000, 6, State.FLASK, Map.of(GEM, 45_000L, ShaftValue.GLOSSY, 8L));
		double gems = FiestaScale.byFortune(3_000_000, State.COLE, State.FLASK, DATA);
		double all = FiestaScale.coinsPerSpawn(5_000_000, 1_000_000, 1_000_000, State.COLE, State.FLASK, FiestaScale.Perks.NONE, DATA);
		assertEquals((6 * 4_500_000 + 4 * gems) / (6 * 12_500_000 + 4 * all), share(State.FLASK, flask, cole), 1e-9);
	}

	@Test
	void typedCoinsKeepTheMeasuredShare() {
		assertEquals(0.6, share(State.COLE, Map.of("coins_per_spawn_cole", 9_000_000.0), spawns(1_000_000, 10, State.COLE, FIESTA)), 1e-9);
	}
}
