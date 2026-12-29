package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.coleweight.WeightBoard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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

	@Test
	void aHashIsAPlace() {
		assertEquals(2_500, PlayersText.placeIn("#2500"));
		assertEquals(2_500, PlayersText.placeIn("#2,500"));
		assertEquals(0, PlayersText.placeIn("#"));
		assertEquals(Integer.MAX_VALUE, PlayersText.placeIn("#99999999999"));
		assertNull(PlayersText.placeIn("2500"), "a name can be a number");
	}
}
