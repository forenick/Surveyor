package dev.skysurveyor.debug;

import java.util.List;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.hud.LiveHud;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.recorder.ShaftRecorder;
import dev.skysurveyor.screen.ScreenParts;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.util.Guard;

public final class DebugOverlay {
	private static final int REFRESH_TICKS = 4;
	private static final int PADDING = 3;
	private static final int MAX_WIDTH = 260;
	private static final int BACKGROUND = 0xA0000000;

	private final EventLog log;
	private final LiveSettings settings;
	private final LiveTracker tracker;
	private final JournalRun journal;
	private final LiveMoney money;
	private final LiveHud hud;
	private final ShaftRecorder recorder;
	private final String version;
	private List<String> lines = List.of();
	private int tick;

	public DebugOverlay(EventLog log, LiveSettings settings, LiveTracker tracker, JournalRun journal, LiveMoney money, LiveHud hud,
			ShaftRecorder recorder, String version) {
		this.log = log;
		this.settings = settings;
		this.tracker = tracker;
		this.journal = journal;
		this.money = money;
		this.hud = hud;
		this.recorder = recorder;
		this.version = version;
	}

	public void onTick(Minecraft client) {
		if (!settings.get().dev().isDebugOverlay()) {
			lines = List.of();
			return;
		}
		if (++tick % REFRESH_TICKS != 0 && !lines.isEmpty()) return;
		long now = System.currentTimeMillis();
		Shaft shaft = tracker.currentShaft();
		String shaftText = shaft == null ? null : shaft.id() == null ? "unknown type" : shaft.id().id();
		Journal.Session session = journal.activeSession(now);
		EventLog.Line last = log.last(EventLog.Kind.EVENT);
		PriceBook book = money.book();
		lines = DebugLines.of(new DebugLines.Values(version == null ? "dev" : version, tracker.inMiningArea(), shaftText,
				session == null ? null : session.id(), session == null ? null : session.shafts(),
				session == null ? null : now - journal.lastActivity(), journal.spawnTimerMillis(now),
				last == null ? null : last.text(), last == null ? null : now - last.at(), log.unmatched(), Guard.errorCount(),
				book.bazaarAt() <= 0 ? null : now - book.bazaarAt(), book.binsAt() <= 0 ? null : now - book.binsAt(), hud.ping(now),
				hud.tps(now), LiveDebug.recording(recorder)));
	}

	public void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (lines.isEmpty() || client.gui.hud.isHidden()) return;
		Font font = client.font;
		int max = Math.min(MAX_WIDTH, graphics.guiWidth() - 2 * PADDING - 4);
		int width = 0;
		for (String line : lines) width = Math.max(width, Math.min(max, font.width(line)));
		int height = lines.size() * (font.lineHeight + 1) - 1;
		graphics.fill(2, 2, 2 + width + 2 * PADDING, 2 + height + 2 * PADDING, BACKGROUND);
		int y = 2 + PADDING;
		for (String line : lines) {
			graphics.text(font, ScreenParts.clip(font, line, max), 2 + PADDING, y, 0xFFFFFFFF, true);
			y += font.lineHeight + 1;
		}
	}
}
