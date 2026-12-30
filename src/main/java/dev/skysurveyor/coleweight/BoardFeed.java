package dev.skysurveyor.coleweight;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.Backoff;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Net;
import dev.skysurveyor.util.SafeWrite;

// asks for the list only while something shows it. the last one stays in a file for the next start
final class BoardFeed {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final URI LIST = Net.own("coleweight");
	static final String CACHE = "coleweight.json";
	private static final long HOUR = 60 * 60_000L;
	private static final long AGAIN_MILLIS = 10 * 60_000L;
	// the server makes a new list every hour, and the old one can come out of a cache for 6 minutes more
	private static final long NEW_LIST_MILLIS = HOUR + 6 * 60_000L;

	interface Source {
		String fetch() throws IOException, InterruptedException;
	}

	private final BooleanSupplier allowed;
	private final Source source;
	private final Path cache;
	private final Executor thread;
	private final AtomicBoolean asking = new AtomicBoolean();
	private final Backoff backoff = new Backoff();
	private boolean cacheRead;
	private volatile WeightBoard board;
	private volatile boolean failed;
	private volatile long nextAt;

	BoardFeed(BooleanSupplier allowed, Source source, Path cache, Executor thread) {
		this.allowed = allowed;
		this.source = source;
		this.cache = cache;
		this.thread = thread;
	}

	WeightBoard board() {
		return board;
	}

	boolean failed() {
		return failed;
	}

	void wanted(long now) {
		if (now < nextAt || !asking.compareAndSet(false, true)) return;
		thread.execute(() -> {
			try {
				Guard.run("coleweight list", () -> load(now));
			} finally {
				asking.set(false);
			}
		});
	}

	private void load(long now) {
		if (!cacheRead) {
			cacheRead = true;
			readCache();
		}
		if (board != null && now - board.at() < NEW_LIST_MILLIS) {
			nextAt = next(now);
			return;
		}
		// turned off while this waited for its thread
		if (!allowed.getAsBoolean()) return;
		// also when something below breaks in a way nobody thought of, or every tick would ask
		nextAt = now + AGAIN_MILLIS;
		long before = board == null ? 0 : board.at();
		String json;
		try {
			json = source.fetch();
			board = WeightBoard.parse(json);
		} catch (IOException | JsonParseException e) {
			LOGGER.info("Coleweight list not fetched ({})", e.toString());
			failed = true;
			backoff.failed(now, e);
			nextAt = now + backoff.left(now);
			return;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return;
		}
		failed = false;
		backoff.worked();
		// the same list again: the server can't get a newer one either
		nextAt = board.at() == before ? now + HOUR : next(now);
		try {
			SafeWrite.write(cache, json);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", cache, e.toString());
		}
	}

	private long next(long now) {
		return Math.clamp(board.at() + NEW_LIST_MILLIS, now + AGAIN_MILLIS, now + NEW_LIST_MILLIS);
	}

	private void readCache() {
		try {
			if (Files.exists(cache)) board = WeightBoard.parse(Files.readString(cache, StandardCharsets.UTF_8));
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Ignoring broken {}: {}", cache, e.toString());
		}
	}
}
