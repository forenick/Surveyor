package dev.skysurveyor.coleweight;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.stream.Stream;

import com.google.gson.JsonParseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.coleweight.Lookups.State;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookupsTest {
	private static final long AT = 1_798_563_464_341L;
	private static final String MINER = """
			{"uuid":"0123456789abcdef0123456789abcdef","name":"Miner","at":1798563464341,"mineshafts":3634,"corpses":{"lapis":3801,"umber":49,"tungsten":45,"vanguard":16},
			"gemstone":1431576849,"hotm":10,"coleweight":{"total":2413.79,"parts":{"Mining Experience":263.64,"Gemstone":987.3,"Glacite":431.03}}}""";

	@TempDir
	private Path folder;
	private final Queue<Runnable> waiting = new ArrayDeque<>();
	private final List<String> asked = new ArrayList<>();
	private String answer = MINER;
	private Lookups lookups;

	@BeforeEach
	void make() {
		lookups = new Lookups(name -> {
			asked.add(name);
			if (answer == null) throw new IOException("down");
			return answer;
		}, folder.resolve(Lookups.OWN_FILE), waiting::add);
	}

	private void work() {
		while (!waiting.isEmpty()) waiting.poll().run();
	}

	@Test
	void readsTheServersAnswer() {
		PlayerNumbers miner = PlayerNumbers.parse(MINER);
		assertEquals(new PlayerNumbers("Miner", AT, 2413.79, Map.of("Mining Experience", 263.64, "Gemstone", 987.3, "Glacite", 431.03), 3634L, 3911L, 16L, 10L), miner);
	}

	@Test
	void hiddenNumbersAreNotZero() {
		PlayerNumbers hidden = PlayerNumbers.parse("{\"name\":\"Miner\",\"at\":5,\"mineshafts\":null,\"corpses\":null,\"hotm\":null,\"coleweight\":null}");
		assertEquals(new PlayerNumbers("Miner", 5, null, Map.of(), null, null, null, null), hidden);
	}

	@Test
	void brokenAnswers() {
		for (String bad : List.of("", "[]", "{}", "{\"name\":\"<b>\",\"at\":5}", "{\"name\":\"Miner\",\"at\":5,\"coleweight\":{\"total\":1}}", "{\"name\":\"Miner\",\"at\":5,\"corpses\":3}")) {
			assertThrows(JsonParseException.class, () -> PlayerNumbers.parse(bad), bad);
		}
	}

	@Test
	void oneClickAsksOnce() {
		assertTrue(lookups.canAsk("Miner", AT));
		lookups.ask("miner", false);
		lookups.ask("Miner", false);
		assertEquals(State.ASKING, lookups.state("Miner"));
		assertFalse(lookups.canAsk("Miner", AT));
		work();
		assertEquals(List.of("miner"), asked);
		assertEquals(State.FOUND, lookups.state("MINER"));
		assertEquals(3634L, lookups.find("miner").mineshafts());
		assertFalse(lookups.canAsk("Miner", AT + Lookups.LIFE - 1));
		assertTrue(lookups.canAsk("Miner", AT + Lookups.LIFE));
	}

	@Test
	void aFailureKeepsWhatWasThereAndCanBeTriedAgain() {
		lookups.ask("Miner", false);
		work();
		answer = null;
		lookups.ask("Miner", false);
		work();
		assertEquals(State.FAILED, lookups.state("Miner"));
		assertEquals(3634L, lookups.find("Miner").mineshafts());
		lookups.ask("Other", false);
		work();
		assertTrue(lookups.canAsk("Other", AT));
		assertNull(lookups.find("Other"));
	}

	@Test
	void yoursComesAlongOnce() {
		lookups.clicked("Miner", "miner", AT);
		work();
		lookups.clicked("Other", "miner", AT);
		work();
		assertEquals(List.of("Miner", "Other"), asked, "still fresh");
		lookups.clicked("Other", "miner", AT + Lookups.LIFE);
		work();
		assertEquals(List.of("Miner", "Other", "Other", "miner"), asked);
		assertTrue(Files.exists(folder.resolve(Lookups.OWN_FILE)));
	}

	@Test
	void anAnswerAboutSomeoneElseIsRefused() {
		lookups.ask("Other", false);
		work();
		assertEquals(State.FAILED, lookups.state("Other"));
		assertNull(lookups.find("Other"));
	}

	private static WeightBoard board(long since) {
		return new WeightBoard(0, Map.of(), List.of(new WeightBoard.Row(1, "Ann", 3_000, 0), new WeightBoard.Row(2, "miner", 2_000, since), new WeightBoard.Row(3, "Ben", 1_000, 0)));
	}

	@Test
	void theNewestNumberIsOnTheList() {
		lookups.ask("Miner", false);
		work();
		assertEquals(2413.79, lookups.on(board(AT - 1), "Someone").find("Miner").weight());
		assertEquals(2413.79, lookups.on(board(AT + 1), "Someone").find("Miner").weight(), "a lower one is older, whenever it got on the list");
		WeightBoard later = new WeightBoard(0, Map.of(), List.of(new WeightBoard.Row(1, "miner", 2_500, AT + 1)));
		assertEquals(2_500, lookups.on(later, "Someone").find("Miner").weight());
		assertEquals(2_000, lookups.on(board(AT - 1), "MINER").find("Miner").weight(), "yours is added up elsewhere");
	}

	@Test
	void whereYourTotalStarts() {
		assertEquals(2_000, lookups.own(board(AT + 1), "Miner").weight());
		lookups.ask("Miner", true);
		work();
		assertEquals(2413.79, lookups.own(board(AT + 1), "Miner").weight());
		assertEquals(AT, lookups.own(board(AT + 1), "Miner").since());
		assertNull(lookups.own(board(AT), "Someone"));
	}

	@Test
	void aHiddenAnswerKeepsYourTotal() {
		lookups.ask("Miner", true);
		work();
		answer = "{\"name\":\"Miner\",\"at\":" + (AT + 1) + ",\"mineshafts\":3640,\"corpses\":null,\"hotm\":10,\"coleweight\":null}";
		lookups.ask("Miner", true);
		work();
		assertNull(lookups.find("Miner").weight());
		assertEquals(2413.79, lookups.own(board(0), "Miner").weight());
		make();
		lookups.start();
		work();
		assertEquals(2413.79, lookups.own(board(0), "Miner").weight());
	}

	@Test
	void onlyYourOwnIsKept() throws IOException {
		lookups.ask("Miner", false);
		work();
		assertFalse(Files.exists(folder.resolve(Lookups.OWN_FILE)));
		lookups.ask("Miner", true);
		work();
		make();
		lookups.start();
		work();
		assertEquals(2413.79, lookups.find("Miner").weight());
		Files.writeString(folder.resolve(Lookups.OWN_FILE), "{");
		make();
		lookups.start();
		work();
		assertNull(lookups.find("Miner"));
		try (Stream<Path> files = Files.list(folder)) {
			assertEquals(1, files.filter(file -> file.toString().endsWith(".bad")).count(), "kept aside");
		}
	}
}
