package dev.skysurveyor.recorder;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

final class RecordingWriter implements AutoCloseable {
	private static final Gson GSON = new Gson();
	// a crash loses at most this much
	private static final long FLUSH_MILLIS = 1000;

	private final Path file;
	private final BufferedWriter writer;
	private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
		Thread thread = new Thread(runnable, "Surveyor Recorder");
		thread.setDaemon(true);
		return thread;
	});
	private volatile long written;

	RecordingWriter(Path file) throws IOException {
		Files.createDirectories(file.getParent());
		this.file = file;
		// sync flush, a cut off file still opens up to the last flush
		this.writer = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(file), 1 << 16, true),
				StandardCharsets.UTF_8));
		executor.scheduleWithFixedDelay(this::flush, FLUSH_MILLIS, FLUSH_MILLIS, TimeUnit.MILLISECONDS);
	}

	Path file() {
		return file;
	}

	// uncompressed, recorder thread writes it
	long written() {
		return written;
	}

	void write(JsonObject event) {
		write(GSON.toJson(event));
	}

	void write(String line) {
		executor.execute(() -> {
			try {
				writer.write(line);
				writer.newLine();
				written += line.getBytes(StandardCharsets.UTF_8).length + 1;
			} catch (IOException e) {
				ShaftRecorder.LOGGER.error("Failed to write recording line", e);
			}
		});
	}

	private void flush() {
		try {
			writer.flush();
		} catch (IOException e) {
			ShaftRecorder.LOGGER.error("Failed to flush recording", e);
		}
	}

	@Override
	public void close() {
		executor.execute(() -> {
			try {
				writer.close();
			} catch (IOException e) {
				ShaftRecorder.LOGGER.error("Failed to close recording", e);
			}
		});
		executor.shutdown();
		try {
			executor.awaitTermination(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
