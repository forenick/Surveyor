package dev.skysurveyor.progression;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.effects.CakeTimers;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.progression.ProgressionList.Result;
import dev.skysurveyor.progression.ProgressionList.UseRow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsumableRowsTest {
	private static final long NOW = 1_800_000_000_000L;
	private static final Upgrades ALL = Upgrades.defaults();
	private static final Map<String, ItemPrice> BOOK = Map.of("CHILLED_PRISTINE_POTATO", new ItemPrice(null, null, 234375.0), "FILET_O_FORTUNE",
			new ItemPrice(null, null, 140625.0), "ENCHANTED_GLACITE", new ItemPrice(1753.8, 1947.9, null), "ENCHANTED_REDSTONE", new ItemPrice(197.5, 269.4, null),
			"ENCHANTED_GLOWSTONE", new ItemPrice(105091.9, 130279.6, null), "ENCHANTED_GUNPOWDER", new ItemPrice(3333.5, 4099.7, null));

	private static Result build(Valued.Player player, Function<String, ItemPrice> book, Set<String> running) {
		return build(player, book, running, Map.of());
	}

	private static Result build(Valued.Player player, Function<String, ItemPrice> book, Set<String> running, Map<String, Double> shares) {
		Gear gear = new Gear();
		Owned owned = Owned.of(ALL, gear);
		ProgressionList.Input in = ProgressionInputBuilder.input(player, ALL, owned, NOW).book(book).running(running).shares(shares).build();
		return ProgressionList.build(in);
	}

	@Test
	void fileHasTheSourcedFive() {
		assertEquals(5, ALL.uses().size());
		Upgrades.Use potato = use("buff_pristine_potato");
		assertEquals(Map.of("shaft:pristine", 0.1), potato.stats());
		assertEquals(60, potato.minutes());
		assertEquals(250_000, potato.shop());
		assertEquals("pristine_potato", potato.effect());
		Upgrades.Use filet = use("buff_filet");
		assertEquals(Map.of("mining_fortune", 20.0), filet.stats());
		assertEquals(100_000, filet.shop());
		Upgrades.Use cold = use("buff_cold_potion");
		assertEquals(Map.of("cold_resistance", 10.0), cold.stats());
		assertEquals(51.2, cold.minutes());
		assertNull(cold.shop());
		for (Upgrades.Use u : ALL.uses()) assertNull(ALL.get(u.id()), u.id());
		Upgrades.Use hype = use("buff_century_cake");
		assertEquals(Map.of("mining_fortune", 5.0), hype.stats());
		assertEquals(2880, hype.minutes());
		assertEquals(0, hype.shop());
		assertEquals(CakeTimers.MINING_FORTUNE, hype.effect());
		Upgrades.Use corpse = use("buff_corpse_cake");
		assertEquals(Map.of("cold_resistance", 1.0), corpse.stats());
		assertEquals(0, corpse.shop());
		assertEquals(CakeTimers.COLD_RESISTANCE, corpse.effect());
	}

	@Test
	void anEatenCakeIsLeftOut() {
		Valued.Player p = ProgressionTest.r19Player();
		Result off = build(p, BOOK::get, Set.of());
		UseRow hype = off.use("buff_century_cake");
		assertEquals(0, hype.cost());
		assertEquals(hype.valued().gain(), hype.net(), 1e-6);
		assertTrue(hype.net() > 0);
		Result eaten = build(p, BOOK::get, Set.of(CakeTimers.MINING_FORTUNE, "filet_o_fortune"));
		assertNull(eaten.use("buff_century_cake"));
		assertNotNull(eaten.use("buff_corpse_cake"));
		assertTrue(eaten.use("buff_filet").running());
	}

	private static Upgrades.Use use(String id) {
		return ALL.uses().stream().filter(u -> u.id().equals(id)).findFirst().orElseThrow();
	}

	@Test
	void netPerHourOnPlayerNumbers() {
		Valued.Player p = ProgressionTest.r19Player();
		Result r = build(p, BOOK::get, Set.of());
		assertEquals(5, r.uses().size());
		for (UseRow u : r.uses()) {
			assertFalse(u.running(), u.id());
			double hours = u.use().minutes() / 60;
			assertEquals(p.gain(u.use().stats()), u.valued().gain(), 1e-6, u.id());
			assertEquals(u.valued().price() / hours, u.cost(), 1e-6, u.id());
			assertEquals(u.valued().gain() - u.cost(), u.net(), 1e-6, u.id());
		}
		for (int i = 1; i < r.uses().size(); i++) assertTrue(r.uses().get(i - 1).net() >= r.uses().get(i).net());
		UseRow filet = r.use("buff_filet");
		UseRow potato = r.use("buff_pristine_potato");
		UseRow cold = r.use("buff_cold_potion");
		assertEquals(100_000, filet.valued().price());
		assertEquals(250_000, potato.valued().price());
		assertEquals((1947.9 + 269.4 + 130279.6 + 4099.7) / 3, cold.valued().price(), 1e-6);
		assertEquals(4, cold.parts().size());
		assertTrue(filet.parts().isEmpty());
		assertEquals(373933.26297556236, filet.valued().gain(), 0.5);
		assertEquals(273933.26297556236, filet.net(), 0.5);
		assertEquals(199771.33880581707, potato.valued().gain(), 0.5);
		assertEquals(199771.33880581707 - 250_000, potato.net(), 0.5);
		assertEquals(53146.734168649346, cold.valued().gain(), 0.5);
		assertEquals(160074.140625 / 3, cold.cost(), 0.01);
		assertEquals(53146.734168649346 - 160074.140625 / 3, cold.net(), 0.5);
		assertEquals(p.leaving(), r.now());
		assertTrue(potato.net() < 0, "a loss stays in the list");
	}

	@Test
	void runningIsNotCountedTwice() {
		Valued.Player p = ProgressionTest.r19Player();
		Result off = build(p, BOOK::get, Set.of());
		Result on = build(p, BOOK::get, Set.of("filet_o_fortune"));
		UseRow running = on.use("buff_filet");
		assertTrue(running.running());
		Map<String, Double> stats = running.use().stats();
		Valued.Player without = p.off(stats, 1);
		assertEquals(without.gain(stats), running.valued().gain(), 1e-6);
		assertEquals(p.leaving() - without.leaving(), running.valued().gain(), 0.003 * running.valued().gain());
		assertNotEquals(p.gain(stats), running.valued().gain());
		assertEquals(off.now(), on.now());
		assertEquals(p.leaving(), on.now());
		assertFalse(on.use("buff_pristine_potato").running());
		assertEquals(off.use("buff_pristine_potato").valued().gain(), on.use("buff_pristine_potato").valued().gain());
		assertFalse(running.changes().isEmpty());
		UseRow cold = build(p, BOOK::get, Set.of("cold_resistance")).use("buff_cold_potion");
		assertEquals(106523.25055518746, cold.valued().gain(), 0.5);
		assertEquals(running.net(), running.valued().gain() - running.cost(), 1e-6);
	}

	@Test
	void takingABuffOffAndBackOnGivesTheSameSpawnCoins() {
		StatMap.Context fiesta = ProgressionTest.r19Context().withFiesta(1.3).withGemShare(0.6);
		Valued.Player p = new Valued.Player(ProgressionTest.r19(), fiesta, ProgressionTest.R19_PRICES, ALL.game(), GameData.defaults(), Rules.State.NONE);
		Map<String, Double> stats = Map.of("mining_fortune", 60.0, "pristine", 2.0);
		YourNumbers back = p.off(stats, 1).with(stats);
		assertEquals(p.numbers().get(NumberId.COINS_PER_SPAWN), back.get(NumberId.COINS_PER_SPAWN), 1e-6);
	}

	@Test
	void fortuneInTwoStepsIsWorthTheSameWithoutTunnelNumbers() {
		StatMap.Context untracked = ProgressionTest.r19Context().withTunnel(41.2, 4.7, null, null, null, null, null);
		Valued.Player p = new Valued.Player(ProgressionTest.r19(), untracked, ProgressionTest.R19_PRICES, ALL.game(), GameData.defaults(), Rules.State.NONE);
		double steps = p.after(Map.of("tunnel:mining_fortune", 125.0)).with(Map.of("tunnel:mining_fortune", 50.0)).get(NumberId.COINS_PER_SPAWN);
		assertEquals(p.with(Map.of("tunnel:mining_fortune", 175.0)).get(NumberId.COINS_PER_SPAWN), steps, 1e-6);
	}

	@Test
	void aPotionInTheMeasuredShaftsIsntAddedOnTop() {
		Rules.State at128 = new Rules.State(ALL.rules(), Map.of("shaft:cold_resistance", Map.of(128.0, 1.0)), Map.of("freezing_spread", 10), List.of());
		Valued.Player p = ProgressionTest.r19Player(at128);
		String potion = "buff_cold_potion";
		UseRow onTop = build(p, BOOK::get, Set.of(), Map.of()).use(potion);
		UseRow real = build(p, BOOK::get, Set.of(), Map.of("cold_resistance", 1.0)).use(potion);
		assertTrue(onTop.valued().derived().isEmpty());
		assertEquals(0.5, real.valued().derived().get("shaft:gemstone_spread"), 1e-12);
		assertTrue(onTop.valued().gain() < real.valued().gain() / 3);
		assertTrue(real.net() > 0, "net " + real.net());
		assertFalse(real.running());
		assertEquals(real.valued().gain(), build(p, BOOK::get, Set.of("cold_resistance"), Map.of()).use(potion).valued().gain(), 1e-6);
		assertEquals(onTop.valued().gain(), build(p, BOOK::get, Set.of("cold_resistance"), Map.of("cold_resistance", 0.0)).use(potion).valued().gain(), 1e-6);
		Rules.State mixed = new Rules.State(ALL.rules(), Map.of("shaft:cold_resistance", Map.of(118.0, 1.0, 128.0, 1.0)), Map.of("freezing_spread", 10), List.of());
		Valued.Player half = ProgressionTest.r19Player(mixed);
		assertEquals(0.5, build(half, BOOK::get, Set.of(), Map.of("cold_resistance", 0.5)).use(potion).valued().derived().get("shaft:gemstone_spread"), 1e-12);
		assertEquals(p.leaving(), build(p, BOOK::get, Set.of(), Map.of("cold_resistance", 1.0)).now());
		assertEquals(build(p, BOOK::get, Set.of("filet_o_fortune"), Map.of()).use("buff_filet").valued().gain(),
				build(p, BOOK::get, Set.of(), Map.of("filet_o_fortune", 1.0)).use("buff_filet").valued().gain(), 1e-6);
	}

	@Test
	void noPriceOrNoLengthIsLeftOut() {
		Result r = build(ProgressionTest.r19Player(), id -> null, Set.of());
		assertNull(r.use("buff_cold_potion"));
		assertEquals(100_000, r.use("buff_filet").valued().price());
		assertEquals(250_000, r.use("buff_pristine_potato").valued().price());
		Result part = build(ProgressionTest.r19Player(), id -> id.equals("ENCHANTED_GLOWSTONE") ? null : BOOK.get(id), Set.of());
		assertNull(part.use("buff_cold_potion"));
		String json = """
				{"numbers": %s, "upgrades": [], "consumables": [
				 {"id": "a", "name": "A", "stats": {"mining_fortune": 20}, "buy": [], "shop": 100000, "source": "MEASURED"},
				 {"id": "b", "name": "B", "stats": {"mining_fortune": 20}, "minutes": 60, "buy": [], "shop": 100000, "source": "MEASURED"},
				 {"id": "c", "name": "C", "stats": {"mining_fortune": 20}, "minutes": 60, "buy": [], "source": "MEASURED"}]}
				""".formatted(numbersJson());
		Upgrades few = Upgrades.parse(json);
		Owned owned = Owned.of(few, new Gear());
		ProgressionList.Input in = ProgressionInputBuilder.input(ProgressionTest.r19Player(), few, owned, NOW).book(BOOK::get).build();
		Result small = ProgressionList.build(in);
		assertEquals(1, small.uses().size());
		assertEquals("b", small.uses().getFirst().id());
	}

	private static String numbersJson() {
		try (var in = Upgrades.class.getResourceAsStream("/skysurveyor/upgrades.json")) {
			com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
					.getAsJsonObject();
			return root.get("numbers").toString();
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
