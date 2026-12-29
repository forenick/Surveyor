package dev.skysurveyor.journal;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Predicate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.SafeWrite;

public class JsonLinesFile<T> {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private final Path file;
	private final Class<T> type;
	private final Predicate<T> complete;
	private final Gson gson = new GsonBuilder().disableHtmlEscaping().create();
	private final Executor io;
	private volatile boolean failed;
	private volatile int skipped; // unreadable lines, they stay in the file
	private final Deque<String> waiting = new ArrayDeque<>(); // only touched on the io thread
	private volatile int unwritten;

	public JsonLinesFile(Path file, Class<T> type, Predicate<T> complete, Executor io) {
		this.file = file;
		this.type = type;
		this.complete = complete;
		this.io = io;
	}

	public Path path() {
		return file;
	}

	public boolean failed() {
		return failed;
	}

	public int skipped() {
		return skipped;
	}

	public boolean allRead() {
		return !failed && skipped == 0;
	}

	// a throw would end the future and nobody would hand in the lines that were read, so catch everything
	public CompletableFuture<List<T>> load() {
		return CompletableFuture.supplyAsync(() -> {
			List<T> entries = new ArrayList<>();
			try {
				read(entries);
			} catch (Throwable e) {
				failed = true;
				LOGGER.error("Could not read all of {}, keeping {} entries read before it", file, entries.size(), e);
			}
			return entries;
		}, io);
	}

	public void append(T entry) {
		String line = gson.toJson(entry) + "\n";
		io.execute(() -> {
			waiting.add(line);
			writeWaiting();
		});
	}

	// for the quit: one more try for lines that could not be written
	public void retry() {
		io.execute(this::writeWaiting);
	}

	private void writeWaiting() {
		try {
			while (!waiting.isEmpty()) {
				String line = waiting.getFirst();
				SafeWrite.append(file, endsMidLine(file) ? "\n" + line : line);
				waiting.removeFirst();
			}
		} catch (IOException e) {
			LOGGER.error("Could not write to {}, {} lines wait for the next try", file, waiting.size(), e);
		}
		unwritten = waiting.size();
	}

	public int unwritten() {
		return unwritten;
	}

	List<T> read() throws IOException {
		List<T> entries = new ArrayList<>();
		read(entries);
		return entries;
	}

	private void read(List<T> entries) throws IOException {
		if (!Files.exists(file)) return;
		// Files.newBufferedReader throws on one bad character, this replaces it and reads on
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8))) {
			String line;
			int number = 0;
			while ((line = reader.readLine()) != null) {
				number++;
				if (line.isBlank()) continue;
				try {
					T entry = gson.fromJson(line, type);
					if (entry == null) {
						skipped++;
						LOGGER.warn("Skipping empty line {} of {}", number, file);
					} else if (!complete.test(entry)) {
						skipped++;
						LOGGER.warn("Skipping line {} of {}: fields missing", number, file);
					} else {
						entries.add(entry);
					}
				} catch (RuntimeException e) {
					skipped++;
					LOGGER.warn("Skipping unreadable line {} of {}: {}", number, file, e.toString());
				}
			}
		}
	}

	public static boolean endsMidLine(Path file) {
		if (!Files.exists(file)) return false;
		try (SeekableByteChannel channel = Files.newByteChannel(file, StandardOpenOption.READ)) {
			long size = channel.size();
			if (size == 0) return false;
			ByteBuffer last = ByteBuffer.allocate(1);
			channel.position(size - 1);
			return channel.read(last) != 1 || last.get(0) != '\n';
		} catch (IOException e) {
			return true;
		}
	}
}
