package dev.skysurveyor.debug;

import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.LongFunction;

import net.minecraft.client.gui.screens.Screen;

import dev.skysurveyor.detection.EventText;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.recorder.ShaftRecorder;
import dev.skysurveyor.screen.ModScreen;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.util.Guard;

public final class LiveEventLog {
	private final EventLog log;
	private final LongFunction<Journal.Session> activeSession;
	private final ShaftRecorder recorder;
	private final ChatWatch chat = ChatWatch.defaults(TextPatterns.defaults());
	private Screen lastScreen;
	private Long session;

	public LiveEventLog(EventLog log, LongFunction<Journal.Session> activeSession, ShaftRecorder recorder) {
		this.log = log;
		this.activeSession = activeSession;
		this.recorder = recorder;
	}

	// the file is read before the first new line goes in, both on the one io thread
	public void start(Path folder, Executor io, String version, long started) {
		EventFile events = new EventFile(folder);
		io.execute(() -> log.load(events.load(EventLog.SIZE), started));
		log.onAdd(line -> io.execute(() -> events.append(line)));
		log.add(started, EventLog.Kind.START, "Surveyor " + version + " started");
	}

	public void onTick() {
		long now = System.currentTimeMillis();
		Journal.Session running = activeSession.apply(now);
		Long id = running == null ? null : running.id();
		if (Objects.equals(id, session)) return;
		if (session != null) log.add(now, EventLog.Kind.SESSION, "session ended");
		if (id != null) log.add(now, EventLog.Kind.SESSION, "session " + id + " running");
		session = id;
	}

	public void onScreen(Screen screen) {
		if (!(screen instanceof ModScreen) || screen == lastScreen) return;
		lastScreen = screen;
		add(EventLog.Kind.SCREEN, "opened " + screen.getTitle().getString());
	}

	public void onSettings(Settings before, Settings after) {
		if (before.equals(after)) return;
		long now = System.currentTimeMillis();
		for (String change : DebugInfo.changes(LiveSettings.toJson(before), LiveSettings.toJson(after))) {
			if (change.startsWith("skills.")) continue;
			log.add(now, EventLog.Kind.SETTING, change);
		}
	}

	public void onEvent(ShaftEvent event) {
		if (EventLog.keeps(event)) add(EventLog.Kind.EVENT, EventText.of(event));
	}

	public void onChat(String legacy) {
		String unmatched = chat.unmatched(legacy);
		if (unmatched == null) return;
		add(EventLog.Kind.UNMATCHED, unmatched);
		if (recorder.isRecording()) recorder.onUnmatched(unmatched);
	}

	public void onWorldChange() {
		add(EventLog.Kind.WORLD, "world change");
	}

	public void onMark(long at, String note) {
		log.add(at, EventLog.Kind.MARK, note);
	}

	public void onPriceStatus(String text) {
		add(EventLog.Kind.PRICES, text);
	}

	public void onSoundBroken(String file, String why) {
		add(EventLog.Kind.ERROR, "Alert sound " + file + " didn't play: " + why);
	}

	// only the class: the message can hold the chat line it failed on, and this goes to disk
	public void onFailure(Guard.Failure failure) {
		add(EventLog.Kind.ERROR, failure.what() + ": " + DebugInfo.errorClass(failure.error()) + " at " + failure.frame());
	}

	private void add(EventLog.Kind kind, String text) {
		log.add(System.currentTimeMillis(), kind, text);
	}
}
