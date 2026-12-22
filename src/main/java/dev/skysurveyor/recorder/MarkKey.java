package dev.skysurveyor.recorder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

// Options.save drops the line of a key that is not registered, so a bound key always has to be
public final class MarkKey {
	// options.txt saves the key under this name, never rename it
	public static final String NAME = "key.skysurveyor.mark";
	private static final String OPTION = "key_" + NAME + ":";
	private static final String UNBOUND = "key.keyboard.unknown";

	private MarkKey() {
	}

	public static boolean inControls(Path gameDir, Path dataFolder) {
		try {
			Path options = gameDir.resolve("options.txt");
			if (Files.isRegularFile(options) && bound(Files.readAllLines(options, StandardCharsets.UTF_8))) return true;
			Path config = dataFolder.resolve("config.json");
			return !Files.isRegularFile(config) || records(Files.readString(config, StandardCharsets.UTF_8));
		} catch (IOException | RuntimeException e) {
			return true;
		}
	}

	static boolean bound(List<String> options) {
		for (String line : options) {
			if (line.startsWith(OPTION)) return !line.substring(OPTION.length()).trim().equals(UNBOUND);
		}
		return false;
	}

	static boolean records(String config) {
		JsonElement json = JsonParser.parseString(config);
		if (!json.isJsonObject()) return true;
		JsonElement dev = json.getAsJsonObject().get("dev");
		if (dev == null || !dev.isJsonObject()) return true;
		JsonObject section = dev.getAsJsonObject();
		JsonElement auto = section.get("autoRecord");
		return auto == null || !auto.isJsonPrimitive() || !auto.getAsString().equals("off");
	}
}
