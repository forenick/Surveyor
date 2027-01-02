package dev.skysurveyor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PackageRulesTest {
	private static final Path SOURCES = Path.of("src/main/java/dev/skysurveyor");
	private static final String ROOT = "Surveyor";
	private static final String GAME = "Minecraft";
	private static final String OWO = "owo";
	private static final Pattern OURS = Pattern.compile("\\bdev\\.skysurveyor\\.(?:([a-z]\\w*)\\.)?([A-Z]\\w*)");
	private static final Pattern LIBRARY = Pattern.compile("\\b(?:net\\.minecraft|com\\.mojang|net\\.fabricmc|(io\\.wispforest))\\.");
	private static final Set<String> LOGIC = Set.of("calc", "money", "journal", "progression", "mining", "review", "locker", "coleweight", "sell");

	private record Use(String from, String file, String to, String type) {
		boolean live() {
			return file.startsWith("Live");
		}

		@Override
		public String toString() {
			return from + "/" + file + " -> " + to;
		}
	}

	private static final List<Use> USES = new ArrayList<>();

	@BeforeAll
	static void readSources() throws IOException {
		try (Stream<Path> files = Files.walk(SOURCES)) {
			for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) read(f);
		}
		assertFalse(USES.isEmpty());
	}

	private static void read(Path path) throws IOException {
		Path inside = SOURCES.relativize(path);
		String from = inside.getNameCount() == 1 ? ROOT : inside.getName(0).toString();
		String file = path.getFileName().toString().replace(".java", "");
		for (String line : Files.readAllLines(path)) {
			if (line.startsWith("package ")) continue;
			Matcher ours = OURS.matcher(line);
			while (ours.find()) {
				String to = ours.group(1) == null ? ROOT : ours.group(1);
				if (!to.equals(from)) USES.add(new Use(from, file, to, ours.group(2)));
			}
			Matcher library = LIBRARY.matcher(line);
			while (library.find()) USES.add(new Use(from, file, library.group(1) == null ? GAME : OWO, ""));
		}
	}

	private static void onlyTheseBreak(Predicate<Use> broken, String... known) {
		Set<String> found = new TreeSet<>();
		for (Use use : USES) if (broken.test(use)) found.add(use.toString());
		assertEquals(String.join("\n", new TreeSet<>(Set.of(known))), String.join("\n", found));
	}

	private static Predicate<Use> from(String... packages) {
		return use -> Set.of(packages).contains(use.from());
	}

	private static Predicate<Use> to(String... packages) {
		return use -> Set.of(packages).contains(use.to());
	}

	private static boolean ours(Use use) {
		return !use.to().equals(GAME) && !use.to().equals(OWO);
	}

	@Test
	void utilStandsAlone() {
		onlyTheseBreak(from("util").and(PackageRulesTest::ours));
	}

	@Test
	void dataUsesOnlyUtil() {
		onlyTheseBreak(from("data").and(to("util").negate()),
				"data/ItemNames -> detection",
				"data/ShaftNames -> detection");
	}

	@Test
	void detectionUsesOnlyUtilAndData() {
		onlyTheseBreak(from("detection").and(PackageRulesTest::ours).and(to("util", "data").negate()));
	}

	@Test
	void logicKnowsNoScreenOrGame() {
		onlyTheseBreak(use -> LOGIC.contains(use.from()) && !use.live()
						&& to("screen", "hud", "text", "card", "report", "debug", "recorder", "quick", "mixin", ROOT, GAME, OWO).test(use),
				"journal/SessionBook -> hud",
				"mining/BlockWatch -> Minecraft",
				"progression/MenuCommands -> Minecraft");
	}

	@Test
	void journalKnowsNoCalcOrMoney() {
		onlyTheseBreak(from("journal").and(to("calc", "money")),
				"journal/JournalEntry -> money",
				"journal/JournalRun -> calc",
				"journal/JournalStats -> calc",
				"journal/LiveJournal -> money",
				"journal/MiningEntry -> money",
				"journal/PersonalBests -> money",
				"journal/SummaryText -> money",
				"journal/ToastText -> money");
	}

	@Test
	void miningKnowsNoJournal() {
		onlyTheseBreak(from("mining").and(to("journal")),
				"mining/EfficiencyStats -> journal");
	}

	@Test
	void moneyKnowsNoCalcOrProgression() {
		onlyTheseBreak(from("money").and(to("calc", "progression")));
	}

	@Test
	void calcKnowsNoProgression() {
		onlyTheseBreak(from("calc").and(to("progression")));
	}

	@Test
	void hudKnowsNoScreen() {
		onlyTheseBreak(from("hud").and(to("screen")),
				"hud/AddLinePage -> screen",
				"hud/AdvancedPage -> screen",
				"hud/BoxListPage -> screen", "hud/BoxPage -> screen", "hud/ColoursPage -> screen", "hud/LinePage -> screen",
				"hud/EditHudScreen -> screen",
				"hud/EditorCanvas -> screen", "hud/EditorHelpPage -> screen", "hud/EditorMenu -> screen", "hud/EditorPanel -> screen",
				"hud/EditorParts -> screen",
				"hud/EntryTitleOverlay -> screen",
				"hud/LiveHud -> screen",
				"hud/NewBoxPage -> screen",
				"hud/QuickValues -> screen",
				"hud/SpotPage -> screen",
				"hud/ValueList -> screen");
	}

	@Test
	void widgetsStayInScreens() {
		onlyTheseBreak(to("ui", OWO).and(from("ui", "hud", "screen", "mixin", "debug", ROOT).negate()));
	}

	@Test
	void onlyLiveClassesReachForSurveyor() {
		onlyTheseBreak(to(ROOT).and(from("mixin").negate()).and(use -> !use.live()),
				"hud/EditHudScreen -> Surveyor",
				"screen/CalculatorPage -> Surveyor",
				"screen/CalculatorTable -> Surveyor",
				"screen/CardScreen -> Surveyor",
				"screen/ChangelogPage -> Surveyor",
				"screen/ChangelogRows -> Surveyor",
				"screen/EntryTitleScreen -> Surveyor",
				"screen/GoalStrip -> Surveyor",
				"screen/GroupPopup -> Surveyor",
				"screen/GuideBoxes -> Surveyor",
				"screen/GuideChecks -> Surveyor",
				"screen/GuideNumbers -> Surveyor",
				"screen/CalculatorParts -> Surveyor",
				"screen/GuideSide -> Surveyor",
				"screen/CalculatorTips -> Surveyor",
				"screen/HotmPage -> Surveyor",
				"screen/ItemIcons -> Surveyor",
				"screen/JournalData -> Surveyor",
				"screen/LockerDetails -> Surveyor", "screen/LockerPage -> Surveyor", "screen/LockerPaint -> Surveyor", "screen/LockerPlayer -> Surveyor",
				"screen/MathScreen -> Surveyor",
				"screen/OrdersPanel -> Surveyor",
				"screen/PbResults -> Surveyor",
				"screen/PerItemScreen -> Surveyor", "screen/PerformanceParts -> Surveyor",
				"screen/PortalScreen -> Surveyor",
				"screen/ProgressionBoxes -> Surveyor",
				"screen/ProgressionCells -> Surveyor",
				"screen/ProgressionMenus -> Surveyor",
				"screen/QuickCalcScreen -> Surveyor",
				"screen/QuickMarkScreen -> Surveyor",
				"screen/ReportScreen -> Surveyor",
				"screen/SellPanel -> Surveyor",
				"screen/SessionFields -> Surveyor",
				"screen/SettingsPreviews -> Surveyor",
				"screen/SessionsPage -> Surveyor",
				"screen/SettingsPage -> Surveyor", "screen/SettingChecks -> Surveyor", "screen/SettingLinks -> Surveyor", "screen/SoundPopup -> Surveyor", "screen/PriceAges -> Surveyor",
				"screen/PickedShafts -> Surveyor", "screen/SessionSum -> Surveyor",
				"screen/PlayersPage -> Surveyor",
				"screen/SessionList -> Surveyor",
				"screen/SessionPage -> Surveyor",
				"screen/ShaftColumns -> Surveyor",
				"screen/ShaftList -> Surveyor",
				"screen/ShaftPanel -> Surveyor",
				"screen/StatsBests -> Surveyor", "screen/StatsPage -> Surveyor", "screen/StatsParts -> Surveyor",
				"screen/SurveyorScreen -> Surveyor",
				"screen/UpgradeDetails -> Surveyor",
				"screen/UpgradeMarks -> Surveyor",
				"screen/UpgradesPage -> Surveyor");
	}

	@Test
	void settingsUsesOnlyTheTypesItStores() {
		Set<String> stored = Set.of("Coins", "Fiesta", "GameData", "Layouts", "LeftOut", "NumberId", "AlertText", "EntryTemplate", "EntryTitle",
				"Breaks", "JournalEntry", "PersonalBests", "StatsRange", "TrackingTimes", "EntryCooldown", "ItemRules", "SkillLevels", "AlertSound", "Title", "Plate", "Look",
				"Wearable", "Slot", "Gem", "Outfit");
		onlyTheseBreak(from("settings").and(PackageRulesTest::ours).and(to("util", "data", "detection").negate())
				.and(use -> !stored.contains(use.type())));
	}
}
