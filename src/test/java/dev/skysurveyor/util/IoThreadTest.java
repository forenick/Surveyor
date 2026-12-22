package dev.skysurveyor.util;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
		io.close(20);
		assertEquals(List.of("stopped", "first", "last"), ran);
		io.execute(() -> ran.add("late"));
		assertEquals(3, ran.size());
	}
}
