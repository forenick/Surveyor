package dev.skysurveyor.hud;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.util.SafeWrite;

public final class HudFile {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
	static final String BAD = ".bad";
	static final String OLD = ".old";

	private final Path file;
	// has to be a single thread, so the load is done before the first save and saves stay in order
	private final Executor io;
	private final Supplier<LocalDateTime> clock;
	private final Function<String, HudLayout> parse;
	private boolean loaded;
	// the layout in the file isn't the one on screen, so the first save has to back it up
	private boolean unused = true;
	private String backupSuffix;

	public HudFile(Path file, Executor io) {
		this(file, io, LocalDateTime::now, HudLayout::fromJson);
	}

	HudFile(Path file, Executor io, Supplier<LocalDateTime> clock, Function<String, HudLayout> parse) {
		this.file = file;
		this.io = io;
		this.clock = clock;
		this.parse = parse;
	}

	public Path path() {
		return file;
	}

	public CompletableFuture<HudLayout> load() {
		return CompletableFuture.supplyAsync(this::read, io);
	}

	public void loaded(boolean used) {
		loaded = true;
		if (used) unused = false;
	}

	// false = still loading: this is only the default layout and would overwrite the player's file
	public boolean save(String json, BooleanSupplier unchanged) {
		if (!loaded && unchanged.getAsBoolean()) return false;
		boolean keep = unused;
		unused = false;
		Runnable write = () -> {
			if (keep && backupSuffix == null) backupSuffix = OLD;
			try {
				write(json);
			} catch (IOException | RuntimeException e) {
				LOGGER.error("Could not save the HUD to {}", file, e);
			}
		};
		try {
			io.execute(write);
		} catch (RejectedExecutionException e) {
			// the game is closing and the io thread is already gone
			write.run();
		}
		return true;
	}

	// catches Throwable because a broken file can overflow the stack while it is parsed
	HudLayout read() {
		String json;
		try {
			if (Files.notExists(file)) return null;
			json = Files.readString(file, StandardCharsets.UTF_8);
		} catch (Throwable e) {
			// may just be locked, so leave it there and back it up before the first save
			backupSuffix = BAD;
			LOGGER.warn("Could not read {}, using the default HUD", file, e);
			return null;
		}
		try {
			HudLayout layout = parse.apply(json);
			if (!layout.toJson().equals(json)) backupSuffix = OLD;
			if (layout.cutParts() > 0) {
				LOGGER.warn("Cut {} too long parts of {}, the first save keeps the original as a backup", layout.cutParts(), file);
			}
			return layout;
		} catch (Throwable e) {
			// out of the way, or the next save would wipe a hand edit over one typo
			try {
				Path backup = Files.move(file, backupPath(BAD));
				LOGGER.warn("Could not read {}, moved it to {} and using the default HUD", file, backup, e);
			} catch (IOException | RuntimeException moveFailed) {
				backupSuffix = BAD;
				LOGGER.warn("Could not read {} or move it away, using the default HUD", file, e);
			}
			return null;
		}
	}

	void write(String json) throws IOException {
		if (backupSuffix != null && !Files.notExists(file)) {
			Files.copy(file, backupPath(backupSuffix));
			backupSuffix = null;
		}
		SafeWrite.write(file, json);
	}

	// the time only goes down to seconds, so a second backup within one gets a number
	private Path backupPath(String suffix) {
		String name = file.getFileName() + "." + clock.get().format(BACKUP_TIME);
		Path path = file.resolveSibling(name + suffix);
		for (int n = 2; Files.exists(path); n++) path = file.resolveSibling(name + "-" + n + suffix);
		return path;
	}
}
