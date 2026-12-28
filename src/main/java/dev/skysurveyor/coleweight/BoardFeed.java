package dev.skysurveyor.coleweight;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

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
	static final URI LIST = URI.create("https://" + Net.OWN_SERVER + "/v1/coleweight");
	static final String CACHE = "coleweight.json";
	private static final long HOUR = 60 * 60_000L;
	private static final long AGAIN_MILLIS = 10 * 60_000L;

	interface Source {
		String fetch() throws IOException, InterruptedException;
	}

	private final Source source;
	private final Path cache;
	private final Executor thread;
	private final AtomicBoolean asking = new AtomicBoolean();
	private final Backoff backoff = new Backoff();
	private boolean cacheRead;
	private volatile WeightBoard board;
	private volatile boolean failed;
	private volatile long nextAt;

	BoardFeed(Source source, Path cache, Executor thread) {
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
		if (board != null && now - board.at() < HOUR) {
			nextAt = next(now);
			return;
		}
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
		nextAt = next(now);
		try {
			SafeWrite.write(cache, json);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", cache, e.toString());
		}
	}

	// an hour after the list was made. the server keeps an old one while it can't reach ninjune.dev
	private long next(long now) {
		return Math.clamp(board.at() + HOUR, now + AGAIN_MILLIS, now + HOUR);
	}

	private void readCache() {
		try {
			if (Files.exists(cache)) board = WeightBoard.parse(Files.readString(cache, StandardCharsets.UTF_8));
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Ignoring broken {}: {}", cache, e.toString());
		}
	}
}
