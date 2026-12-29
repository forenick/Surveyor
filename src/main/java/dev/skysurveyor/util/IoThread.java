package dev.skysurveyor.util;

import java.util.List;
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

	public void close() {
		close(5000);
	}

	// a hanging download can sit in front of the last saves: stop it, then run what was still waiting
	void close(long millis) {
		thread.shutdown();
		try {
			if (thread.awaitTermination(millis, TimeUnit.MILLISECONDS)) return;
			List<Runnable> waiting = thread.shutdownNow();
			thread.awaitTermination(1, TimeUnit.SECONDS);
			// not on this thread: it's the game's, and one of these can hang too
			Thread rest = Threads.daemon("Surveyor IO at quit").newThread(() -> {
				for (Runnable task : waiting) Guard.run("io at quit", task);
			});
			rest.start();
			rest.join(millis);
		} catch (InterruptedException e) {
			thread.shutdownNow();
			Thread.currentThread().interrupt();
		}
	}
}
