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

import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.FiestaText;
import dev.skysurveyor.debug.DebugInfo;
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
	public record Gathered(String id, ReportOptions options, List<String> head, List<Section> sections, List<Part> parts, List<JournalEntry> older,
			Scrub scrub) {
	}

	// the text + what fit into it. io thread made it
	public record Built(Gathered gathered, ReportText.Report report, String text) {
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
		List<Part> parts = new ArrayList<>();
		Settings settings = Surveyor.SETTINGS.get();
		parts.add(new Part("config", scrub.json(ReportParts.GSON.toJson(LiveSettings.toJson(settings)))));

		List<JournalEntry> entries = Surveyor.JOURNAL.entries();
		List<MiningEntry> mining = Surveyor.JOURNAL.mining(0);
		List<BreakEntry> breaks = Surveyor.JOURNAL.breaks();
		List<SessionSummary> sessions = JournalStats.sessions(entries, mining, breaks);
		Journal.Session active = Surveyor.JOURNAL.activeSession(now);
		SessionSummary session = ReportParts.pick(sessions, options.session() != null ? options.session() : active == null ? null : active.id());
		List<JournalEntry> older = List.of();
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
			long start = session.start();
			older = entries.stream().filter(e -> e.sessionId() != session.id() && e.enteredAt() < start).toList();
		}
		sections.add(new Section("Calculator, as shown", scrub(scrub,
				CalcView.lines(Surveyor.GUIDE.cachedNumbers(), Surveyor.GUIDE.cachedGuide(), settings.calculator()))));
		sections.add(new Section("HUD, as shown", scrub(scrub, hud(client))));
		List<String> changed = DebugInfo.changedSettings(LiveSettings.toJson(settings), LiveSettings.toJson(Settings.DEFAULTS));
		sections.add(new Section("Settings not at default", changed.isEmpty() ? List.of("none") : scrub(scrub, changed)));
		sections.add(new Section("Errors", scrub(scrub, errors())));
		sections.add(new Section("Game", scrub(scrub, game(client, now))));
		sections.add(new Section("Versions", versions()));
		sections.add(ReportOptions.maybe(options.pc(), "PC", scrub(scrub, pc(client))));
		List<String> mods = LiveDebug.mods();
		sections.add(ReportOptions.maybe(options.mods(), "Other mods (" + mods.size() + ")", mods));
		List<String> overrides = TextPatterns.overrides();
		if (!overrides.isEmpty()) parts.add(new Part("patterns", scrub.line(String.join("\n", overrides))));
		return new Gathered(id, options, head, sections, parts, older, scrub);
	}

	// io thread
	public static Built build(Gathered gathered, Path folder) {
		List<Section> sections = new ArrayList<>(gathered.sections());
		List<String> files = new ArrayList<>(LiveDebug.files(folder));
		Surveyor.JOURNAL.skippedLines().forEach((file, skipped) -> {
			if (skipped > 0) files.add(file + ": " + skipped + " lines couldn't be read");
		});
		// after Game, before Versions
		sections.add(sections.size() - 3, new Section("Files", files.isEmpty() ? List.of("none") : files));
		List<Part> parts = new ArrayList<>(gathered.parts());
		String hud = read(folder.resolve("hud.json"));
		if (hud != null) parts.add(new Part("hud", gathered.scrub().json(hud)));
		ReportText.Report report = new ReportText.Report(gathered.id(), gathered.head(), sections, parts, List.of());
		report = ReportText.fit(ReportParts.withOlder(report, gathered.older(), gathered.scrub()), ReportText.MAX_BYTES);
		return new Built(gathered, report, ReportText.text(report));
	}

	// io thread. the zip w/ the files whole, returns it
	public static Path zip(Built built, Path gameDir) throws IOException {
		String name = "report-" + FILE.format(ZonedDateTime.now()) + "-" + built.gathered().id();
		return ReportZip.write(DataFolder.in(gameDir), gameDir, name, built.text(), built.view(), built.gathered().scrub());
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

	private static List<String> errors() {
		List<Guard.Failure> failures = Guard.failures();
		if (failures.isEmpty()) return List.of("none since start");
		List<String> lines = new ArrayList<>();
		for (Guard.Failure failure : failures) {
			// class only, a message can hold the game text it choked on
			lines.add(failure.what() + " (" + failure.count() + "x): " + DebugInfo.errorClass(failure.error()));
			lines.add("    at " + failure.frame());
		}
		return lines;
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
				.toList();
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
