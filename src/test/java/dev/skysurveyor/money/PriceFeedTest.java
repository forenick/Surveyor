package dev.skysurveyor.money;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.skysurveyor.util.LocalNet;
import dev.skysurveyor.util.LocalNet.Answer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceFeedTest {
	private static final long MINUTE = 60_000L;
	private static final long START = 1_797_508_800_000L;
	private static final String BAZAAR = "api.hypixel.net/v2/skyblock/bazaar";
	private static final String ITEMS = "api.hypixel.net/v2/resources/skyblock/items";
	private static final String ELECTION = "api.hypixel.net/v2/resources/skyblock/election";
	private static final String ELITE = "api.eliteskyblock.com/resources/auctions/neu";
	private static final String HYSKY = "hysky.de/api/auctions/lowestbins";

	@TempDir
	Path folder;
	private final Map<String, Answer> answers = new HashMap<>();
	private final List<String> status = new ArrayList<>();
	private long now = START;
	private LocalNet local;
	private PriceFeed feed;

	@BeforeEach
	void start() throws IOException {
		answers.put(BAZAAR, Answer.ok("""
				{"success":true,"products":{"FINE_JADE_GEM":{"buy_summary":[{"pricePerUnit":20}],"sell_summary":[{"pricePerUnit":10}]}}}"""));
		answers.put(ITEMS, Answer.ok("{\"items\":[{\"id\":\"FINE_JADE_GEM\",\"name\":\"Fine Jade Gemstone\",\"tier\":\"RARE\",\"npc_sell_price\":3}]}"));
		answers.put(ELECTION, Answer.ok("{\"mayor\":{\"name\":\"Cole\"}}"));
		answers.put(ELITE, bins(100));
		answers.put(HYSKY, bins(90));
		local = new LocalNet(uri -> answers.get(uri.getHost() + uri.getPath()));
		feed = new PriceFeed(folder, local.net, () -> now);
		feed.onStatus(status::add);
	}

	@AfterEach
	void stop() {
		local.close();
	}

	private static Answer bins(int price) {
		return Answer.ok(IntStream.range(0, PriceFeed.MIN_BINS).mapToObj(i -> "\"ITEM_" + i + "\":" + price).collect(Collectors.joining(",", "{", "}")));
	}

	private List<String> fetch() {
		local.asked.clear();
		status.clear();
		if (feed.stale(now)) feed.fetchStale(now);
		return local.asked.stream().map(uri -> uri.substring("https://".length()).replaceAll("\\?.*", "")).toList();
	}

	@Test
	void fetchesWhatIsOld() {
		assertEquals(List.of(BAZAAR, ELITE, ITEMS), fetch());
		assertNull(feed.lastFailure());
		assertEquals(List.of(), fetch());
		now += 5 * MINUTE + 1;
		assertEquals(List.of(BAZAAR), fetch());
		now += 25 * MINUTE + 1;
		assertEquals(List.of(BAZAAR, ELITE), fetch());
	}

	@Test
	void oneFailingSourcePausesOnlyItself() {
		Answer bazaar = answers.put(BAZAAR, Answer.status(429));
		assertEquals(List.of(BAZAAR, ELITE, ITEMS), fetch());
		assertEquals("Bazaar prices failed: HTTP 429, next try in 15 min", status.getFirst());
		assertEquals("Bazaar prices failed: HTTP 429", feed.lastFailure());
		now += 14 * MINUTE;
		assertFalse(feed.stale(now));
		now += MINUTE;
		assertEquals(List.of(BAZAAR), fetch());
		now += 31 * MINUTE;
		assertEquals(List.of(ELITE), fetch());
		assertEquals("Bazaar prices failed: HTTP 429", feed.lastFailure());
		answers.put(BAZAAR, bazaar);
		now += 29 * MINUTE;
		assertEquals(List.of(BAZAAR), fetch());
		assertNull(feed.lastFailure());
	}

	@Test
	void aWorkingFallbackNeverPausesAndABlockedHostIsLeftAlone() {
		answers.put(ELITE, new Answer(429, Map.of("Retry-After", "7200"), new byte[0]));
		assertEquals(List.of(BAZAAR, ELITE, HYSKY, ITEMS), fetch());
		assertNull(feed.lastFailure());
		now += 30 * MINUTE + 1;
		assertEquals(List.of(BAZAAR, HYSKY), fetch());
		now += 90 * MINUTE;
		assertEquals(List.of(BAZAAR, ELITE, HYSKY), fetch());
	}

	@Test
	void bothBinsHostsDown() {
		answers.put(ELITE, Answer.status(403));
		answers.put(HYSKY, Answer.status(500));
		fetch();
		assertEquals("lowest BIN prices failed: HTTP 500, next try in 1 min", status.get(1));
		now += MINUTE;
		assertEquals(List.of(HYSKY), fetch());
		answers.put(HYSKY, bins(90));
		now += 5 * MINUTE;
		assertTrue(fetch().contains(HYSKY));
		assertNull(feed.lastFailure());
	}

	@ParameterizedTest
	@ValueSource(strings = {"{\"error\":\"busy\",\"status\":503}", "{\"status\":503,\"retry\":30}", "{}", "[]", "<html>"})
	void anAnswerThatIsNoPriceListTriesTheFallback(String answer) {
		fetch();
		answers.put(ELITE, Answer.ok(answer));
		now += 30 * MINUTE + 1;
		assertEquals(List.of(BAZAAR, ELITE, HYSKY), fetch());
		assertEquals(90, feed.book().get("ITEM_1").lowestBin());
		assertNull(feed.book().get("status"));
	}

	@Test
	void noPriceListAnywhereKeepsTheOldPrices() {
		fetch();
		answers.put(ELITE, Answer.ok("{\"error\":\"busy\",\"status\":503}"));
		answers.put(HYSKY, Answer.ok("{\"error\":\"busy\",\"status\":503}"));
		now += 30 * MINUTE + 1;
		fetch();
		assertEquals(100, feed.book().get("ITEM_1").lowestBin());
		assertEquals("lowest BIN prices failed: IOException", feed.lastFailure());
	}

	@Test
	void aRedirectToABlockedHostWaitsOnBoth() {
		answers.put(ELITE, Answer.redirect("https://" + HYSKY));
		answers.put(HYSKY, new Answer(429, Map.of("Retry-After", "7200"), new byte[0]));
		assertEquals(List.of(BAZAAR, ELITE, HYSKY, ITEMS), fetch());
		assertEquals("lowest BIN prices failed: HTTP 429, next try in 120 min", status.get(1));
		now += 119 * MINUTE;
		assertEquals(List.of(BAZAAR), fetch());
	}

	@Test
	void electionOnlyWhenOld() {
		assertNotNull(feed.fetchElection(now));
		now += PriceFeed.ELECTION_MAX_AGE - 1;
		assertNull(feed.fetchElection(now));
		now++;
		assertNotNull(feed.fetchElection(now));
		assertEquals(2, local.asked.size());
	}

	@Test
	void aFailedElectionWaitsOnItsOwn() {
		answers.put(ELECTION, Answer.ok("{\"success\":false}"));
		assertNull(feed.fetchElection(now));
		assertTrue(feed.stale(now));
		answers.put(ELECTION, Answer.ok("{\"mayor\":{\"name\":\"Cole\"}}"));
		now += MINUTE - 1;
		assertNull(feed.fetchElection(now));
		assertEquals(1, local.asked.size());
		now++;
		assertNotNull(feed.fetchElection(now));
	}
}
