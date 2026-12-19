package dev.skysurveyor.debug;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import dev.skysurveyor.util.Guard;

public final class ErrorNotice {
	private final AtomicBoolean seen = new AtomicBoolean();
	private final AtomicReference<String> pending = new AtomicReference<>();

	public void onFailure(Guard.Failure failure) {
		if (seen.compareAndSet(false, true)) pending.set(failure.what());
	}

	public String take() {
		String what = pending.getAndSet(null);
		return what == null ? null : text(what);
	}

	private static String text(String what) {
		return "§b[Surveyor] §7Something went wrong (" + what + "). Your journal is safe. §f/sv report §7makes a report you can send.";
	}
}
