package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import static dev.skysurveyor.gametest.ShotKit.*;

// a group that fails doesn't stop the ones after it, the run fails at the end with all of them
final class Groups {
	private static final List<String> FAILED = new ArrayList<>();
	private static Throwable first;

	private Groups() {
	}

	static void run(ClientGameTestContext context, String group, int scale, Runnable shots) {
		if (!wants(group)) return;
		try {
			shots.run();
		} catch (AssertionError | RuntimeException e) {
			FAILED.add(group);
			if (first == null) first = e;
			System.out.println("[shots] FAILED " + group + ": " + e);
			try {
				context.takeScreenshot("failed-" + FAILED.size() + "-" + group);
				context.setScreen(() -> null);
				context.getInput().resizeWindow(1920, 1080);
				setScale(context, scale);
				parkCursor(context);
				context.waitTicks(5);
			} catch (AssertionError | RuntimeException gone) {
				// the client itself is down, nothing after this can run
				e.addSuppressed(gone);
				throw e;
			}
		}
	}

	static void end() {
		if (first != null) throw new AssertionError("Failed: " + String.join(", ", FAILED) + ". The first one: " + first.getMessage(), first);
	}
}
