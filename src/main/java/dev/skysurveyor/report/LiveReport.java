package dev.skysurveyor.report;

import java.io.IOException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import dev.skysurveyor.ability.AbilityTimer;
import dev.skysurveyor.calc.FiestaText;
import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.debug.Checks;
import dev.skysurveyor.debug.CrashPickup;
import dev.skysurveyor.debug.DebugInfo;
import dev.skysurveyor.debug.EventLog;
import dev.skysurveyor.debug.LiveChecks;
import dev.skysurveyor.debug.LiveDebug;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.effects.LiveEffects;
import dev.skysurveyor.hud.LiveHud;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.recorder.NameMask;
import dev.skysurveyor.recorder.RecordingFiles;
import dev.skysurveyor.recorder.ShaftRecorder;
import dev.skysurveyor.report.ReportText.Part;
import dev.skysurveyor.report.ReportText.Section;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;

public final class LiveReport {
	private static final DateTimeFormatter MADE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm '(UTC'xxx')'");
	private static final DateTimeFormatter STARTED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	private static final String ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	private static final SecureRandom RANDOM = new SecureRandom();

	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
	private static final String CALCULATOR = "Calculator, as shown";
	private static final int EARLIER_ERRORS = 10;
	private static final int LAST_MARKS = 20;
	private static final int LAST_SETTINGS = 20;
	private static final int LAST_EVENTS = 40;
	private static final long NO_SESSION_LOGS = 2 * 60 * 60_000L;

	private final JournalRun journal;
	private final LiveSettings config;
	private final LiveMoney money;
	private final LiveGuide guide;
	private final ProgressionRows rows;
	private final Supplier<Goal> goal;
	private final Supplier<AbilityTimer.View> ability;
	private final LiveEffects effects;
	private final BooleanSupplier flaskRunning;
	private final LiveHud hud;
	private final LiveGear gear;
	private final LiveChecks liveChecks;
	private final EventLog log;
	private final ShaftRecorder recorder;
	private final Supplier<CrashPickup.Crash> lastCrash;
	private final Supplier<Map<String, Integer>> skippedLines;
	private final Supplier<List<String>> frames;
	private final String modId;

	public LiveReport(JournalRun journal, LiveSettings config, LiveMoney money, LiveGuide guide, ProgressionRows rows, Supplier<Goal> goal,
			Supplier<AbilityTimer.View> ability, LiveEffects effects, BooleanSupplier flaskRunning, LiveHud hud, LiveGear gear, LiveChecks liveChecks,
			EventLog log, ShaftRecorder recorder, Supplier<CrashPickup.Crash> lastCrash, Supplier<Map<String, Integer>> skippedLines,
			Supplier<List<String>> frames, String modId) {
		this.journal = journal;
		this.config = config;
		this.money = money;
		this.guide = guide;
		this.rows = rows;
		this.goal = goal;
		this.ability = ability;
		this.effects = effects;
		this.flaskRunning = flaskRunning;
		this.hud = hud;
		this.gear = gear;
		this.liveChecks = liveChecks;
		this.log = log;
		this.recorder = recorder;
		this.lastCrash = lastCrash;
		this.skippedLines = skippedLines;
		this.frames = frames;
		this.modId = modId;
	}

	public static String newId() {
		StringBuilder id = new StringBuilder();
		for (int i = 0; i < 4; i++) id.append(ID_CHARS.charAt(RANDOM.nextInt(ID_CHARS.length())));
		return id.toString();
	}

	public record SessionPick(long id, long start, int shafts, boolean running) {
	}

	public List<SessionPick> sessions(int max) {
		Journal.Session active = journal.activeSession(System.currentTimeMillis());
		List<SessionSummary> sessions = JournalStats.sessions(journal.entries());
		List<SessionPick> picks = new ArrayList<>();
		for (SessionSummary session : sessions.subList(0, Math.min(max, sessions.size()))) {
			picks.add(new SessionPick(session.id(), session.start(), session.shafts(), active != null && active.id() == session.id()));
		}
		return picks;
	}

	public record Gathered(String id, ReportOptions options, List<String> head, List<Section> sections, List<Part> parts, List<SessionSummary> others,
			Scrub scrub, Long from, Long to, Calc calc) {
	}

	public record Calc(GuideRun.Setup setup, JsonObject shown, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks) {
	}

	public record Built(Gathered gathered, ReportText.Report report, String text, ReportRecordings.Pick recordings) {
		public int bytes() {
			return ReportText.bytes(text);
		}

		public String view() {
			return report.parts().stream().filter(p -> p.name().equals("view")).map(Part::json).findFirst().orElse(null);
		}
	}

	public Gathered gather(Minecraft client, String id, ReportOptions options) {
		Scrub scrub = new Scrub(names(client));
		long now = System.currentTimeMillis();
		ZoneId zone = ZoneId.systemDefault();
		List<String> head = new ArrayList<>();
		head.add("Made: " + MADE.format(ZonedDateTime.now(zone)) + ", Surveyor " + LiveDebug.version(modId) + ", Minecraft "
				+ LiveDebug.version("minecraft"));
		head.add("About: " + (options.about() == null ? "not picked" : options.about().displayName()));
		String note = ReportOptions.cleanNote(options.note());
		head.add("Note: " + (note.isEmpty() ? "none" : note));
		List<Section> sections = new ArrayList<>();
		sections.add(new Section("Checks", Checks.lines(liveChecks.run())));
		List<Part> parts = new ArrayList<>();
		Settings settings = config.get();
		parts.add(new Part("config", scrub.json(ReportParts.GSON.toJson(LiveSettings.toJson(settings)))));

		List<JournalEntry> entries = journal.entries();
		List<MiningEntry> mining = journal.mining(0);
		List<BreakEntry> breaks = journal.breaks();
		List<SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks, settings.journal().tracking().breakMillis(),
				journal.sessionBook());
		Journal.Session active = journal.activeSession(now);
		SessionSummary session = options.wantsSession()
				? ReportParts.pick(sessions, options.session() != null ? options.session() : active == null ? null : active.id())
				: null;
		if (session == null) {
			head.add("Session: none");
		} else {
			boolean running = active != null && active.id() == session.id();
			head.add("Session: " + STARTED.format(java.time.Instant.ofEpochMilli(session.start()).atZone(zone)) + ", " + session.shafts()
					+ " shafts" + (running ? ", running" : options.session() != null ? ", picked" : ", the newest"));
			Excluded excluded = money.excluded();
			SessionView.Shown shown = SessionView.of(session, money.valuer(), excluded, money.spend(), zone);
			sections.add(new Section("Session, as shown", shown.session()));
			sections.add(new Section("Shafts, as shown", shown.shafts()));
			PriceBook book = money.book();
			parts.addAll(ReportParts.session(session, shown, new ReportParts.Prices(money::recording,
					book.bazaarAt(), book.binsAt(), book.isEmpty()), excluded, money.uses(session.id()), money.sales(session.id()), scrub));
		}
		sections.add(new Section("Marks", marks(session)));
		sections.add(new Section(CALCULATOR,
				CalcView.lines(guide.cachedNumbers(), guide.cachedGuide(), settings.calculator())));
		ProgressionView.Inputs progressionIn = progressionInputs();
		ProgressionList.Result progression = rows.state() == ProgressionRows.State.READY ? rows.result() : null;
		sections.add(new Section("Progression, as shown", ProgressionView.lines(rows.state().name(), progression, progressionIn,
				options.about() == ReportOptions.About.PROGRESSION, options.gear())));
		parts.add(new Part("progression", scrub.json(ReportParts.GSON.toJson(ProgressionView.part(progression, progressionIn, options.gear())))));
		sections.add(new Section("HUD, as shown", hud(client)));
		sections.add(ReportOptions.maybe(options.gear(), "Gear", options.gear() ? gear(client, zone) : List.of()));
		List<String> changed = DebugInfo.changedSettings(LiveSettings.toJson(settings), LiveSettings.toJson(Settings.DEFAULTS));
		sections.add(new Section("Settings not at default", changed.isEmpty() ? List.of("none") : changed));
		sections.add(new Section("Settings changed lately", tail(log.lines(EventLog.Kind.SETTING), LAST_SETTINGS, EventLog.Line::text, "none lately")));
		sections.add(new Section("Errors", errors()));
		CrashPickup.Crash crash = lastCrash.get();
		if (crash != null) sections.add(new Section("Crash last time", crash.lines()));
		sections.add(new Section("Last events", lastEvents()));
		sections.add(new Section("Game", game(client, now)));
		sections.add(new Section("Performance", frames.get()));
		sections.add(new Section("Versions", versions()));
		sections.add(ReportOptions.maybe(options.pc(), "PC", pc(client)));
		List<String> mods = LiveDebug.mods();
		sections.add(ReportOptions.maybe(options.mods(), "Other mods (" + mods.size() + ")", mods));
		List<String> overrides = TextPatterns.overrides();
		if (!overrides.isEmpty()) parts.add(new Part("patterns", scrub.line(String.join("\n", overrides))));
		List<SessionSummary> others = sessions.stream().filter(s -> session == null || s.id() != session.id()).toList();
		LiveGuide.Read read = guide.cachedRead();
		Calc calc = new Calc(guide.cachedSetup(), CalcView.data(guide.cachedNumbers(), guide.cachedGuide()),
				read == null ? entries : first(entries, read.entries()), read == null ? mining : first(mining, read.mining()),
				read == null ? breaks : first(breaks, read.breaks()));
		// all sections are scrubbed here at once. ranked names first, one section can hold a name another gives away
		sections.forEach(sec -> scrub.learn(sec.lines()));
		return new Gathered(id, options, scrub(scrub, head), sections.stream().map(sec -> scrub(scrub, sec)).toList(), parts, others, scrub, session == null ? null : session.start(),
				session == null ? null : session.end(), calc);
	}

	private ProgressionView.Inputs progressionInputs() {
		AbilityTimer.View view = ability.get();
		return new ProgressionView.Inputs(Upgrades.current().built(), view == null ? null : view.ability(), Set.copyOf(effects.runningWithCakes()),
				goal.get(), System.currentTimeMillis());
	}

	private static <T> List<T> first(List<T> list, int count) {
		return list.size() <= count ? list : list.subList(0, count);
	}

	private List<String> gear(Minecraft client, ZoneId zone) {
		return GearView.lines(gear.tool(client.player), LiveGear.armor(client.player), GameText.tabListLines(client), TextPatterns.defaults(), zone);
	}

	public Built build(Gathered gathered, Path folder) {
		List<Section> sections = new ArrayList<>(gathered.sections());
		List<String> files = new ArrayList<>(LiveDebug.files(folder));
		skippedLines.get().forEach((file, skipped) -> {
			if (skipped > 0) files.add(file + ": " + skipped + " lines couldn't be read");
		});
		ReportRecordings.Pick recordings = ReportRecordings.Pick.NONE;
		if (gathered.options().recording()) {
			long now = System.currentTimeMillis();
			long from = gathered.from() != null ? gathered.from() : now - NO_SESSION_LOGS;
			long to = gathered.to() != null ? gathered.to() : now;
			try {
				recordings = ReportRecordings.pick(DataFolder.logs(folder), from, to, ZoneId.systemDefault());
			} catch (IOException e) {
				recordings = ReportRecordings.Pick.NONE;
			}
		}
		int versions = sections.indexOf(sections.stream().filter(sec -> sec.title().equals("Versions")).findFirst().orElseThrow());
		sections.add(versions, scrub(gathered.scrub(), new Section("Files", files.isEmpty() ? List.of("none") : files)));
		sections.add(versions + 1, scrub(gathered.scrub(), ReportOptions.maybe(gathered.options().recording(), "Game logs", recordings.lines())));
		List<Part> parts = new ArrayList<>(gathered.parts());
		Calc in = gathered.calc();
		ReportParts.CalcSource source = new ReportParts.CalcSource(money::recording, money::recordingRules, money.book().isEmpty());
		Part calc = ReportParts.calc(in.setup(), in.shown(), in.entries(), in.mining(), in.breaks(), source, gathered.scrub());
		List<String> checks = ReportParts.checks(in.setup(), in.entries(), in.mining(), in.breaks(), source);
		sections.replaceAll(sec -> sec.title().equals(CALCULATOR) ? new Section(sec.title(), Stream.concat(sec.lines().stream(), checks.stream()).toList()) : sec);
		// a report that is too big drops parts from the end, so the calculator goes before the prices do
		if (calc != null) parts.add(Math.min(parts.size(), indexAfter(parts, "prices")), calc);
		String hud = read(folder.resolve("hud.json"));
		if (hud != null) parts.add(new Part("hud", gathered.scrub().json(hud)));
		ReportText.Report report = new ReportText.Report(gathered.id(), gathered.head(), sections, parts, List.of());
		report = ReportText.fit(ReportParts.withOthers(report, gathered.others(), gathered.scrub()), ReportText.MAX_BYTES);
		return new Built(gathered, report, ReportText.text(report), recordings);
	}

	private static int indexAfter(List<Part> parts, String name) {
		for (int i = 0; i < parts.size(); i++) {
			if (parts.get(i).name().equals(name)) return i + 1;
		}
		return parts.isEmpty() ? 0 : 1;
	}

	public Path zip(Built built, Path gameDir) throws IOException {
		String name = ReportZip.PREFIX + RecordingFiles.NAME_TIME.format(ZonedDateTime.now()) + "-" + built.gathered().id();
		ReportOptions options = built.gathered().options();
		CrashPickup.Crash last = lastCrash.get();
		boolean crash = last != null && options.mods() && options.pc();
		return ReportZip.write(DataFolder.in(gameDir), gameDir, name, built.text(), built.view(), built.gathered().scrub(), built.recordings().in(),
				crash ? last.file() : null, options.gear());
	}

	public static Path folder(Path gameDir) {
		return DataFolder.in(gameDir).resolve(ReportZip.FOLDER);
	}

	private static NameMask names(Minecraft client) {
		NameMask mask = NameMask.defaults();
		List<String> online = new ArrayList<>();
		if (client.getConnection() != null) {
			for (PlayerInfo info : client.getConnection().getOnlinePlayers()) online.add(info.getProfile().name());
		}
		mask.update(client.getUser().getName(), online);
		return mask;
	}

	private static List<String> scrub(Scrub scrub, List<String> lines) {
		return lines.stream().map(scrub::line).toList();
	}

	private static Section scrub(Scrub scrub, Section section) {
		return new Section(section.title(), scrub(scrub, section.lines()));
	}

	private static List<String> tail(List<EventLog.Line> lines, int n, Function<EventLog.Line, String> text, String none) {
		if (lines.isEmpty()) return List.of(none);
		return lines.subList(Math.max(0, lines.size() - n), lines.size()).stream().map(l -> when(l.at()) + "  " + text.apply(l)).toList();
	}

	private List<String> hud(Minecraft client) {
		List<String> lines = hud.shownText();
		if (lines.isEmpty()) lines = List.of(client.gui.hud.isHidden() ? "hidden (F1)" : "no box shown here");
		return lines;
	}

	private List<String> errors() {
		List<Guard.Failure> failures = Guard.failures();
		List<String> lines = new ArrayList<>();
		if (failures.isEmpty()) lines.add("none since start");
		for (Guard.Failure failure : failures) {
			// only the class, the message can hold the chat line it failed on
			lines.add(failure.what() + " (" + failure.count() + "x): " + DebugInfo.errorClass(failure.error()));
			if (failure.stack().isEmpty()) lines.add("    at " + failure.frame());
			for (String frame : failure.stack()) lines.add("    " + frame);
		}
		long started = log.startedAt();
		List<EventLog.Line> earlier = log.lines(EventLog.Kind.ERROR).stream().filter(l -> l.at() < started).toList();
		if (!earlier.isEmpty()) {
			lines.add("Earlier starts:");
			tail(earlier, EARLIER_ERRORS, l -> DebugInfo.errorLine(l.text()), "").forEach(line -> lines.add("  " + line));
		}
		return lines;
	}

	private List<String> marks(SessionSummary session) {
		List<EventLog.Line> marks = log.lines(EventLog.Kind.MARK);
		if (session != null) {
			long from = session.start() - 60_000L;
			long to = session.end() + ReportRecordings.AFTER;
			marks = marks.stream().filter(m -> m.at() >= from && m.at() <= to).toList();
		}
		return tail(marks, LAST_MARKS, EventLog.Line::text, "none");
	}

	private List<String> lastEvents() {
		List<EventLog.Line> events = log.lines().stream()
				.filter(l -> l.kind() != EventLog.Kind.MARK && l.kind() != EventLog.Kind.SETTING).toList();
		return tail(events, LAST_EVENTS, l -> l.kind().key() + "  " + (l.kind() == EventLog.Kind.ERROR ? DebugInfo.errorLine(l.text()) : l.text()), "none");
	}

	private static String when(long at) {
		return WHEN.format(java.time.Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()));
	}

	private List<String> game(Minecraft client, long now) {
		List<String> lines = new ArrayList<>();
		lines.add("Area: " + (hud.inShaft() ? "in a shaft" : hud.inMines() ? "mining area" : "elsewhere"));
		Long ping = hud.ping(now);
		Double tps = hud.tps(now);
		lines.add("Ping: " + (ping == null ? "-" : ping + " ms") + ", TPS: " + (tps == null ? "-" : Format.decimal(tps)));
		PriceBook book = money.book();
		lines.add("Prices: Bazaar " + age(book.bazaarAt(), now) + ", lowest BINs " + age(book.binsAt(), now)
				+ (money.refreshing() ? ", fetching now" : ""));
		lines.add("Mining Fiesta: " + FiestaText.debug(journal.fiesta(now),
				flaskRunning.getAsBoolean() ? effects.left().get(Consumable.FIESTA_FLASK) : null, now));
		lines.add("Language: " + client.options.languageCode);
		lines.add("Pattern overrides: " + TextPatterns.overrides().size());
		lines.add("Game log: " + LiveDebug.recording(recorder));
		lines.add("Window: " + client.getWindow().getWidth() + "x" + client.getWindow().getHeight() + ", GUI scale " + client.getWindow().getGuiScale());
		return lines;
	}

	private static String age(long at, long now) {
		return at <= 0 ? "never fetched" : Format.duration(now - at) + " old";
	}

	private List<String> versions() {
		List<String> lines = new ArrayList<>();
		for (String[] mod : new String[][] {{"Surveyor", modId}, {"Minecraft", "minecraft"}, {"Fabric Loader", "fabricloader"},
				{"Fabric API", "fabric-api"}, {"owo-lib", "owo"}}) {
			lines.add(mod[0] + ": " + LiveDebug.version(mod[1]));
		}
		return lines;
	}

	private static List<String> pc(Minecraft client) {
		List<String> lines = new ArrayList<>();
		lines.add("OS: " + System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
		lines.add("Java: " + System.getProperty("java.version") + ", " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB for the game");
		lines.add("GPU: " + Guard.get("report gpu", McCompat::gpuName, () -> "unknown"));
		List<String> packs = client.getResourcePackRepository().getSelectedIds().stream().filter(id -> id.startsWith("file/") || id.startsWith("server"))
				.map(TextPatterns::strip).map(String::strip).toList();
		lines.add("Resource packs: " + (packs.isEmpty() ? "none" : String.join(", ", packs)));
		return lines;
	}

	private static String read(Path file) {
		try {
			return ReportZip.read(file);
		} catch (IOException e) {
			return null;
		}
	}
}
