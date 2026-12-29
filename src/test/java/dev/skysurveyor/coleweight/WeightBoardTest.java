package dev.skysurveyor.coleweight;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.google.gson.JsonParseException;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.coleweight.WeightBoard.Row;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WeightBoardTest {
	static final String JSON = "{\"v\":1,\"at\":5000,\"costs\":{\"Gemstone\":1450000},\"players\":[[\"Ann\",400.5,1],[\"Ben\",300,2],[\"Cas\",200,3],[\"Dee\",100,4]]}";
	private static final WeightBoard BOARD = WeightBoard.parse(JSON);

	private static Standing cas(double gained, Double pace) {
		return Standing.of(BOARD, BOARD.find("cas"), gained, pace);
	}

	@Test
	void read() {
		assertEquals(new Row(1, "Ann", 400.5, 1000), BOARD.rows().getFirst());
		assertEquals(1_450_000, BOARD.costs().get("Gemstone"));
		assertNull(BOARD.find("Eva"));
		for (String bad : List.of("", "[]", "{}", "<html>", "{\"at\":1,\"costs\":{},\"players\":[]}", "{\"at\":1,\"costs\":{},\"players\":[[\"Ann\"]]}",
				"{\"at\":1,\"costs\":5,\"players\":[[\"Ann\",1,1]]}")) {
			assertThrows(JsonParseException.class, () -> WeightBoard.parse(bad), bad);
		}
	}

	@Test
	void whereYouStand() {
		Standing now = cas(40, 6.0);
		assertEquals(3, now.place());
		assertEquals("Ben", now.next().name());
		assertEquals(60, now.to(now.next()));
		assertEquals(10 * 3_600_000, now.millisTo(now.next()));
		assertNull(cas(40, null).millisTo(now.next()), "no sessions yet");
		assertEquals(2, cas(100, 6.0).place(), "as much as Ben counts as his place");
	}

	@Test
	void whatTheTotalIsMadeOf() {
		Standing now = cas(40, 6.0);
		assertEquals(200, now.listed());
		assertEquals(3000, now.since());
		assertEquals(240, now.weight());
	}

	@Test
	void roundPlaces() {
		List<Row> rows = IntStream.rangeClosed(1, 60).mapToObj(i -> new Row(i, "P" + i, 100 - i, 0)).toList();
		WeightBoard board = new WeightBoard(0, Map.of(), rows);
		assertEquals("P50", board.goal(60).name());
		assertEquals("P25", board.goal(51).name(), "50 is the next place already");
		assertNull(board.goal(6));
		assertNull(board.goal(1));
	}

	@Test
	void firstPlace() {
		Standing first = cas(300, 6.0);
		assertEquals(1, first.place());
		assertNull(first.next());
		assertNull(first.goal());
		assertNull(first.to(first.next()));
		assertNull(first.millisTo(first.next()));
	}

	private static String names(WeightBoard board) {
		return String.join(" ", board.rows().stream().map(row -> row.place() + row.name()).toList());
	}

	@Test
	void aLookedUpPlayerMoves() {
		assertEquals("1Ann 2Dee 3Ben 4Cas", names(BOARD.with("Dee", 350)));
		assertEquals("1Ann 2Eva 3Ben 4Cas", names(BOARD.with("Eva", 350)), "a new one pushes the last off");
		assertEquals("1Ann 2Ben 3Cas 4Dee", names(BOARD.with("Eva", 50)), "too low for the list");
		assertEquals("1Ann 2Ben 3Cas", names(BOARD.with("Dee", 50)), "nobody knows the place");
		assertEquals("1Ann 2Cas 3Dee", names(BOARD.with("Ben", 50)));
	}

	@Test
	void youOnTheList() {
		WeightBoard now = BOARD.with(cas(150, 6.0));
		assertEquals(List.of("Ann", "Cas", "Ben", "Dee"), now.rows().stream().map(Row::name).toList());
		assertEquals(List.of(1, 2, 3, 4), now.rows().stream().map(Row::place).toList());
		assertEquals(350, now.at(2).weight());
		assertEquals(BOARD.rows().stream().map(Row::name).toList(), BOARD.with(cas(0, 6.0)).rows().stream().map(Row::name).toList());
	}
}
