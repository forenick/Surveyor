package dev.skysurveyor.coleweight;

import java.util.List;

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
		for (String bad : List.of("", "[]", "{}", "<html>", "{\"at\":1,\"costs\":{},\"players\":[]}", "{\"at\":1,\"costs\":{},\"players\":[[\"Ann\"]]}")) {
			assertThrows(JsonParseException.class, () -> WeightBoard.parse(bad), bad);
		}
	}

	@Test
	void whereYouStand() {
		Standing now = cas(40, 6.0);
		assertEquals(3, now.place());
		assertEquals("Ben", now.next().name());
		assertEquals(60, now.toNext());
		assertEquals(10 * 3_600_000, now.nextMillis());
		assertNull(cas(40, null).nextMillis(), "no sessions yet");
		assertEquals(2, cas(100, 6.0).place(), "as much as Ben counts as his place");
	}

	@Test
	void firstPlace() {
		Standing first = cas(300, 6.0);
		assertEquals(1, first.place());
		assertNull(first.next());
		assertNull(first.toNext());
		assertNull(first.nextMillis());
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
