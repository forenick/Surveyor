package dev.skysurveyor.sound;

import java.util.Locale;

public sealed interface SoundPick {
	String NONE = "none";
	String FILE = "file:";

	record Silent() implements SoundPick {
	}

	record BuiltIn(BuiltInSound sound) implements SoundPick {
	}

	record OwnFile(String name) implements SoundPick {
	}

	// null = a sound this version doesn't know: the alert plays its default and the saved pick stays
	static SoundPick parse(String saved) {
		if (saved == null) return null;
		if (saved.equals(NONE)) return new Silent();
		if (saved.startsWith(FILE)) {
			String name = saved.substring(FILE.length());
			return fileName(name) ? new OwnFile(name) : null;
		}
		BuiltInSound sound = BuiltInSound.of(saved);
		return sound == null ? null : new BuiltIn(sound);
	}

	static String save(SoundPick pick) {
		return switch (pick) {
			case Silent s -> NONE;
			case BuiltIn b -> b.sound().id();
			case OwnFile f -> FILE + f.name();
		};
	}

	static String label(SoundPick pick) {
		return switch (pick) {
			case Silent s -> "None";
			case BuiltIn b -> b.sound().label();
			case OwnFile f -> f.name();
		};
	}

	static boolean fileName(String name) {
		if (name == null || name.isEmpty() || name.length() > 100 || name.startsWith(".")) return false;
		if (!name.toLowerCase(Locale.ROOT).endsWith(".ogg") || name.length() == 4) return false;
		for (int i = 0; i < name.length(); i++) {
			char c = name.charAt(i);
			if (c < 32 || c == '/' || c == '\\' || c == ':' || c == 127) return false;
		}
		return true;
	}
}
