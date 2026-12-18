package dev.skysurveyor.leap;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.leap.LeapBook.Launch;
import dev.skysurveyor.leap.LeapBook.Sample;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LeapBookTest {
	private static final String SWORD = "LEAPING_SWORD";

	private static Sample alongLook(double pitch, double along, double lift) {
		double radians = Math.toRadians(pitch);
		return new Sample(pitch, along * Math.cos(radians), lift - along * Math.sin(radians));
	}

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
	void oneLeapAlongTheLookCoversEveryPitch() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, alongLook(-20, 1.5, 0.4));
		for (double pitch : List.of(-80.0, -45.0, 0.0, 30.0, 70.0)) {
			Sample truth = alongLook(pitch, 1.5, 0.4);
			assertLaunch(truth.forward(), truth.up(), book.launch(SWORD, pitch));
		}
	}

	@Test
	void everyLearnedPitchIsExact() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, new Sample(-40, 1.2, 0.8)).with(SWORD, new Sample(0, 1.2, 0.8))
				.with(SWORD, new Sample(30, 1.2, 0.8));
		assertLaunch(1.2, 0.8, book.launch(SWORD, -40));
		assertLaunch(1.2, 0.8, book.launch(SWORD, 0));
		assertLaunch(1.2, 0.8, book.launch(SWORD, 30));
		Launch between = book.launch(SWORD, -20);
		assertEquals(1.2, between.forward(), 0.1);
		assertEquals(0.8, between.up(), 0.1);
	}

	@Test
	void betweenTwoPitchesItBlends() {
		LeapBook book = LeapBook.EMPTY.with(SWORD, alongLook(-30, 1, 0.2)).with(SWORD, alongLook(10, 2, 0.6));
		Sample mid = alongLook(-10, 1.5, 0.4);
		assertLaunch(mid.forward(), mid.up(), book.launch(SWORD, -10));
		Sample past = alongLook(40, 2, 0.6);
		assertLaunch(past.forward(), past.up(), book.launch(SWORD, 40));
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
}
