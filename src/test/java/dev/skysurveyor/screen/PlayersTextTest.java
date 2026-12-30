package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.coleweight.PlayerNumbers;
import dev.skysurveyor.coleweight.WeightBoard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayersTextTest {
	private static final WeightBoard BOARD = board(5_000);

	private static WeightBoard board(int players) {
		List<WeightBoard.Row> rows = new ArrayList<>();
		for (int i = 1; i <= players; i++) rows.add(new WeightBoard.Row(i, "P" + i, players - i + 1, 0));
		return new WeightBoard(0, Map.of(), rows);
	}

	private static List<String> marks(int place) {
		return PlayersText.marks(BOARD, place).stream().map(PlayersText.Mark::name).toList();
	}

	@Test
	void nextPlaces() {
		assertEquals(List.of("#1,205", "Top 1,000", "Top 500", "Top 250"), marks(1_206));
		assertEquals(List.of("#1,000", "Top 500", "Top 250", "Top 100"), marks(1_001));
		assertEquals(List.of("#2", "#1"), marks(3));
		assertEquals(List.of("#1"), marks(2));
		assertEquals(List.of(), marks(1));
		assertEquals("P500", PlayersText.marks(BOARD, 1_206).get(2).row().name());
	}

	@Test
	void times() {
		assertEquals("1m", PlayersText.time(4_000L));
		assertEquals("6m", PlayersText.time(382_000L));
		assertEquals("1h 05m", PlayersText.time(3_900_000L));
		assertEquals("1h 00m", PlayersText.time(3_599_000L));
		assertEquals("9h 30m", PlayersText.time(34_200_000L));
		assertEquals("5,110h", PlayersText.time(5_110 * 3_600_000L));
		assertEquals("", PlayersText.time(null));
	}

	@Test
	void aSession() {
		assertEquals("§a+5.1 §74.5 / h", PlayersText.session(5.1, 68 * 60_000));
		assertNull(PlayersText.session(0.01, 3_600_000));
	}

	private static PlayerNumbers player(Double weight, Map<String, Double> parts) {
		return new PlayerNumbers("Miner", 0, weight, parts, null, null, null, null);
	}

	@Test
	void whereItComesFrom() {
		PlayerNumbers them = player(1_000.0, Map.of("Gemstone", 500.0, "Mining Experience", 200.0, "Glacite", 100.0, "Umber", 80.0, "Mithril", 50.0, "Coal", 40.0, "Gold Ingot", 30.0));
		PlayerNumbers you = player(300.0, Map.of("Gemstone", 250.0, "Gold Ingot", 50.0));
		List<PlayersText.Part> parts = PlayersText.parts(them, you);
		assertEquals(List.of("Gemstone", "Mining XP", "Glacite", "Umber", "Mithril", "Coal", "Other"), parts.stream().map(PlayersText.Part::name).toList());
		assertEquals(new PlayersText.Part("Gemstone", 500, 250.0), parts.getFirst());
		assertEquals(new PlayersText.Part("Other", 30, 50.0), parts.getLast());
		assertNull(PlayersText.parts(them, null).getFirst().you());
		assertNull(PlayersText.parts(them, player(null, Map.of())).getFirst().you(), "your own is hidden");
		assertEquals(1, PlayersText.parts(player(5.0, Map.of("Coal", 5.0)), null).size(), "no Other with nothing in it");
	}

	@Test
	void whenThePartsNeedATotal() {
		PlayerNumbers them = player(2_000.0, Map.of());
		assertFalse(PlayersText.apart(them, 2_000.3));
		assertTrue(PlayersText.apart(them, 2_400.0), "the list has a newer one");
		assertFalse(PlayersText.apart(them, null));
		assertFalse(PlayersText.apart(player(null, Map.of()), 2_400.0));
	}

	@Test
	void whatCanBeLookedUp() {
		assertTrue(PlayersText.isName("Parka_Pete"));
		for (String no : List.of("", "ab", "#2500", "two words", "a".repeat(17))) assertFalse(PlayersText.isName(no), no);
	}

	@Test
	void aHashIsAPlace() {
		assertEquals(2_500, PlayersText.placeIn("#2500"));
		assertEquals(2_500, PlayersText.placeIn("#2,500"));
		assertEquals(0, PlayersText.placeIn("#"));
		assertEquals(Integer.MAX_VALUE, PlayersText.placeIn("#99999999999"));
		assertNull(PlayersText.placeIn("2500"), "a name can be a number");
	}
}
