package dev.skysurveyor.skills;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executor;

import net.minecraft.client.Minecraft;

import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.AlertTitle;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JsonLinesFile;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.sound.AlertSound;

public final class LiveSkills {
	private final LiveSettings settings;
	private final AlertTitle title;
	private final MiningXp xp;
	private final PowderMeter powder;
	private volatile JsonLinesFile<XpGain> file;
	private volatile JsonLinesFile<PowderGain> powderFile;

	public LiveSkills(LiveSettings settings, AlertTitle title) {
		this.settings = settings;
		this.title = title;
		this.xp = new MiningXp(TextPatterns.defaults(), line -> append(file, line), this::levelUp);
		this.powder = new PowderMeter(TextPatterns.defaults(), line -> append(powderFile, line));
	}

	public void start(Path folder, Executor io) {
		JsonLinesFile<XpGain> lines = new JsonLinesFile<>(folder.resolve(XpGain.FILE), XpGain.class, XpGain::complete, io);
		file = lines;
		lines.load().thenAccept(xp::loaded);
		JsonLinesFile<PowderGain> powderLines = new JsonLinesFile<>(folder.resolve(PowderGain.FILE), PowderGain.class, PowderGain::complete, io);
		powderFile = powderLines;
		powderLines.load().thenAccept(powder::loaded);
	}

	private static <T> void append(JsonLinesFile<T> file, T line) {
		if (file != null) file.append(line);
	}

	public int unwrittenLines() {
		return file == null || powderFile == null ? 0 : file.unwritten() + powderFile.unwritten();
	}

	public void close() {
		if (file != null) file.retry();
		if (powderFile != null) powderFile.retry();
	}

	public void onActionBar(String legacy, long now, Long session, Long shaft) {
		xp.onActionBar(legacy, now, session, shaft);
	}

	public void onTab(List<String> tab, long now, Long session, Shaft shaft) {
		if (shaft == null) powder.onTab(tab, now, session, null, 0);
		else powder.onTab(tab, now, session, shaft.enteredAt(), JournalStats.powder(shaft.loots(), shaft.exitPowder()));
	}

	public void onShaftSaved(JournalEntry entry) {
		long now = System.currentTimeMillis();
		xp.onShaftSaved(entry.enteredAt(), entry.sessionId(), now);
		powder.onShaftSaved(entry.enteredAt(), JournalStats.powder(entry), now);
	}

	// after the journal: it saves the shaft first, else the shaft's XP is written as mined outside
	public void onWorldChange() {
		long now = System.currentTimeMillis();
		xp.onWorldChange(now);
		powder.onWorldChange(now);
		saveTotal();
	}

	public void onTick() {
		long now = System.currentTimeMillis();
		xp.onTick(now);
		powder.onTick(now);
	}

	private void levelUp(int level) {
		saveTotal();
		if (!settings.get().mining().isLevelUpAlert()) return;
		show(level, System.currentTimeMillis());
		title.sound(Minecraft.getInstance(), AlertSound.LEVEL_UP);
	}

	public void show(int level, long now) {
		title.show(AlertText.LEVEL_UP, title.titles().text(AlertText.LEVEL_UP, Integer.toString(level)), now);
	}

	private void saveTotal() {
		Long total = xp.total();
		if (total == null || total.equals(settings.get().skills().miningTotal())) return;
		settings.change(s -> s.withSkills(s.skills().withMiningTotal(total)));
	}

	public Long session(long id) {
		return xp.session(id);
	}

	public long allTime() {
		return xp.allTime();
	}

	public long since(long at) {
		return xp.since(at);
	}

	// without what the journal has from chat
	public Powder powderSince(long at) {
		return powder.since(at);
	}

	public Powder sessionPowder(long id) {
		return powder.session(id);
	}

	public Long shaft(long enteredAt) {
		return xp.shaft(enteredAt);
	}

	public SkillLevels.Level level() {
		SkillLevels.Level live = xp.level();
		if (live != null) return live;
		Long saved = settings.get().skills().total();
		return saved == null ? null : SkillLevels.of(saved);
	}
}
