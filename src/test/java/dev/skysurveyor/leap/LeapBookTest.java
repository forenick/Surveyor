package dev.skysurveyor.leap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.leap.LeapBook.Launch;
import dev.skysurveyor.leap.LeapBook.Sample;
import dev.skysurveyor.util.SmallFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeapBookTest {
	private static final String SWORD = "LEAPING_SWORD";

	private static void assertLaunch(double forward, double up, Launch launch) {
		assertEquals(forward, launch.forward(), 1e-9);
		assertEquals(up, launch.up(), 1e-9);
	}

	@Test
	void nothingBeforeTheFirstLeap() {
		assertNull(LeapBook.EMPTY.launch(SWORD, 0));
		assertNull(LeapBook.EMPTY.with(SWORD, new Sample(10, 1, 0.5)).launch("SILK_EDGE_SWORD", 0));
	}

	@Test
	void sameLookGivesTheLearnedLeap() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, new Sample(-20, 1.3, 0.9));
		assertLaunch(1.3, 0.9, book.launch(SWORD, -20));
	}

	@Test
	void oneLeapCoversEveryPitch() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, new Sample(16.1, 2.3999, 0.78));
		for (double pitch : List.of(-80.0, -45.0, 0.0, 30.0, 70.0)) assertLaunch(2.3999, 0.78, book.launch(SWORD, pitch));
	}

	@Test
	void everyLearnedPitchIsExact() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, new Sample(-77.5, 2.3999, 1.952)).with(SWORD, new Sample(-51.3, 2.3999, 1.561))
				.with(SWORD, new Sample(-41.9, 2.4, 1.335)).with(SWORD, new Sample(0, 2.3999, 0.78));
		assertLaunch(2.3999, 1.952, book.launch(SWORD, -77.5));
		assertLaunch(2.3999, 1.561, book.launch(SWORD, -51.3));
		assertLaunch(2.4, 1.335, book.launch(SWORD, -41.9));
		assertLaunch(2.3999, 0.78, book.launch(SWORD, 0));
	}

	@Test
	void betweenTwoPitchesItBlends() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, new Sample(-30, 1, 0.2)).with(SWORD, new Sample(10, 2, 0.6));
		assertLaunch(1.5, 0.4, book.launch(SWORD, -10));
		assertLaunch(1.25, 0.3, book.launch(SWORD, -20));
		assertLaunch(2, 0.6, book.launch(SWORD, 40));
		assertLaunch(1, 0.2, book.launch(SWORD, -70));
	}

	@Test
	void newestLeapNearAPitchWins() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, new Sample(11, 1, 0.5)).with(SWORD, new Sample(9, 2, 0.7));
		assertEquals(List.of(new Sample(9, 2, 0.7)), book.samples(SWORD));
		assertEquals(2, book.with(SWORD, new Sample(13, 1, 0.5)).samples(SWORD).size());
	}

	@Test
	void leapsThatTeachNothingAreSkipped() {
		assertSame(LeapBook.EMPTY, LeapBook.EMPTY.with(SWORD, new Sample(-88, 0.05, 2)));
		assertSame(LeapBook.EMPTY, LeapBook.EMPTY.with(SWORD, new Sample(0, 0, 0.5)));
		assertSame(LeapBook.EMPTY, LeapBook.EMPTY.with(SWORD, new Sample(0, -1, 0.5)));
		assertSame(LeapBook.EMPTY, LeapBook.EMPTY.with(SWORD, new Sample(0, Double.NaN, 0.5)));
	}

	@Test
	void fileKeepsEverySword() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, new Sample(-20, 1.3, 0.9)).with(SWORD, new Sample(15, 1.1, 0.2))
				.with("SILK_EDGE_SWORD", new Sample(0, 1.6, 0.7));
		assertEquals("{\"LEAPING_SWORD\":[[-20.0,1.3,0.9],[15.0,1.1,0.2]],\"SILK_EDGE_SWORD\":[[0.0,1.6,0.7]]}", book.json());
		LeapBook back = LeapBook.read(book.json());
		assertEquals(book.samples(SWORD), back.samples(SWORD));
		assertEquals(book.samples("SILK_EDGE_SWORD"), back.samples("SILK_EDGE_SWORD"));
	}

	@Test
	void oddItemsInTheFileAreSkipped() {
		LeapBook book = LeapBook.read("{\"LEAPING_SWORD\":[[0,1.5,0.5],[1,2],\"x\",[5,\"a\",1],[10,0,1]],\"other\":7,\"SILK_EDGE_SWORD\":{}}");
		assertEquals(List.of(new Sample(0, 1.5, 0.5)), book.samples(SWORD));
		assertEquals(List.of(), book.samples("SILK_EDGE_SWORD"));
		assertEquals("{}", LeapBook.read("{}").json());
	}

	@Test
	void fileWithOddItemsIsKeptBeforeTheRewrite(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("leaps.json");
		String odd = "{\"LEAPING_SWORD\":[[-20.0,1.3,0.9],[15.0,\"1.1\",0.2]],\"SILK_EDGE_SWORD\":[[0.0,1.6,0.7]]}";
		Files.writeString(file, odd);
		LeapBook book = SmallFile.read(file, LeapBook::read, LeapBook::json, LeapBook.EMPTY, "learned leaps");
		assertEquals(List.of(new Sample(-20, 1.3, 0.9)), book.samples(SWORD));
		List<String> names;
		try (var files = Files.list(dir)) {
			names = files.map(f -> f.getFileName().toString()).sorted().toList();
		}
		assertEquals(2, names.size(), names.toString());
		assertTrue(names.getLast().startsWith("leaps.json.") && names.getLast().endsWith(".old"), names.getLast());
		assertEquals(odd, Files.readString(dir.resolve(names.getLast())));
		assertEquals("{\"LEAPING_SWORD\":[[-20.0,1.3,0.9]],\"SILK_EDGE_SWORD\":[[0.0,1.6,0.7]]}", Files.readString(file));
	}

	@Test
	void wholeFileGetsNoCopy(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("leaps.json");
		String whole = LeapBook.EMPTY.with(SWORD, new Sample(-77.5, 2.3999, 1.952)).with(SWORD, new Sample(16.1, 2.3999, 0.78))
				.with("SILK_EDGE_SWORD", new Sample(0, 1.6, 0.7)).json();
		Files.writeString(file, whole);
		assertEquals(whole, SmallFile.read(file, LeapBook::read, LeapBook::json, LeapBook.EMPTY, "learned leaps").json());
		try (var files = Files.list(dir)) {
			assertEquals(List.of("leaps.json"), files.map(f -> f.getFileName().toString()).toList());
		}
	}

	@Test
	void brokenFileThrows() {
		assertThrows(RuntimeException.class, () -> LeapBook.read("[1,2"));
		assertThrows(RuntimeException.class, () -> LeapBook.read("[]"));
	}

	@Test
	void oneOddLeapDoesNotReplaceALearnedOne() {
		Sample learned = new Sample(0, 1.3, 0.9);
		LeapBook book = LeapBook.EMPTY.learn(SWORD, learned).learn(SWORD, new Sample(0, 0.4, 0.4));
		assertEquals(List.of(learned), book.samples(SWORD));
		assertLaunch(1.3, 0.9, book.launch(SWORD, 0));
	}

	@Test
	void twoOddLeapsThatAgreeReplaceIt() {
		Sample changed = new Sample(1, 0.9, 0.6);
		LeapBook book = LeapBook.EMPTY.learn(SWORD, new Sample(0, 1.3, 0.9)).learn(SWORD, new Sample(0, 0.9, 0.6)).learn(SWORD, changed);
		assertEquals(List.of(changed), book.samples(SWORD));
	}

	@Test
	void twoOddLeapsThatDifferDoNot() {
		Sample learned = new Sample(0, 1.3, 0.9);
		LeapBook book = LeapBook.EMPTY.learn(SWORD, learned).learn(SWORD, new Sample(0, 0.4, 0.4)).learn(SWORD, new Sample(0, 2.5, 0.1));
		assertEquals(List.of(learned), book.samples(SWORD));
	}

	@Test
	void aLeapThatAgreesClearsTheDoubt() {
		Sample again = new Sample(1, 1.31, 0.88);
		LeapBook book = LeapBook.EMPTY.learn(SWORD, new Sample(0, 1.3, 0.9)).learn(SWORD, new Sample(0, 0.4, 0.4)).learn(SWORD, again)
				.learn(SWORD, new Sample(0, 0.4, 0.4));
		assertEquals(List.of(again), book.samples(SWORD));
	}

	@Test
	void anOddLeapAtAnotherPitchIsItsOwn() {
		LeapBook book = LeapBook.EMPTY.learn(SWORD, new Sample(0, 1.3, 0.9)).learn(SWORD, new Sample(-40, 0.4, 0.4));
		assertEquals(2, book.samples(SWORD).size());
	}

	@Test
	void doubtsAreNotSaved() {
		LeapBook book = LeapBook.EMPTY.learn(SWORD, new Sample(0, 1.3, 0.9));
		assertEquals(book.json(), book.learn(SWORD, new Sample(0, 0.4, 0.4)).json());
	}

	@Test
	void sneakingLeapsAreTheirOwnKind() {
		assertEquals(SWORD, LeapBook.kind(SWORD, false, true));
		assertEquals(SWORD, LeapBook.kind(SWORD, false, false));
		LeapBook book = LeapBook.EMPTY.learn(SWORD, new Sample(12.01, 2.4, 0.78))
				.learn(LeapBook.kind(SWORD, true, true), new Sample(12.28, 1.7588, 1.15));
		assertLaunch(2.4, 0.78, book.launch(SWORD, 12));
		assertLaunch(1.7588, 1.15, book.launch(LeapBook.kind(SWORD, true, true), 12));
		assertNull(book.launch(LeapBook.kind(SWORD, true, false), 12));
		assertEquals(book.json(), LeapBook.read(book.json()).json());
	}

	@Test
	void oldFileLosesNoLeapAndSplitsTheSneakingOnes() {
		for (Path dir : OldSaves.withFile("leaps.json")) {
			String raw = OldSaves.read(dir.resolve("leaps.json"));
			LeapBook book = LeapBook.read(raw);
			int before = JsonParser.parseString(raw).getAsJsonObject().asMap().values().stream().mapToInt(list -> list.getAsJsonArray().size()).sum();
			assertEquals(before, book.kinds().stream().mapToInt(kind -> book.samples(kind).size()).sum());
			assertEquals(book.json(), LeapBook.read(book.json()).json());
		}
		LeapBook mixed = LeapBook.read(OldSaves.read(OldSaves.ROOT.resolve("0.30.0-alpha.153/leaps.json")));
		assertEquals(List.of(new Sample(10.409786224365234, 1.7702706995464685, 1.1499725325032046)), mixed.samples(LeapBook.kind(SWORD, true, true)));
		for (double pitch = 0; pitch <= 60; pitch += 5) {
			assertEquals(2.4, mixed.launch(SWORD, pitch).forward(), 0.001);
			assertEquals(0.78, mixed.launch(SWORD, pitch).up(), 0.001);
		}
	}
}
