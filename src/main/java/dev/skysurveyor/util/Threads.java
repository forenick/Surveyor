package dev.skysurveyor.util;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

public final class Threads {
	private Threads() {
	}

	public static ThreadFactory daemon(String name) {
		return task -> {
			Thread thread = new Thread(task, name);
			thread.setDaemon(true);
			return thread;
		};
	}

	public static ExecutorService single(String name) {
		return Executors.newSingleThreadExecutor(daemon(name));
	}
}
