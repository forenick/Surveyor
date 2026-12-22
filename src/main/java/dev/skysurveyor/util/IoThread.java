package dev.skysurveyor.util;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

public final class IoThread implements Executor {
	private final ExecutorService thread;

	public IoThread(String name) {
		thread = Threads.single(name);
	}

	@Override
	public void execute(Runnable task) {
		try {
			thread.execute(task);
		} catch (RejectedExecutionException e) {
			// closed, game is quitting
		}
	}

	// not shutdownNow, queued saves must run
	public void close() {
		thread.shutdown();
		try {
			if (!thread.awaitTermination(5, TimeUnit.SECONDS)) thread.shutdownNow();
		} catch (InterruptedException e) {
			thread.shutdownNow();
			Thread.currentThread().interrupt();
		}
	}
}
