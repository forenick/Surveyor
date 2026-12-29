package dev.skysurveyor.money;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.Backoff;
import dev.skysurveyor.util.Net;
import dev.skysurveyor.util.SafeWrite;

// fetches run on the io thread, other threads only read the volatile fields
final class PriceFeed {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final long BAZAAR_MAX_AGE = 5 * 60_000L;
	static final long BINS_MAX_AGE = 30 * 60_000L;
	static final long NAMES_MAX_AGE = 7 * 24 * 60 * 60_000L;
	static final int MIN_BINS = 1000;
	private static final int MAX_BYTES = 64 * 1024 * 1024;
	private static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
	private static final List<URI> BINS = List.of(
			URI.create("https://api.eliteskyblock.com/resources/auctions/neu?mode=smooth"),
			URI.create("https://hysky.de/api/auctions/lowestbins"));
	private static final URI ITEMS = URI.create("https://api.hypixel.net/v2/resources/skyblock/items");
	// every shaft saves whether Fiesta was on, so a new mayor has to show up soon
	static final long ELECTION_MAX_AGE = 10 * 60_000L;
	private static final URI ELECTION = URI.create("https://api.hypixel.net/v2/resources/skyblock/election");

	private static final String BAZAAR_NAME = "Bazaar";
	private static final String BINS_NAME = "lowest BIN";
	private static final String ITEMS_NAME = "item names and NPC";

	private final Path pricesFile;
	private final Path itemsFile;
	private final Net net;
	private final LongSupplier clock;
	private final Backoff bazaarWait = new Backoff();
	private final Map<URI, Backoff> binsWait = new LinkedHashMap<>();
	private final Backoff itemsWait = new Backoff();
	private final Backoff electionWait = new Backoff();

	private volatile PriceBook book = PriceBook.EMPTY;
	private volatile Map<String, String> names = Map.of();
	private volatile Map<String, String> tiers = Map.of();
	private volatile Map<String, String> models = Map.of();
	private volatile Map<String, List<String>> skins = Map.of();
	private volatile Set<String> skinIds = Set.of();
	private long namesAt;
	private final Map<String, String> failures = new LinkedHashMap<>();
	private volatile String lastFailure;
	private long electionAt = Long.MIN_VALUE / 2;

	PriceFeed(Path folder, String version) {
		this(folder, new Net(version), System::currentTimeMillis);
	}

	PriceFeed(Path folder, Net net, LongSupplier clock) {
		this.pricesFile = folder.resolve("prices.json");
		this.itemsFile = folder.resolve("items.json");
		this.net = net;
		this.clock = clock;
		for (URI uri : BINS) binsWait.put(uri, new Backoff());
	}

	void close() {
		net.close();
	}

	PriceBook book() {
		return book;
	}

	Map<String, String> names() {
		return names;
	}

	Map<String, String> tiers() {
		return tiers;
	}

	Map<String, String> models() {
		return models;
	}

	Map<String, List<String>> skins() {
		return skins;
	}

	void skinIds(Set<String> ids) {
		skinIds = Set.copyOf(ids);
	}

	void loadCache() {
		JsonObject prices = readJson(pricesFile);
		if (prices != null) {
			try {
				book = PriceBook.fromJson(prices);
			} catch (RuntimeException e) {
				LOGGER.warn("Ignoring broken {}: {}", pricesFile, e.toString());
			}
		}
		JsonObject cached = readJson(itemsFile);
		if (cached != null && cached.has("names") && cached.has("npc")) {
			try {
				Map<String, String> loaded = map(cached, "names", JsonElement::getAsString);
				book = book.withNpc(PriceBook.parseBins(cached.getAsJsonObject("npc")));
				names = loaded;
				// older caches have no tiers or models, 0 fetches them again
				namesAt = cached.has("at") && cached.has("tiers") && cached.has("models") ? cached.get("at").getAsLong() : 0;
				if (cached.has("tiers")) tiers = map(cached, "tiers", JsonElement::getAsString);
				if (cached.has("models")) models = map(cached, "models", JsonElement::getAsString);
				if (cached.has("skins")) {
					Map<String, List<String>> loadedSkins = new HashMap<>();
					for (Map.Entry<String, JsonElement> e : cached.getAsJsonObject("skins").entrySet()) {
						List<String> parts = new ArrayList<>();
						e.getValue().getAsJsonArray().forEach(part -> parts.add(part.getAsString()));
						if (!parts.isEmpty()) loadedSkins.put(e.getKey(), List.copyOf(parts));
					}
					skins = Map.copyOf(loadedSkins);
				}
			} catch (RuntimeException e) {
				LOGGER.warn("Ignoring broken {}: {}", itemsFile, e.toString());
			}
		}
	}

	boolean stale(long now) {
		return bazaarDue(now) || binsDue(now) || itemsDue(now);
	}

	private boolean bazaarDue(long now) {
		return now - book.bazaarAt() > BAZAAR_MAX_AGE && bazaarWait.ready(now);
	}

	private boolean binsDue(long now) {
		return now - book.binsAt() > BINS_MAX_AGE && binsWait.values().stream().anyMatch(wait -> wait.ready(now));
	}

	private boolean itemsDue(long now) {
		return now - namesAt > NAMES_MAX_AGE && itemsWait.ready(now);
	}

	private volatile Consumer<String> status = text -> {
	};

	void fetchStale(long now) {
		boolean changed = false;
		if (bazaarDue(now)) {
			try {
				JsonObject json = get(BAZAAR);
				Map<String, ItemPrice> bazaar = nonEmpty(PriceBook.parseBazaar(json), "Bazaar");
				book = book.withBazaar(bazaar, PriceBook.parseDepth(json), PriceBook.parseWeekly(json), clock.getAsLong());
				changed = true;
				bazaarWait.worked();
				worked(BAZAAR_NAME);
				status.accept("Bazaar fetched, " + bazaar.size() + " items");
			} catch (IOException | RuntimeException e) {
				bazaarWait.failed(clock.getAsLong(), e);
				failed(BAZAAR_NAME, e, bazaarWait.left(clock.getAsLong()));
			}
		}
		if (binsDue(now)) {
			Exception last = null;
			for (URI uri : BINS) {
				Backoff wait = binsWait.get(uri);
				if (!wait.ready(now)) continue;
				try {
					Map<String, Double> bins = PriceBook.parseBins(get(uri));
					if (bins.size() < MIN_BINS) throw new IOException(uri.getHost() + " sent no price list");
					book = book.withBins(bins, clock.getAsLong());
					changed = true;
					wait.worked();
					worked(BINS_NAME);
					status.accept("lowest BINs fetched from " + uri.getHost() + ", " + bins.size() + " items");
					last = null;
					break;
				} catch (IOException | RuntimeException e) {
					LOGGER.warn("Could not get lowest BIN prices from {}: {}", uri.getHost(), e.toString());
					last = e;
					if (e instanceof Interrupted || e instanceof Net.Closed) break;
					String answered = e instanceof Net.BadStatus bad ? bad.host() : uri.getHost();
					binsWait.forEach((bin, its) -> {
						if (bin.equals(uri) || bin.getHost().equalsIgnoreCase(answered)) its.failed(clock.getAsLong(), e);
					});
				}
			}
			// one working source is enough, so it only counts as failed when none answered
			if (last != null) {
				long at = clock.getAsLong();
				failed(BINS_NAME, last, binsWait.values().stream().mapToLong(wait -> wait.left(at)).min().orElse(0));
			}
		}
		if (changed) writeJson(pricesFile, book.toJson());
		if (itemsDue(now)) {
			try {
				JsonObject items = get(ITEMS);
				Map<String, Double> npc = ItemIds.parseNpcPrices(items);
				Map<String, String> parsed = nonEmpty(ItemIds.parseHypixelItems(items), "item list");
				names = Map.copyOf(parsed);
				tiers = Map.copyOf(ItemIds.parseTiers(items));
				models = Map.copyOf(ItemIds.parseModels(items));
				skins = Map.copyOf(ItemIds.parseSkins(items, skinIds));
				book = book.withNpc(npc);
				namesAt = clock.getAsLong();
				itemsWait.worked();
				worked(ITEMS_NAME);
				JsonObject json = new JsonObject();
				json.addProperty("at", namesAt);
				json.add("names", json(names, JsonPrimitive::new));
				json.add("npc", json(npc, JsonPrimitive::new));
				json.add("tiers", json(tiers, JsonPrimitive::new));
				json.add("models", json(models, JsonPrimitive::new));
				json.add("skins", json(skins, parts -> {
					JsonArray array = new JsonArray();
					parts.forEach(array::add);
					return array;
				}));
				writeJson(itemsFile, json);
				status.accept("item names fetched, " + names.size() + " items");
			} catch (IOException | RuntimeException e) {
				itemsWait.failed(clock.getAsLong(), e);
				failed(ITEMS_NAME, e, itemsWait.left(clock.getAsLong()));
			}
		}
	}

	JsonObject fetchElection(long now) {
		if (now - electionAt < ELECTION_MAX_AGE || !electionWait.ready(now)) return null;
		try {
			JsonObject json = get(ELECTION);
			if (!json.has("mayor")) throw new IOException("no mayor in the election data");
			electionAt = now;
			electionWait.worked();
			return json;
		} catch (IOException | RuntimeException e) {
			if (e instanceof Interrupted) Thread.currentThread().interrupt();
			electionWait.failed(clock.getAsLong(), e);
			LOGGER.warn("Could not get the election data, next try in {}: {}", minutes(electionWait.left(clock.getAsLong())), e.toString());
			return null;
		}
	}

	// an error can come as a 200 and parse to nothing, that must not wipe the cached prices
	private static <T extends Map<?, ?>> T nonEmpty(T parsed, String what) throws IOException {
		if (parsed.isEmpty()) throw new IOException(what + " sent no prices");
		return parsed;
	}

	private void worked(String what) {
		failures.remove(what);
		lastFailure = failures.isEmpty() ? null : String.join(", ", failures.values());
	}

	private void failed(String what, Exception e, long wait) {
		if (e instanceof Net.Closed) return;
		if (e instanceof Interrupted) Thread.currentThread().interrupt();
		LOGGER.warn("Could not get {} prices, next try in {}: {}", what, minutes(wait), e.toString());
		String text = what + " prices failed: " + (e instanceof Net.BadStatus bad ? "HTTP " + bad.status() : e.getClass().getSimpleName());
		failures.put(what, text);
		lastFailure = String.join(", ", failures.values());
		status.accept(text + ", next try in " + minutes(wait));
	}

	private static String minutes(long millis) {
		return Math.ceilDiv(millis, 60_000L) + " min";
	}

	String lastFailure() {
		return lastFailure;
	}

	void onStatus(Consumer<String> value) {
		status = value;
	}

	private JsonObject get(URI uri) throws IOException {
		byte[] body;
		try {
			body = net.get(uri, MAX_BYTES);
		} catch (InterruptedException e) {
			throw new Interrupted(e);
		}
		try (InputStreamReader in = new InputStreamReader(new ByteArrayInputStream(body), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(in).getAsJsonObject();
		} catch (JsonParseException | IllegalStateException e) {
			throw new IOException(uri.getHost() + " sent unreadable json", e);
		}
	}

	private static <V> Map<String, V> map(JsonObject json, String key, Function<JsonElement, V> value) {
		Map<String, V> out = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : json.getAsJsonObject(key).entrySet()) out.put(e.getKey(), value.apply(e.getValue()));
		return Map.copyOf(out);
	}

	private static <V> JsonObject json(Map<String, V> map, Function<V, JsonElement> value) {
		JsonObject out = new JsonObject();
		map.forEach((key, v) -> out.add(key, value.apply(v)));
		return out;
	}

	private static JsonObject readJson(Path file) {
		if (!Files.exists(file)) return null;
		try {
			return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Could not read {}: {}", file, e.toString());
			return null;
		}
	}

	private static void writeJson(Path file, JsonObject json) {
		try {
			SafeWrite.write(file, json.toString());
		} catch (IOException e) {
			LOGGER.warn("Could not write {}: {}", file, e.toString());
		}
	}

	private static final class Interrupted extends IOException {
		Interrupted(InterruptedException cause) {
			super("interrupted", cause);
		}
	}
}
