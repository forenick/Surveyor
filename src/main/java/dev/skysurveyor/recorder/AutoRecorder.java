package dev.skysurveyor.recorder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import java.util.function.LongFunction;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.settings.DevSettings;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;

public final class AutoRecorder {
	private static final int CHECK_TICKS = 20;

	private final ShaftRecorder recorder;
	private final LiveSettings settings;
	private final LongFunction<Journal.Session> activeSession;
	private final BooleanSupplier inMines;
	private final BooleanSupplier inPlace;
	private final AutoRecordRule rule = new AutoRecordRule();
	private int tick;

	public AutoRecorder(ShaftRecorder recorder, LiveSettings settings, LongFunction<Journal.Session> activeSession, BooleanSupplier inMines,
			BooleanSupplier inPlace) {
		this.recorder = recorder;
		this.settings = settings;
		this.activeSession = activeSession;
		this.inMines = inMines;
		this.inPlace = inPlace;
	}

	public void onBlockHit() {
		// in the mines the journal session is the run. counting here too would keep a log going after /sv session end
		if (!inMines.getAsBoolean() && inPlace.getAsBoolean()) rule.mined(System.currentTimeMillis(), gap());
	}

	public void onTick(Minecraft client) {
		if (++tick % CHECK_TICKS == 0) check(client);
	}

	public void onSettings(Settings before, Settings after) {
		if (before.dev().isFullLog() != after.dev().isFullLog()) check(Minecraft.getInstance());
	}

	private void check(Minecraft client) {
		Long failed = recorder.takeFailedAuto();
		if (failed != null) rule.stoppedByHand(failed);
		DevSettings dev = settings.get().dev();
		boolean on = dev.autoRecord() == DevSettings.AutoRecord.MINING_AREAS;
		Long id = session(System.currentTimeMillis());
		boolean inArea = inMines.getAsBoolean() || inPlace.getAsBoolean();
		switch (rule.next(on, recorder.isRecording(), recorder.autoSession(), id, inArea, recorder.isSlim() == dev.isFullLog())) {
			case START -> start(client, id);
			case STOP -> stop(client);
			case ROTATE -> {
				stop(client);
				start(client, id);
			}
			case NONE -> {
			}
		}
	}

	private void start(Minecraft client, Long session) {
		recorder.start(client, session, false);
		chat(client, "§7[Surveyor] " + recorder.logName() + " started.");
	}

	private void stop(Minecraft client) {
		Path file = recorder.stop();
		if (file != null) chat(client, "§7[Surveyor] " + recorder.logName() + " saved: " + file.getFileName());
	}

	public void stoppedByHand() {
		rule.stoppedByHand(session(System.currentTimeMillis()));
	}

	private Long session(long now) {
		Journal.Session session = activeSession.apply(now);
		return rule.session(session == null ? null : session.id(), now, gap());
	}

	private long gap() {
		return settings.get().journal().tracking().sessionGapMillis();
	}

	public void deleteOld(Path folder) {
		// an unread config says 7 days, that would delete logs the player keeps forever
		if (!settings.readCleanly()) {
			ShaftRecorder.LOGGER.warn("config.json not read cleanly, old auto recordings kept");
			return;
		}
		int days = settings.get().dev().keepRecordings().days();
		try {
			for (Path file : RecordingFiles.expired(folder, days, System.currentTimeMillis())) {
				Files.deleteIfExists(file);
				ShaftRecorder.LOGGER.info("Deleted old auto recording {}", file.getFileName());
			}
			for (Path file : RecordingFiles.overCap(folder, days < 0 ? -1 : DevSettings.MAX_AUTO_BYTES)) {
				Files.deleteIfExists(file);
				ShaftRecorder.LOGGER.info("Deleted auto recording {}, over {} MB", file.getFileName(), DevSettings.MAX_AUTO_BYTES / (1024 * 1024));
			}
		} catch (IOException | RuntimeException e) {
			ShaftRecorder.LOGGER.warn("Could not delete old auto recordings: {}", e.toString());
		}
	}

	private static void chat(Minecraft client, String text) {
		client.gui.hud.getChat().addClientSystemMessage(Component.literal(text));
	}
}
