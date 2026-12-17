package dev.skysurveyor.util;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

public final class RemoteText {
	private RemoteText() {
	}

	public static String get(URI uri, String version, int maxBytes) throws IOException, InterruptedException {
		try (Net net = new Net(version)) {
			return new String(net.get(uri, maxBytes), StandardCharsets.UTF_8);
		}
	}
}
