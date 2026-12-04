package dev.skysurveyor.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.FiestaText;
import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.debug.Checks;
import dev.skysurveyor.debug.CrashPickup;
import dev.skysurveyor.debug.DebugInfo;
import dev.skysurveyor.debug.EventLog;
import dev.skysurveyor.debug.LiveDebug;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.recorder.NameMask;
import dev.skysurveyor.report.ReportText.Part;
import dev.skysurveyor.report.ReportText.Section;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;

// the report screen reads through here. clipboard only on a click, nothing is sent anywhere
public final class LiveReport {
	public static final String COPIED = "Copied. Paste it in a Discord DM to @forenick or your GitHub issue.";
	private static final DateTimeFormatter MADE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm '(UTC'xxx')'");
	private static final DateTimeFormatter STARTED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	// no 0/O, 1/I
	private static final String ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	private static final SecureRandom RANDOM = new SecureRandom();

	private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
	// display choices
	private static final int EARLIER_ERRORS = 10;
	private static final int LAST_MARKS = 20;
	private static final int LAST_SETTINGS = 20;
	private static final int LAST_EVENTS = 40;

	private LiveReport() {
	}

	public static String newId() {
		StringBuilder id = new StringBuilder();
		for (int i = 0; i < 4; i++) id.append(ID_CHARS.charAt(RANDOM.nextInt(ID_CHARS.length())));
		return id.toString();
	}

	// for the session picker, newest 1st
	public record SessionPick(long id, long start, int shafts, boolean running) {
	}

	public static List<SessionPick> sessions(int max) {
		Journal.Session active = Surveyor.JOURNAL.activeSession(System.currentTimeMillis());
		List<SessionSummary> sessions = JournalStats.sessions(Surveyor.JOURNAL.entries());
		List<SessionPick> picks = new ArrayList<>();
		for (SessionSummary session : sessions.subList(0, Math.min(max, sessions.size()))) {
			picks.add(new SessionPick(session.id(), session.start(), session.shafts(), active != null && active.id() == session.id()));
		}
		return picks;
	}

	// everything read from the game + the mods live state, client thread
	// from + to = the picked session, null = none
	// others = the sessions besides the picked one, newest 1st. setup null = calculator not built
	public record Gathered(String id, ReportOptions options, List<String> head, List<Section> sections, List<Part> parts, List<SessionSummary> others,
			Scrub scrub, Long from, Long to, Calc calc) {
	}

	// what the calculator read + showed
	public record Calc(GuideRun.Setup setup, JsonObject shown, List<JournalEntry> entries, List<MiningEntry> mining, List<BreakEntry> breaks) {
	}

	// the text + what fit into it. io thread made it
	public record Built(Gathered gathered, ReportText.Report report, String text, ReportRecordings.Pick recordings) {
		public int bytes() {
			return ReportText.bytes(text);
		}

		// null = no session
		public String view() {
			return report.parts().stream().filter(p -> p.name().equals("view")).map(Part::json).findFirst().orElse(null);
		}
	}

	public static Gathered gather(Minecraft client, String id, ReportOptions options) {
		Scrub scrub = new Scrub(names(client));
		long now = System.currentTimeMillis();
		ZoneId zone = ZoneId.systemDefault();
		List<String> head = new ArrayList<>();
		head.add("Made: " + MADE.format(ZonedDateTime.now(zone)) + ", Surveyor " + LiveDebug.version(Surveyor.MOD_ID) + ", Minecraft "
				+ LiveDebug.version("minecraft"));
		head.add("About: " + (options.about() == null ? "not picked" : options.about().displayName()));
		String note = ReportOptions.cleanNote(options.note());
		head.add("Note: " + (note.isEmpty() ? "none" : scrub.line(note)));
		List<Section> sections = new ArrayList<>();
		sections.add(new Section("Checks", scrub(scrub, Checks.lines(Surveyor.CHECKS.run()))));
		List<Part> parts = new ArrayList<>();
		Settings settings = Surveyor.SETTINGS.get();
		parts.add(new Part("config", scrub.json(ReportParts.GSON.toJson(LiveSettings.toJson(settings)))));

		List<JournalEntry> entries = Surveyor.JOURNAL.entries();
		List<MiningEntry> mining = Surveyor.JOURNAL.mining(0);
		List<BreakEntry> breaks = Surveyor.JOURNAL.breaks();
		List<SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks);
		Journal.Session active = Surveyor.JOURNAL.activeSession(now);
		SessionSummary session = ReportParts.pick(sessions, options.session() != null ? options.session() : active == null ? null : active.id());
		if (session == null) {
			head.add("Session: none");
		} else {
			boolean running = active != null && active.id() == session.id();
			head.add("Session: " + STARTED.format(java.time.Instant.ofEpochMilli(session.start()).atZone(zone)) + ", " + session.shafts()
					+ " shafts" + (running ? ", running" : options.session() != null ? ", picked" : ", the newest"));
			SessionView.Shown shown = SessionView.of(session, Surveyor.MONEY::value, Surveyor.MONEY::value, zone);
			sections.add(new Section("Session, as shown", scrub(scrub, shown.session())));
			sections.add(new Section("Shafts, as shown", scrub(scrub, shown.shafts())));
			PriceBook book = Surveyor.MONEY.book();
			parts.addAll(ReportParts.session(session, shown, new ReportParts.Prices(prices -> names -> Surveyor.MONEY.recording(prices, names),
					book.bazaarAt(), book.binsAt(), book.isEmpty()), scrub));
		}
		sections.add(new Section("Marks", scrub(scrub, marks(session))));
		sections.add(new Section("Calculator, as shown", scrub(scrub,
				CalcView.lines(Surveyor.GUIDE.cachedNumbers(), Surveyor.GUIDE.cachedGuide(), settings.calculator()))));
		sections.add(new Section("HUD, as shown", scrub(scrub, hud(client))));
		sections.add(ReportOptions.maybe(options.gear(), "Gear", options.gear() ? scrub(scrub, gear(client, zone)) : List.of()));
		List<String> changed = DebugInfo.changedSettings(LiveSettings.toJson(settings), LiveSettings.toJson(Settings.DEFAULTS));
		sections.add(new Section("Settings not at default", changed.isEmpty() ? List.of("none") : scrub(scrub, changed)));
		sections.add(new Section("Settings changed lately", scrub(scrub, settingsChanged())));
		sections.add(new Section("Errors", scrub(scrub, errors())));
		CrashPickup.Crash crash = Surveyor.lastCrash;
		if (crash != null) sections.add(new Section("Crash last time", scrub(scrub, crash.lines())));
		sections.add(new Section("Last events", scrub(scrub, lastEvents())));
		sections.add(new Section("Game", scrub(scrub, game(client, now))));
		sections.add(new Section("Versions", versions()));
		sections.add(ReportOptions.maybe(options.pc(), "PC", scrub(scrub, pc(client))));
		List<String> mods = LiveDebug.mods();
		sections.add(ReportOptions.maybe(options.mods(), "Other mods (" + mods.size() + ")", mods));
		List<String> overrides = TextPatterns.overrides();
		if (!overrides.isEmpty()) parts.add(new Part("patterns", scrub.line(String.join("\n", overrides))));
		List<SessionSummary> others = sessions.stream().filter(s -> session == null || s.id() != session.id()).toList();
		Calc calc = new Calc(Surveyor.GUIDE.cachedSetup(), CalcView.data(Surveyor.GUIDE.cachedNumbers(), Surveyor.GUIDE.cachedGuide()), entries, mining,
				breaks);
		return new Gathered(id, options, head, sections, parts, others, scrub, session == null ? null : session.start(),
				session == null ? null : session.end(), calc);
	}

	private static List<String> gear(Minecraft client, ZoneId zone) {
		return Gear.lines(Surveyor.GEAR.tool(client.player), LiveGear.armor(client.player), GameText.tabListLines(client), TextPatterns.defaults(), zone);
	}

	// io thread
	public static Built build(Gathered gathered, Path folder) {
		List<Section> sections = new ArrayList<>(gathered.sections());
		List<String> files = new ArrayList<>(LiveDebug.files(folder));
		Surveyor.JOURNAL.skippedLines().forEach((file, skipped) -> {
			if (skipped > 0) files.add(file + ": " + skipped + " lines couldn't be read");
		});
		ReportRecordings.Pick recordings = ReportRecordings.Pick.NONE;
		if (gathered.options().recording() && gathered.from() != null) {
			try {
				recordings = ReportRecordings.pick(folder.resolve("recordings"), gathered.from(), gathered.to(), ZoneId.systemDefault());
			} catch (IOException e) {
				recordings = ReportRecordings.Pick.NONE;
			}
		}
		// after Game, before Versions
		int versions = sections.indexOf(sections.stream().filter(sec -> sec.title().equals("Versions")).findFirst().orElseThrow());
		sections.add(versions, new Section("Files", files.isEmpty() ? List.of("none") : files));
		sections.add(versions + 1, ReportOptions.maybe(gathered.options().recording(), "Recordings", recordings.lines()));
		List<Part> parts = new ArrayList<>(gathered.parts());
		Calc in = gathered.calc();
		Part calc = ReportParts.calc(in.setup(), in.shown(), in.entries(), in.mining(), in.breaks(),
				new ReportParts.CalcSource(Surveyor.MONEY::recording, Surveyor.MONEY::recordingRules, Surveyor.MONEY.book().isEmpty()), gathered.scrub());
		// after prices, dropped before them when too big
		if (calc != null) parts.add(Math.min(parts.size(), indexAfter(parts, "prices")), calc);
		String hud = read(folder.resolve("hud.json"));
		if (hud != null) parts.add(new Part("hud", gathered.scrub().json(hud)));
		ReportText.Report report = new ReportText.Report(gathered.id(), gathered.head(), sections, parts, List.of());
		report = ReportText.fit(ReportParts.withOthers(report, gathered.others(), gathered.scrub()), ReportText.MAX_BYTES);
		return new Built(gathered, report, ReportText.text(report), recordings);
	}

	// 1 past the named part, else past config
	private static int indexAfter(List<Part> parts, String name) {
		for (int i = 0; i < parts.size(); i++) {
			if (parts.get(i).name().equals(name)) return i + 1;
		}
		return parts.isEmpty() ? 0 : 1;
	}

	// io thread. the zip w/ the files whole, returns it
	public static Path zip(Built built, Path gameDir) throws IOException {
		String name = "report-" + FILE.format(ZonedDateTime.now()) + "-" + built.gathered().id();
		return ReportZip.write(DataFolder.in(gameDir), gameDir, name, built.text(), built.view(), built.gathered().scrub(), built.recordings().in(),
				Surveyor.lastCrash == null ? null : Surveyor.lastCrash.file());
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

	private static List<String> hud(Minecraft client) {
		List<String> lines = Surveyor.HUD.shownText();
		if (lines.isEmpty()) lines = List.of(client.gui.hud.isHidden() ? "hidden (F1)" : "no box shown here");
		return lines;
	}

	// this start w/ stacks, then earlier starts from the event log
	private static List<String> errors() {
		List<Guard.Failure> failures = Guard.failures();
		List<String> lines = new ArrayList<>();
		if (failures.isEmpty()) lines.add("none since start");
		for (Guard.Failure failure : failures) {
			// class only, a message can hold the game text it choked on
			lines.add(failure.what() + " (" + failure.count() + "x): " + DebugInfo.errorClass(failure.error()));
			if (failure.stack().isEmpty()) lines.add("    at " + failure.frame());
			for (String frame : failure.stack()) lines.add("    " + frame);
		}
		long started = Surveyor.EVENT_LOG.startedAt();
		List<EventLog.Line> earlier = Surveyor.EVENT_LOG.lines(EventLog.Kind.ERROR).stream().filter(l -> l.at() < started).toList();
		if (!earlier.isEmpty()) {
			lines.add("Earlier starts:");
			for (EventLog.Line line : earlier.subList(Math.max(0, earlier.size() - EARLIER_ERRORS), earlier.size())) {
				lines.add("  " + when(line.at()) + "  " + DebugInfo.errorLine(line.text()));
			}
		}
		return lines;
	}

	// marks made in the session, else the newest few
	private static List<String> marks(SessionSummary session) {
		List<EventLog.Line> marks = Surveyor.EVENT_LOG.lines(EventLog.Kind.MARK);
		if (session != null) {
			long from = session.start() - 60_000L;
			long to = session.end() + ReportRecordings.AFTER;
			marks = marks.stream().filter(m -> m.at() >= from && m.at() <= to).toList();
		}
		if (marks.isEmpty()) return List.of("none");
		List<String> lines = new ArrayList<>();
		for (EventLog.Line mark : marks.subList(Math.max(0, marks.size() - LAST_MARKS), marks.size())) {
			lines.add(when(mark.at()) + "  " + mark.text());
		}
		return lines;
	}

	private static List<String> settingsChanged() {
		List<EventLog.Line> changes = Surveyor.EVENT_LOG.lines(EventLog.Kind.SETTING);
		if (changes.isEmpty()) return List.of("none lately");
		List<String> lines = new ArrayList<>();
		for (EventLog.Line change : changes.subList(Math.max(0, changes.size() - LAST_SETTINGS), changes.size())) {
			lines.add(when(change.at()) + "  " + change.text());
		}
		return lines;
	}

	// newest last, w/o the kinds that have their own section
	private static List<String> lastEvents() {
		List<EventLog.Line> events = Surveyor.EVENT_LOG.lines().stream()
				.filter(l -> l.kind() != EventLog.Kind.MARK && l.kind() != EventLog.Kind.SETTING).toList();
		if (events.isEmpty()) return List.of("none");
		List<String> lines = new ArrayList<>();
		for (EventLog.Line line : events.subList(Math.max(0, events.size() - LAST_EVENTS), events.size())) {
			String text = line.kind() == EventLog.Kind.ERROR ? DebugInfo.errorLine(line.text()) : line.text();
			lines.add(when(line.at()) + "  " + line.kind().key() + "  " + text);
		}
		return lines;
	}

	private static String when(long at) {
		return WHEN.format(java.time.Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()));
	}

	private static List<String> game(Minecraft client, long now) {
		List<String> lines = new ArrayList<>();
		lines.add("Area: " + (Surveyor.HUD.inShaft() ? "in a shaft" : Surveyor.HUD.inMines() ? "mining area" : "elsewhere"));
		Long ping = Surveyor.HUD.ping(now);
		Double tps = Surveyor.HUD.tps(now);
		lines.add("Ping: " + (ping == null ? "-" : ping + " ms") + ", TPS: " + (tps == null ? "-" : Format.decimal(tps)));
		PriceBook book = Surveyor.MONEY.book();
		lines.add("Prices: Bazaar " + age(book.bazaarAt(), now) + ", lowest BINs " + age(book.binsAt(), now)
				+ (Surveyor.MONEY.refreshing() ? ", fetching now" : ""));
		lines.add("Mining Fiesta: " + FiestaText.debug(Surveyor.FIESTA.reading(now),
				Surveyor.flaskRunning() ? Surveyor.EFFECTS.left().get(Consumable.FIESTA_FLASK) : null, now));
		lines.add("Language: " + client.options.languageCode);
		lines.add("Pattern overrides: " + TextPatterns.overrides().size());
		lines.add("Recording: " + LiveDebug.recording(Surveyor.RECORDER));
		lines.add("Window: " + client.getWindow().getWidth() + "x" + client.getWindow().getHeight() + ", GUI scale " + client.getWindow().getGuiScale());
		return lines;
	}

	private static String age(long at, long now) {
		return at <= 0 ? "never fetched" : Format.duration(now - at) + " old";
	}

	private static List<String> versions() {
		List<String> lines = new ArrayList<>();
		for (String[] mod : new String[][] {{"Surveyor", Surveyor.MOD_ID}, {"Minecraft", "minecraft"}, {"Fabric Loader", "fabricloader"},
				{"Fabric API", "fabric-api"}, {"owo-lib", "owo"}}) {
			lines.add(mod[0] + ": " + LiveDebug.version(mod[1]));
		}
		return lines;
	}

	private static List<String> pc(Minecraft client) {
		List<String> lines = new ArrayList<>();
		lines.add("OS: " + System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
		lines.add("Java: " + System.getProperty("java.version") + ", " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB for the game");
		lines.add("GPU: " + Guard.get("report gpu", () -> {
			GpuDevice device = RenderSystem.tryGetDevice();
			if (device == null) return "unknown";
			DeviceInfo info = device.getDeviceInfo();
			return info.name() + ", " + info.vendorName() + ", " + info.backendName() + " " + info.driverInfo();
		}, () -> "unknown"));
		// mods each add a pack, only the players own ones
		List<String> packs = client.getResourcePackRepository().getSelectedIds().stream().filter(id -> id.startsWith("file/") || id.startsWith("server"))
				.map(TextPatterns::strip).map(String::strip).toList();
		lines.add("Resource packs: " + (packs.isEmpty() ? "none" : String.join(", ", packs)));
		return lines;
	}

	// null = no file or unreadable
	private static String read(Path file) {
		try {
			return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : null;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}
}
