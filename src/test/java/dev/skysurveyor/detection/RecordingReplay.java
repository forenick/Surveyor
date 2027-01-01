package dev.skysurveyor.detection;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.data.MiningPlaces;
import dev.skysurveyor.detection.ShaftEvent.AbilityExpired;
import dev.skysurveyor.detection.ShaftEvent.FossilEssence;
import dev.skysurveyor.detection.ShaftEvent.PetOut;
import dev.skysurveyor.detection.ShaftEvent.RareDrop;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.ShaftEvent.StashTransfer;
import dev.skysurveyor.detection.ShaftEvent.WarpFailed;
import dev.skysurveyor.detection.ShaftEvent.ZoneChanged;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StashEntry;
import dev.skysurveyor.journal.TrackingTimes;
import dev.skysurveyor.recorder.RecordingFiles;

public final class RecordingReplay {
	public static final Path RECORDINGS = Path.of("..", "Recordings");
	private static final long SAME_TICK_MILLIS = 50;
	static final String PET_SINCE = "0.30.0-alpha.95";
	private static final List<String> NO_PET = List.of("0.30.0-beta.1", "0.30.0-beta.2");
	static final Map<Class<? extends ShaftEvent>, String> NEWER_EVENTS = Map.of(RareDrop.class, "0.25.0-alpha.16",
			AbilityExpired.class, "0.26.0-alpha.1", WarpFailed.class, "0.26.0-alpha.21", FossilEssence.class, "0.26.0-alpha.22",
			StashTransfer.class, "0.28.1-alpha.4", PetOut.class, PET_SINCE);
	static final String SPAWN_RULE_SINCE = "0.28.1-alpha.4";
	static final String EVERY_HIT_SINCE = "0.30.0-alpha.124";
	private static final String BETA_WITHOUT_EVERY_HIT = "0.30.0-beta.3";
	static final String LATE_START_SINCE = "0.30.0-alpha.179";
	private static final Set<String> BETAS_WITHOUT_LATE_START = Set.of("0.30.0-beta.1", "0.30.0-beta.2", "0.30.0-beta.3", "0.30.0-beta.4", "0.30.0-beta.5");
	private static final Pattern DEATH_COLD = Pattern.compile("^(ShaftLeft\\[\\S+ DEATH .*?), cold -?\\d+");
	static final long ENTRY_MILLIS = 5;
	static final double PERFECTION_OFF = 0.005;

	private RecordingReplay() {
	}

	public record Timed(long t, String text) {
	}

	public record LiveCheck(boolean hasLive, List<Timed> live, List<Timed> replayed) {
		public int firstDifference() {
			for (int i = 0; i < Math.max(live.size(), replayed.size()); i++) {
				if (i >= live.size() || i >= replayed.size() || !live.get(i).text().equals(replayed.get(i).text())) return i;
			}
			return -1;
		}
	}

	public record Entry(String shaft, long entered, Long search, Double perfection) {
		static Entry of(JournalEntry entry) {
			return new Entry(entry.shaftId(), entry.enteredAt(), entry.searchMillis(), entry.perfection());
		}
	}

	public record EntryRow(Entry live, Entry replayed, boolean spawnChecked, boolean perfectionChecked, boolean beforeLog, boolean lateStart) {
		public boolean ok() {
			if (beforeLog) return true;
			if (replayed == null) return false;
			if (live.perfection() != null && replayed.perfection() == null) return false;
			if (perfectionChecked && live.perfection() != null && Math.abs(live.perfection() - replayed.perfection()) > PERFECTION_OFF) return false;
			if (!spawnChecked) return true;
			if (!lateStart && replayed.search() == null) return true;
			if (live.search() == null || replayed.search() == null) return Objects.equals(live.search(), replayed.search());
			return Math.abs(live.search() - replayed.search()) <= ENTRY_MILLIS;
		}
	}

	public static final class Feed {
		private final TextPatterns patterns;
		private final ShaftTracker tracker;
		private final JournalRun run;
		private final List<JournalEntry> entries = new ArrayList<>();
		private final List<MiningEntry> mining = new ArrayList<>();
		private final List<MiningEntry> elsewhere = new ArrayList<>();
		private final List<StashEntry> stashed = new ArrayList<>();
		private final List<BreakEntry> breaks = new ArrayList<>();
		private long now;
		private BooleanSupplier flask = () -> false;

		public Feed(TextPatterns patterns) {
			this(patterns, event -> {
			}, null);
		}

		public Feed(TextPatterns patterns, Consumer<ShaftEvent> beforeRun, JournalRun.Output output) {
			this(patterns, UNPRICED, beforeRun, output);
		}

		public Feed(TextPatterns patterns, JournalRun.Pricer pricer, Consumer<ShaftEvent> beforeRun, JournalRun.Output output) {
			this.patterns = patterns;
			tracker = new ShaftTracker(patterns, event -> {
				beforeRun.accept(event);
				run().onEvent(event, now);
			});
			JournalRun.Output then = output != null ? output : NO_OUTPUT;
			MiningPlaces places = MiningPlaces.defaults();
			run = new JournalRun(patterns, tracker::inMiningArea, () -> tracker.current() != null, () -> places.elsewhere(tracker.area(), tracker.zone()),
					pricer, new JournalRun.Output() {
				@Override
				public void onShaft(JournalEntry entry) {
					entries.add(entry);
					then.onShaft(entry);
				}

				@Override
				public void onMining(MiningEntry entry) {
					mining.add(entry);
					then.onMining(entry);
				}

				@Override
				public void onElsewhere(MiningEntry entry) {
					elsewhere.add(entry);
					then.onElsewhere(entry);
				}

				@Override
				public void onStash(StashEntry entry) {
					stashed.add(entry);
					then.onStash(entry);
				}

				@Override
				public void onBreak(BreakEntry entry) {
					breaks.add(entry);
					then.onBreak(entry);
				}

				@Override
				public void onPauseEnded(boolean shaft, boolean stillPaused) {
					then.onPauseEnded(shaft, stillPaused);
				}

				@Override
				public void onSessionBook(SessionBook book) {
					then.onSessionBook(book);
				}

				@Override
				public void onSessionEnded(JournalStats.SessionSummary ended) {
					then.onSessionEnded(ended);
				}
			}, () -> TrackingTimes.DEFAULTS);
		}

		public static Feed of(List<JsonObject> records) {
			return new Feed(patterns(records));
		}

		public Feed flask(BooleanSupplier flask) {
			this.flask = flask;
			return this;
		}

		public Feed all(List<JsonObject> records) {
			for (JsonObject record : records) accept(record);
			return this;
		}

		public void accept(JsonObject record) {
			now = time(record);
			switch (type(record)) {
				case "patterns" -> patterns.replaceOverrides(strings(record.getAsJsonArray("patternOverrides")));
				case "start" -> knowPet(record, tracker);
				case "chat" -> {
					feed(record, tracker, t -> {
					});
					run.onChat(record.get("legacy").getAsString(), now);
				}
				case "block_hit" -> feed(record, tracker, run::onBlockHit);
				case "block_break" -> {
					feed(record, tracker, t -> {
					});
					if (record.has("ticks")) {
						run.onBlockBreak(record.get("block").getAsString(), record.get("ticks").getAsInt(), record.get("clean").getAsBoolean(),
								record.has("gone") ? strings(record.getAsJsonArray("gone")) : List.of(), now);
					}
				}
				case "world_change" -> {
					feed(record, tracker, t -> {
					});
					run.onWorldChange(now);
				}
				case "tablist" -> {
					feed(record, tracker, t -> {
					});
					run.onTabList(strings(record.getAsJsonArray("lines")), now);
				}
				default -> feed(record, tracker, t -> {
				});
			}
			run.onTick(false, flask.getAsBoolean(), now);
		}

		public ShaftTracker tracker() {
			return tracker;
		}

		public JournalRun run() {
			return run;
		}

		public List<JournalEntry> entries() {
			return entries;
		}

		public List<MiningEntry> mining() {
			return mining;
		}

		public List<MiningEntry> elsewhere() {
			return elsewhere;
		}

		public List<StashEntry> stashed() {
			return stashed;
		}

		public List<BreakEntry> breaks() {
			return breaks;
		}
	}

	private static final JournalRun.Pricer UNPRICED = new JournalRun.Pricer() {
		@Override
		public JournalEntry withPrices(JournalEntry entry) {
			return entry;
		}

		@Override
		public MiningEntry withPrices(MiningEntry entry) {
			return entry;
		}
	};

	private static final JournalRun.Output NO_OUTPUT = new JournalRun.Output() {
		@Override
		public void onShaft(JournalEntry entry) {
		}

		@Override
		public void onMining(MiningEntry entry) {
		}

		@Override
		public void onStash(StashEntry entry) {
		}

		@Override
		public void onBreak(BreakEntry entry) {
		}

		@Override
		public void onPauseEnded(boolean shaft, boolean stillPaused) {
		}
	};

	public static List<ShaftEvent> replay(Path file) throws IOException {
		List<ShaftEvent> events = new ArrayList<>();
		replay(file, new ShaftTracker(TextPatterns.defaults(), events::add), t -> {
		}, t -> {
		});
		return events;
	}

	public static void replay(Path file, ShaftTracker tracker, LongConsumer clock, LongConsumer onBlockHit) throws IOException {
		for (JsonObject record : read(file)) {
			clock.accept(time(record));
			feed(record, tracker, onBlockHit);
		}
	}

	public static List<JsonObject> read(Path file) throws IOException {
		List<JsonObject> records = new ArrayList<>();
		for (String line : RecordingFiles.lines(file)) records.add(JsonParser.parseString(line).getAsJsonObject());
		return records;
	}

	public static TextPatterns patterns(List<JsonObject> records) {
		for (JsonObject record : records) {
			if (!type(record).equals("start") || !record.has("patternOverrides")) continue;
			return TextPatterns.builtInWith(strings(record.getAsJsonArray("patternOverrides")));
		}
		return TextPatterns.builtInWith(List.of());
	}

	public static void feed(JsonObject record, ShaftTracker tracker, LongConsumer onBlockHit) {
		long t = time(record);
		switch (type(record)) {
			case "world_change" -> tracker.onWorldChange(t);
			case "chat" -> tracker.onChat(t, record.get("legacy").getAsString(), strings(record.getAsJsonArray("hover")));
			case "scoreboard" -> tracker.onScoreboard(t, strings(record.getAsJsonArray("lines")));
			case "tablist" -> tracker.onTabList(t, strings(record.getAsJsonArray("lines")));
			case "actionbar" -> tracker.onActionBar(record.get("legacy").getAsString());
			case "block_break" -> tracker.onBlockBreak(record.get("block").getAsString(),
					record.has("gone") ? strings(record.getAsJsonArray("gone")) : List.of());
			case "block_hit" -> {
				tracker.onBlockHit(t);
				onBlockHit.accept(t);
			}
			default -> {
			}
		}
	}

	private static boolean hasLateStart(String version) {
		return version != null && !BETAS_WITHOUT_LATE_START.contains(version) && compareVersions(version, LATE_START_SINCE) >= 0;
	}

	// before that version the scoreboard could put the cold you died at back to 0 on the way out
	static String comparable(String version, String event) {
		return hasLateStart(version) ? event : DEATH_COLD.matcher(event).replaceFirst("$1");
	}

	public static LiveCheck liveCheck(List<JsonObject> records) {
		boolean hasLive = records.stream().anyMatch(record -> type(record).equals("start") && record.has("live"));
		String version = version(records);
		boolean zones = records.stream().anyMatch(record -> type(record).equals("start") && record.has("zones"));
		List<Timed> live = new ArrayList<>();
		List<Timed> replayed = new ArrayList<>();
		long[] now = {0};
		boolean[] synced = {false};
		TextPatterns patterns = patterns(records);
		ShaftTracker tracker = new ShaftTracker(patterns, event -> {
			boolean known = event instanceof ZoneChanged ? zones : knows(version, event);
			if (synced[0] && known) replayed.add(new Timed(now[0], comparable(version, EventText.of(event))));
		});
		long syncedAt = -1;
		for (JsonObject record : records) {
			now[0] = time(record);
			switch (type(record)) {
				case "live" -> {
					if (!synced[0]) continue;
					String text = record.get("event").getAsString();
					boolean syncLeft = live.isEmpty() && text.startsWith(ShaftLeft.class.getSimpleName())
							&& now[0] - syncedAt <= SAME_TICK_MILLIS;
					if (!syncLeft) live.add(new Timed(now[0], comparable(version, text)));
				}
				case "patterns" -> patterns.replaceOverrides(strings(record.getAsJsonArray("patternOverrides")));
				case "start" -> knowPet(record, tracker);
				case "world_change" -> {
					feed(record, tracker, t -> {
					});
					if (!synced[0]) {
						synced[0] = true;
						syncedAt = now[0];
					}
				}
				default -> feed(record, tracker, t -> {
				});
			}
		}
		return new LiveCheck(hasLive, live, replayed);
	}

	public static List<EntryRow> entryCheck(List<JsonObject> records, List<JournalEntry> replayed) {
		return checkEntries(records, replayed.stream().map(Entry::of).toList());
	}

	static List<EntryRow> checkEntries(List<JsonObject> records, List<Entry> replayed) {
		String version = version(records);
		boolean spawnRule = version != null && compareVersions(version, SPAWN_RULE_SINCE) >= 0;
		boolean everyHit = version != null && !version.equals(BETA_WITHOUT_EVERY_HIT) && compareVersions(version, EVERY_HIT_SINCE) >= 0;
		boolean lateStart = hasLateStart(version);
		List<EntryRow> rows = new ArrayList<>();
		long logStart = records.isEmpty() ? 0 : time(records.getFirst());
		for (JsonObject record : records) {
			if (!type(record).equals("live_entry")) continue;
			Entry live = new Entry(record.get("shaft").isJsonNull() ? null : record.get("shaft").getAsString(), record.get("entered").getAsLong(),
					record.has("search") ? record.get("search").getAsLong() : null,
					record.has("perfection") ? record.get("perfection").getAsDouble() : null);
			Entry match = replayed.stream()
					.filter(entry -> Objects.equals(entry.shaft(), live.shaft()) && Math.abs(entry.entered() - live.entered()) <= ENTRY_MILLIS)
					.findFirst().orElse(null);
			rows.add(new EntryRow(live, match, spawnRule && !rows.isEmpty(), everyHit, live.entered() < logStart, lateStart));
		}
		return rows;
	}

	public static void knowPet(JsonObject start, ShaftTracker tracker) {
		if (!start.has("pet")) return;
		JsonObject pet = start.getAsJsonObject("pet");
		String rarity = pet.get("rarity").getAsString();
		tracker.knowPet(new Pet(pet.get("name").getAsString(), pet.get("level").getAsInt(), rarity.isEmpty() ? ' ' : rarity.charAt(0)),
				pet.has("line") ? pet.get("line").getAsString() : null);
	}

	public static String version(List<JsonObject> records) {
		return records.stream().filter(record -> type(record).equals("start") && record.has("version")
				&& !record.get("version").isJsonNull()).map(record -> record.get("version").getAsString().split("\\+")[0]).findFirst().orElse(null);
	}

	static boolean knows(String version, ShaftEvent event) {
		if (event instanceof PetOut && version != null && NO_PET.contains(version)) return false;
		String since = NEWER_EVENTS.get(event.getClass());
		return since == null || version != null && compareVersions(version, since) >= 0;
	}

	static int compareVersions(String a, String b) {
		String[] aParts = a.split("-", 2);
		String[] bParts = b.split("-", 2);
		int core = compareDotted(aParts[0], bParts[0]);
		if (core != 0) return core;
		if (aParts.length != bParts.length) return aParts.length == 1 ? 1 : -1;
		return aParts.length == 1 ? 0 : compareDotted(aParts[1], bParts[1]);
	}

	private static int compareDotted(String a, String b) {
		String[] as = a.split("\\.");
		String[] bs = b.split("\\.");
		for (int i = 0; i < Math.min(as.length, bs.length); i++) {
			boolean numbers = as[i].matches("\\d+") && bs[i].matches("\\d+");
			int c = numbers ? Long.compare(Long.parseLong(as[i]), Long.parseLong(bs[i])) : as[i].compareTo(bs[i]);
			if (c != 0) return c;
		}
		return Integer.compare(as.length, bs.length);
	}

	public static long time(JsonObject record) {
		return record.get("t").getAsLong();
	}

	public static String type(JsonObject record) {
		return record.get("type").getAsString();
	}

	public static List<String> strings(JsonArray array) {
		if (array == null) return List.of();
		return array.asList().stream().map(JsonElement::getAsString).toList();
	}
}
