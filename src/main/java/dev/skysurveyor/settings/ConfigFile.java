package dev.skysurveyor.settings;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.SafeWrite;

final class ConfigFile {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	// these read key by key, so one bad value doesn't reset the whole section
	static final Gson GSON = new GsonBuilder().setPrettyPrinting().registerTypeAdapter(JournalSettings.class, lenient(JournalSettings::read))
			.registerTypeAdapter(PersonalBestSettings.class, lenient(PersonalBestSettings::read))
			.registerTypeAdapter(CalculatorSettings.class, lenient(CalculatorSettings::read))
			.registerTypeAdapter(JournalLayout.class, lenient(JournalLayout::read)).create();

	private final Path file;
	private final AtomicReference<Settings> memory = new AtomicReference<>(Settings.DEFAULTS);
	private volatile String saveError;
	// false = defaults may stand in for what the player picked, so nothing may delete logs by them
	private volatile boolean readCleanly;
	private final Set<String> unread = ConcurrentHashMap.newKeySet();
	private final Map<String, Integer> unsaved = new ConcurrentHashMap<>();
	private volatile boolean sectionsRead;
	private long loadedMtime = Long.MIN_VALUE;

	private static <T> JsonDeserializer<T> lenient(Function<JsonElement, T> read) {
		return (json, type, context) -> read.apply(json);
	}

	ConfigFile(Path folder) {
		this.file = folder.resolve("config.json");
	}

	Settings get() {
		return memory.get();
	}

	// from here until its save the file is older than memory, a reload in between leaves the section alone
	<T> void change(ConfigSection<T> section, T value) {
		unsaved.merge(section.key(), 1, Integer::sum);
		set(section, value);
	}

	<T> void saveChange(ConfigSection<T> section, T before, T after) {
		save(section, before, after);
		unsaved.computeIfPresent(section.key(), (key, count) -> count == 1 ? null : count - 1);
	}

	// one section only: another thread can be changing a different one
	<T> void set(ConfigSection<T> section, T value) {
		memory.updateAndGet(settings -> section.in(settings, value));
	}

	String saveError() {
		return saveError;
	}

	// leaves memory alone: this runs later on the io thread and would undo a newer change
	// keys of other versions stay. unless a section is whole, only changed keys are written, so hand edits stay too
	<T> void save(ConfigSection<T> section, T before, T after) {
		String key = section.key();
		boolean defaults = section.whole() && after.equals(section.of(Settings.DEFAULTS));
		JsonObject old = GSON.toJsonTree(before).getAsJsonObject();
		save(json -> {
			JsonObject now = GSON.toJsonTree(after).getAsJsonObject();
			if (!readable(section, json)) copyAside();
			if (section.whole()) {
				if (json.get(key) instanceof JsonObject had) keepOtherKeys(section, had, now);
				if (defaults && now.equals(GSON.toJsonTree(after))) json.remove(key);
				else json.add(key, now);
				return;
			}
			JsonObject part = json.has(key) && json.get(key).isJsonObject() ? json.getAsJsonObject(key) : new JsonObject();
			now.entrySet().forEach(e -> {
				if (!Objects.equals(old.get(e.getKey()), e.getValue())) part.add(e.getKey(), e.getValue());
			});
			old.keySet().forEach(k -> {
				if (!now.has(k)) part.remove(k);
			});
			json.add(key, part);
		});
	}

	private static boolean readable(ConfigSection<?> section, JsonObject json) {
		JsonElement part = json.get(section.key());
		// some sections read a list or a text as their defaults
		if (part != null && !part.isJsonNull() && !part.isJsonObject()) return false;
		try {
			read(section, json);
			return true;
		} catch (RuntimeException e) {
			return false;
		}
	}

	private static void keepOtherKeys(ConfigSection<?> section, JsonObject had, JsonObject now) {
		Set<String> known = Arrays.stream(section.type().getRecordComponents()).map(RecordComponent::getName).collect(Collectors.toSet());
		had.entrySet().forEach(e -> {
			if (!known.contains(e.getKey())) now.add(e.getKey(), e.getValue());
		});
	}

	private interface Edit {
		void on(JsonObject json) throws IOException;
	}

	private void save(Edit edit) {
		try {
			// a file with a typo throws here, so a broken hand edit is never written over
			JsonObject json = Files.exists(file) && !copyLostAside()
					? JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject()
					: json(memory.get());
			edit.on(json);
			// loadedMtime stays as it is, so the next reload picks up hand edits made before this save
			SafeWrite.write(file, GSON.toJson(json));
			saveError = null;
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Could not save {}: {}", file, e.toString());
			saveError = e.toString();
		}
	}

	static JsonObject json(Settings settings) {
		JsonObject json = new JsonObject();
		for (ConfigSection<?> section : ConfigSection.ALL) {
			if (section.whole() && section.isDefault(settings)) continue;
			json.add(section.key(), GSON.toJsonTree(section.of(settings)));
		}
		return json;
	}

	static Settings parse(JsonObject json) {
		Settings settings = Settings.DEFAULTS;
		for (ConfigSection<?> section : ConfigSection.ALL) settings = parse(section, json, settings);
		return settings;
	}

	private static <T> Settings parse(ConfigSection<T> section, JsonObject json, Settings settings) {
		try {
			T loaded = read(section, json);
			return loaded == null ? settings : section.in(settings, loaded);
		} catch (RuntimeException e) {
			return settings;
		}
	}

	private static <T> T read(ConfigSection<T> section, JsonObject json) {
		if (json.has(section.key())) return section.read(json.get(section.key()));
		// a file from before this section reads like one with none of its keys, not like a new install
		return section.whole() ? null : section.read(new JsonObject());
	}

	// a power cut can leave the file empty or full of zeros, and then no save would ever work again
	// a copy: if writing the new file fails too, the next start still has to see that settings were lost
	private boolean copyLostAside() throws IOException {
		if (!Files.exists(file) || !Files.readString(file, StandardCharsets.UTF_8).chars().allMatch(c -> c == 0 || Character.isWhitespace(c))) return false;
		copyAside();
		return true;
	}

	private void copyAside() throws IOException {
		Path aside = file.resolveSibling(file.getFileName() + "." + Files.getLastModifiedTime(file).toMillis() + ".bad");
		Files.copy(file, aside, StandardCopyOption.REPLACE_EXISTING);
		LOGGER.warn("Could not read all of {}, copied it to {}", file, aside);
	}

	void reloadIfChanged() {
		try {
			boolean lost = Files.exists(file) && Files.getLastModifiedTime(file).toMillis() != loadedMtime && copyLostAside();
			if (lost || !Files.exists(file)) {
				// the lost file may have said to keep every game log, and the next start would delete them after 7 days
				memory.set(lost ? Settings.DEFAULTS.withDev(DevSettings.DEFAULTS.withKeepRecordings(DevSettings.KeepRecordings.FOREVER)) : Settings.DEFAULTS);
				SafeWrite.write(file, GSON.toJson(json(memory.get())));
			}
			long mtime = Files.getLastModifiedTime(file).toMillis();
			if (mtime == loadedMtime) return;
			loadedMtime = mtime;
			JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
			boolean clean = true;
			for (ConfigSection<?> section : ConfigSection.ALL) clean &= load(section, json);
			sectionsRead = true;
			readCleanly = clean && !lost && !keepUnknown(json);
			saveError = null;
		} catch (IOException | RuntimeException e) {
			readCleanly = false;
			sectionsRead = false;
			LOGGER.warn("Could not read {}: {}", file, e.toString());
		}
	}

	boolean readCleanly() {
		return readCleanly;
	}

	boolean readCleanly(String key) {
		return sectionsRead && !unread.contains(key);
	}

	private <T> boolean load(ConfigSection<T> section, JsonObject json) {
		try {
			T loaded = read(section, json);
			T value = loaded == null ? section.of(Settings.DEFAULTS) : loaded;
			memory.updateAndGet(settings -> unsaved.containsKey(section.key()) ? settings : section.in(settings, value));
			unread.remove(section.key());
			// a change made before the first read sits on defaults, those may not decide which logs go
			return !unsaved.containsKey(section.key());
		} catch (RuntimeException e) {
			unread.add(section.key());
			LOGGER.warn("Could not read \"{}\" in {}: {}", section.key(), file, e.toString());
			return false;
		}
	}

	// a typo or a newer version's choice reads as null = 7 days, and that would delete logs the player keeps
	private static boolean keepUnknown(JsonObject json) {
		if (!json.has("dev") || !json.get("dev").isJsonObject()) return false;
		JsonElement keep = json.getAsJsonObject("dev").get("keepRecordings");
		return keep != null && !keep.isJsonNull() && GSON.fromJson(keep, DevSettings.KeepRecordings.class) == null;
	}
}
