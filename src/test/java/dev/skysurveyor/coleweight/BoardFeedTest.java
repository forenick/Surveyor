package dev.skysurveyor.coleweight;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardFeedTest {
	private static final long MINUTE = 60_000;
	private static final long START = 100 * 60 * MINUTE;

	@TempDir
	Path folder;
	private int asked;
	private String answer;
	private boolean on = true;

	private BoardFeed feed() {
		return new BoardFeed(() -> on, () -> {
			asked++;
			if (answer == null) throw new IOException("offline");
			return answer;
		}, folder.resolve(BoardFeed.CACHE), Runnable::run);
	}

	private static String madeAt(long at) {
		return WeightBoardTest.JSON.replace("\"at\":5000", "\"at\":" + at);
	}

	@Test
	void onceAnHour() {
		answer = madeAt(START - 20 * MINUTE);
		BoardFeed feed = feed();
		assertNull(feed.board());
		for (int minute = 0; minute < 46; minute++) feed.wanted(START + minute * MINUTE);
		assertEquals(1, asked);
		answer = madeAt(START + 40 * MINUTE);
		for (int minute = 46; minute < 106; minute++) feed.wanted(START + minute * MINUTE);
		assertEquals(2, asked, "6 minutes after the server has a new list");
	}

	@Test
	void theSameListAgain() {
		answer = madeAt(START - 300 * MINUTE);
		BoardFeed feed = feed();
		feed.wanted(START);
		for (int minute = 10; minute < 70; minute++) feed.wanted(START + minute * MINUTE);
		assertEquals(2, asked, "the server can't reach ninjune.dev either");
	}

	@Test
	void turnedOffWhileItWaits() {
		answer = madeAt(START);
		List<Runnable> waiting = new ArrayList<>();
		BoardFeed feed = new BoardFeed(() -> on, () -> {
			asked++;
			return answer;
		}, folder.resolve(BoardFeed.CACHE), waiting::add);
		feed.wanted(START);
		on = false;
		waiting.removeFirst().run();
		assertEquals(0, asked);
		on = true;
		feed.wanted(START + 1);
		waiting.removeFirst().run();
		assertEquals(1, asked);
	}

	@Test
	void anErrorNobodyThoughtOf() {
		BoardFeed feed = new BoardFeed(() -> true, () -> {
			asked++;
			throw new IllegalArgumentException();
		}, folder.resolve(BoardFeed.CACHE), Runnable::run);
		for (int second = 0; second < 60; second++) feed.wanted(START + second * 1000);
		assertEquals(1, asked);
	}

	@Test
	void theFileSavesADownload() {
		answer = madeAt(START);
		feed().wanted(START);
		BoardFeed next = feed();
		next.wanted(START + MINUTE);
		assertNotNull(next.board());
		assertEquals(1, asked);
	}

	@Test
	void offlineKeepsTheOldList() throws IOException {
		Files.writeString(folder.resolve(BoardFeed.CACHE), madeAt(START - 300 * MINUTE));
		BoardFeed feed = feed();
		feed.wanted(START);
		assertTrue(feed.failed());
		assertNotNull(feed.board());
		feed.wanted(START + 1000);
		assertEquals(1, asked, "waits before it asks again");
		answer = madeAt(START);
		feed.wanted(START + 2 * MINUTE);
		assertFalse(feed.failed());
		assertEquals(START, feed.board().at());
	}

	@Test
	void anErrorPageOrABrokenFile() throws IOException {
		Files.writeString(folder.resolve(BoardFeed.CACHE), "{\"at\":");
		answer = "<html>";
		BoardFeed feed = feed();
		feed.wanted(START);
		assertNull(feed.board());
		assertTrue(feed.failed());
	}
}
