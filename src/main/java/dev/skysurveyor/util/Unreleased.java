package dev.skysurveyor.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

// what isn't out yet: off, unless -Dskysurveyor.<name>=true or the jar was built with -Pon=<name>,<name>
public final class Unreleased {
	private static final Set<String> IN_JAR = inJar();

	private Unreleased() {
	}

	public static boolean isOn(String name) {
		return IN_JAR.contains(name) || Boolean.getBoolean("skysurveyor." + name);
	}

	private static Set<String> inJar() {
		try (InputStream in = Unreleased.class.getResourceAsStream("/skysurveyor-on.txt")) {
			return in == null ? Set.of() : Set.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).split(","));
		} catch (IOException e) {
			return Set.of();
		}
	}
}
