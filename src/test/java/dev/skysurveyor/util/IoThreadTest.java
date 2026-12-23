package dev.skysurveyor.util;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class IoThreadTest {
	@Test
	void closeRunsTheSavesBehindAHangingTask() {
		IoThread io = new IoThread("io test");
		List<String> ran = new CopyOnWriteArrayList<>();
		io.execute(() -> {
			try {
				new CountDownLatch(1).await();
			} catch (InterruptedException e) {
				ran.add("stopped");
			}
		});
		io.execute(() -> ran.add("first"));
		io.execute(() -> {
			throw new IllegalStateException("broken save");
		});
		io.execute(() -> ran.add("last"));
		io.close(500);
		assertEquals(List.of("stopped", "first", "last"), ran);
		io.execute(() -> ran.add("late"));
		assertEquals(3, ran.size());
	}

	@Test
	void closeGivesUpWhenAWaitingTaskHangsToo() {
		IoThread io = new IoThread("io test");
		CountDownLatch never = new CountDownLatch(1);
		for (int i = 0; i < 2; i++) {
			io.execute(() -> {
				try {
					never.await();
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}
		assertTimeoutPreemptively(Duration.ofSeconds(10), () -> io.close(50));
	}
}
