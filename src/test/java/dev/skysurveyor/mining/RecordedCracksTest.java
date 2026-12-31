package dev.skysurveyor.mining;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.skysurveyor.recorder.RecordingFiles;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RecordedCracksTest {
	private static final int STEP = 5;
	// a clear this close to the break is the break itself
	private static final long CLEARED = 60;

	private record Shown(long at, int stage) {
	}

	private static final class Seen {
		final long since;
		final List<Shown> ours = new ArrayList<>();
		final List<Shown> server = new ArrayList<>();
		boolean again;

		Seen(long since) {
			this.since = since;
		}
	}

	private record Miss(double ours, double server, int blocks) {
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void closerToTheBlockThanTheServersCracks(boolean boost) throws Exception {
		Miss miss = miss(Path.of("src/test/resources/samples/block-cracks-2026-12-31.jsonl"), boost);
		assertTrue(miss.blocks() >= 30, miss.toString());
		assertTrue(miss.ours() < 0.6 * miss.server(), miss.toString());
	}

	private static Miss miss(Path file, boolean boost) throws Exception {
		BlockCracks cracks = new BlockCracks();
		Map<Long, Seen> seen = new HashMap<>();
		double ours = 0;
		double server = 0;
		int blocks = 0;
		long now = 0;
		for (JsonObject event : events(file)) {
			long t = event.get("t").getAsLong();
			for (; now < t; now += STEP) {
				long at = now;
				cracks.draw(at, (pos, share) -> {
					if (seen.containsKey(pos)) seen.get(pos).ours.add(new Shown(at, BlockCracks.stage(share)));
				});
			}
			long pos = pos(event);
			switch (event.get("type").getAsString()) {
				case "block_hit" -> {
					cracks.onHit(pos, event.get("block").getAsString(), event.get("boost").getAsBoolean(), t);
					if (seen.containsKey(pos)) seen.get(pos).again = true;
					else seen.put(pos, new Seen(t));
				}
				case "block_crack" -> {
					if (seen.containsKey(pos)) seen.get(pos).server.add(new Shown(t, event.get("stage").getAsInt()));
				}
				default -> {
					cracks.onBreak(pos, t);
					Seen block = seen.remove(pos);
					if (block == null || block.again || block.ours.isEmpty() || event.get("boost").getAsBoolean() != boost) continue;
					block.server.removeIf(shown -> shown.stage() > BlockCracks.LAST_STAGE && t - shown.at() <= CLEARED);
					ours += off(block.ours, block.since, t);
					server += off(block.server, block.since, t);
					blocks++;
				}
			}
		}
		return new Miss(ours / blocks, server / blocks, blocks);
	}

	// a hit has no block in the log, so it gets the one of the break that follows
	private static List<JsonObject> events(Path file) throws Exception {
		List<JsonObject> events = new ArrayList<>();
		for (String line : RecordingFiles.lines(file)) {
			if (line.contains("\"type\":\"block_")) events.add(JsonParser.parseString(line).getAsJsonObject());
		}
		Map<Long, JsonObject> breaks = new HashMap<>();
		for (JsonObject event : events.reversed()) {
			String type = event.get("type").getAsString();
			if (type.equals("block_break")) breaks.put(pos(event), event);
			if (!type.equals("block_hit")) continue;
			JsonObject broke = breaks.get(pos(event));
			event.addProperty("block", broke == null ? "?" : broke.get("block").getAsString());
			event.addProperty("boost", broke != null && broke.get("boost").getAsBoolean());
		}
		return events;
	}

	private static long pos(JsonObject event) {
		return event.get("x").getAsLong() * 1_000_000 + event.get("y").getAsLong() * 1_000 + event.get("z").getAsLong();
	}

	private static double off(List<Shown> shown, long from, long to) {
		double sum = 0;
		int steps = 0;
		for (long at = from; at < to; at += STEP) {
			double crack = 0;
			for (Shown s : shown) {
				if (s.at() > at) break;
				crack = s.stage() > BlockCracks.LAST_STAGE ? 0 : (s.stage() + 1) / 10.0;
			}
			sum += Math.abs(crack - (double) (at - from) / (to - from));
			steps++;
		}
		return sum / steps;
	}
}
