package dev.skysurveyor;

import java.util.Objects;
import java.util.UUID;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import dev.skysurveyor.ability.LiveAbility;
import dev.skysurveyor.badges.LiveBadges;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.card.CardClipboard;
import dev.skysurveyor.card.LiveOwnRank;
import dev.skysurveyor.changelog.ChangelogFeed;
import dev.skysurveyor.chat.LiveCalmChat;
import dev.skysurveyor.coleweight.LiveColeweight;
import dev.skysurveyor.corpse.LiveCorpses;
import dev.skysurveyor.cosmetics.LiveCosmetics;
import dev.skysurveyor.debug.CrashPickup;
import dev.skysurveyor.debug.DebugOverlay;
import dev.skysurveyor.debug.ErrorNotice;
import dev.skysurveyor.debug.EventLog;
import dev.skysurveyor.debug.LiveChecks;
import dev.skysurveyor.debug.LiveEventLog;
import dev.skysurveyor.debug.LivePatterns;
import dev.skysurveyor.deployable.LiveDeployables;
import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEventWatch;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.effects.LiveEffects;
import dev.skysurveyor.effects.LiveRanOut;
import dev.skysurveyor.hud.AlertTitle;
import dev.skysurveyor.hud.EntryTitleOverlay;
import dev.skysurveyor.hud.FossilWaypointRenderer;
import dev.skysurveyor.hud.LiveHud;
import dev.skysurveyor.journal.Archived;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.LiveJournal;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.leap.LiveLeap;
import dev.skysurveyor.looks.LiveLooks;
import dev.skysurveyor.looks.LiveSnowrider;
import dev.skysurveyor.mining.BlockWatch;
import dev.skysurveyor.mining.LiveCracks;
import dev.skysurveyor.mining.LiveEntryCooldown;
import dev.skysurveyor.mining.LivePityStall;
import dev.skysurveyor.mining.LiveSwapDrill;
import dev.skysurveyor.money.LiveMeter;
import dev.skysurveyor.money.LiveMeterMenu;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.LiveTradeMenu;
import dev.skysurveyor.money.MeterView;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.performance.LiveFar;
import dev.skysurveyor.portal.LivePortal;
import dev.skysurveyor.progression.LiveGoalAlert;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.progression.LiveProgression;
import dev.skysurveyor.progression.MenuCommands;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.recorder.AutoRecorder;
import dev.skysurveyor.recorder.ShaftRecorder;
import dev.skysurveyor.report.LiveGear;
import dev.skysurveyor.report.LiveReport;
import dev.skysurveyor.review.LiveReviews;
import dev.skysurveyor.screen.HotmMenuOverlay;
import dev.skysurveyor.sell.LiveSackBook;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.WearSettings;
import dev.skysurveyor.skills.LiveSkills;
import dev.skysurveyor.sound.LiveSounds;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.FrameTimes;
import dev.skysurveyor.util.IoThread;
import dev.skysurveyor.util.Threads;
import dev.skysurveyor.wear.LiveWear;
import dev.skysurveyor.wear.Outfit;

public class Surveyor implements ClientModInitializer {
	public static final String MOD_ID = "skysurveyor";

	static final String VERSION = FabricLoader.getInstance().getModContainer(MOD_ID)
			.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse(null);
	public static final IoThread IO = new IoThread("Surveyor IO");
	public static final LiveTracker TRACKER = new LiveTracker();
	public static final LiveSettings SETTINGS = new LiveSettings();
	public static final LiveMoney MONEY = new LiveMoney(SETTINGS, IO, Threads.single("Surveyor coins"), task -> Minecraft.getInstance().execute(task));
	public static final LiveReviews REVIEWS = new LiveReviews(task -> Minecraft.getInstance().execute(task), MONEY, SETTINGS);
	static final LiveJournal LIVE_JOURNAL = new LiveJournal(TRACKER::inMiningArea, () -> TRACKER.currentShaft() != null, TRACKER::elsewherePlace, MONEY,
			SETTINGS, REVIEWS);
	public static final JournalRun JOURNAL = LIVE_JOURNAL.run();
	public static final ShaftRecorder RECORDER = new ShaftRecorder(SETTINGS::get, TRACKER, VERSION);
	public static final ShaftEventWatch SHAFT_EVENTS = new ShaftEventWatch(TextPatterns.defaults());
	public static final LiveEffects EFFECTS = new LiveEffects();
	public static final EventLog EVENT_LOG = new EventLog();
	static final LiveEventLog LIVE_EVENT_LOG = new LiveEventLog(EVENT_LOG, JOURNAL::activeSession, RECORDER);
	public static final LiveSounds SOUNDS = new LiveSounds(() -> SETTINGS.get().sounds(), LIVE_EVENT_LOG::onSoundBroken);
	static final AlertTitle ALERT_TITLE = new AlertTitle(() -> SETTINGS.get().titles(), SOUNDS::play);
	public static final LiveGuide GUIDE = new LiveGuide(task -> Minecraft.getInstance().execute(task), JOURNAL, SETTINGS, MONEY, Surveyor::fiestaState);
	public static final LiveAbility ABILITY = new LiveAbility(TRACKER, () -> SETTINGS.get().mining().isReadyAlert(),
			() -> GUIDE.freezeIn(TRACKER.currentShaft(), System.currentTimeMillis()), () -> SETTINGS.get().mining().isHoldBoostAlert(), ALERT_TITLE,
			RECORDER::onAbilityWidget, () -> SETTINGS.get().mining().isCountdownAlert(), () -> SETTINGS.get().mining().countdownSeconds());
	public static final LiveDeployables DEPLOYABLES = new LiveDeployables(TRACKER, () -> SETTINGS.get().mining().isDeployableAlert(),
			ALERT_TITLE);
	public static final LiveSkills SKILLS = new LiveSkills(SETTINGS, ALERT_TITLE);
	public static final LiveColeweight COLEWEIGHT = new LiveColeweight(JOURNAL, SKILLS, SETTINGS, TRACKER::currentShaft,
			() -> Minecraft.getInstance().getUser().getName());
	public static final LiveEntryCooldown ENTRY_COOLDOWN = new LiveEntryCooldown(() -> SETTINGS.get().mining(), ALERT_TITLE, RECORDER);
	public static final LivePortal PORTAL = new LivePortal(() -> SETTINGS.get().portal(), ENTRY_COOLDOWN::left);
	public static final LiveFar FAR = new LiveFar(() -> SETTINGS.get().performance(), TRACKER, PORTAL);
	public static final LiveProgression PROGRESSION = new LiveProgression(Surveyor::gearPlace, EFFECTS::onSkyblock, RECORDER::onGearSeen);
	public static final ProgressionRows PROGRESSION_ROWS = new ProgressionRows(task -> Minecraft.getInstance().execute(task), SETTINGS, GUIDE, MONEY,
			PROGRESSION::gear, PROGRESSION::changes, PROGRESSION::goal, ABILITY::view, EFFECTS::runningWithCakes);
	public static final LiveHotmPlans HOTM_PLANS = new LiveHotmPlans(task -> Minecraft.getInstance().execute(task), SETTINGS, GUIDE, MONEY, PROGRESSION,
			ABILITY::view);
	static final HotmMenuOverlay HOTM_MENU = new HotmMenuOverlay(HOTM_PLANS);
	public static final MenuCommands MENU_COMMANDS = new MenuCommands(EFFECTS::onSkyblock);
	public static final LiveSackBook SACKS = new LiveSackBook(EFFECTS::onSkyblock);
	public static final LiveHud HUD = new LiveHud(TRACKER, JOURNAL, MONEY, SETTINGS, EFFECTS::left, EFFECTS::tabMissing, ABILITY::view,
			ABILITY::widgetMissing, DEPLOYABLES::view, GUIDE, SKILLS, COLEWEIGHT, PORTAL::ownLeft, ENTRY_COOLDOWN::left, SHAFT_EVENTS::current,
			Surveyor::fiestaState, PROGRESSION, PROGRESSION_ROWS, Surveyor::meterView, VERSION);
	public static final ChangelogFeed CHANGELOG = new ChangelogFeed(VERSION);
	public static final LiveBadges BADGES = new LiveBadges(() -> SETTINGS.get().badges().placement());
	public static final LiveCosmetics COSMETICS = new LiveCosmetics(SETTINGS, BADGES, Objects.requireNonNullElse(VERSION, "dev"));
	public static final LiveWear WEAR = new LiveWear(() -> WearSettings.ON ? SETTINGS.get().wear().outfit() : Outfit.NONE);
	public static final LiveLooks LOOKS = new LiveLooks(() -> SETTINGS.get().looks());
	public static final LiveSnowrider SNOWRIDER = new LiveSnowrider(() -> SETTINGS.get().looks().isHideSnowrider());
	public static final LivePityStall PITY_STALL = new LivePityStall(TRACKER, () -> SETTINGS.get().mining().isPityAlert(), ALERT_TITLE);
	public static final LiveRanOut RAN_OUT = new LiveRanOut(EFFECTS, Surveyor::inMines, () -> SETTINGS.get().mining().isEffectAlert(),
			ALERT_TITLE);
	public static final LiveSwapDrill SWAP_DRILL = new LiveSwapDrill(() -> SETTINGS.get().mining().isSwapDrillAlert(),
			() -> SETTINGS.get().mining().swapDrillCold(), ALERT_TITLE);
	static final EntryTitleOverlay ENTRY_TITLE = new EntryTitleOverlay(() -> SETTINGS.get().entryTitle(), GUIDE, SHAFT_EVENTS::current,
			Surveyor::fiestaState, HUD::data);
	static final FossilWaypointRenderer FOSSIL_WAYPOINT = new FossilWaypointRenderer(TRACKER::currentShaft,
			() -> SETTINGS.get().waypoints());
	public static final LiveCorpses CORPSES = new LiveCorpses(TRACKER::currentShaft, () -> SETTINGS.get().waypoints());
	public static final LiveLeap LEAP = new LiveLeap(() -> SETTINGS.get().waypoints(), RECORDER::onLeap, RECORDER::onLeapLanding);
	public static volatile CrashPickup.Crash lastCrash;
	public static final LiveChecks CHECKS = new LiveChecks(EFFECTS::onSkyblock, MONEY, GUIDE, EVENT_LOG, JOURNAL, LIVE_JOURNAL::skippedLines,
			() -> LIVE_JOURNAL.unwrittenLines() + MONEY.unwrittenLines() + SKILLS.unwrittenLines(), LIVE_JOURNAL::unreadFiles, SETTINGS,
			() -> lastCrash);
	public static final LiveGear GEAR = new LiveGear();
	public static final FrameTimes FRAMES = new FrameTimes();
	public static final LiveReport REPORT = new LiveReport(JOURNAL, SETTINGS, MONEY, GUIDE, PROGRESSION_ROWS, PROGRESSION::goal, ABILITY::view, EFFECTS,
			Surveyor::flaskRunning, HUD, GEAR, CHECKS, EVENT_LOG, RECORDER, () -> lastCrash, LIVE_JOURNAL::skippedLines, FRAMES::lines, MOD_ID);
	public static final LiveGoalAlert GOAL_ALERT = new LiveGoalAlert(HUD::goal, LiveHud::modScreenOpen, () -> SETTINGS.get().mining().isGoalAlert(),
			ALERT_TITLE);
	public static final ErrorNotice ERROR_NOTICE = new ErrorNotice();
	static final DebugOverlay DEBUG_OVERLAY = new DebugOverlay(EVENT_LOG, SETTINGS, TRACKER, JOURNAL, MONEY, HUD, RECORDER, VERSION);
	static final AutoRecorder AUTO_RECORD = new AutoRecorder(RECORDER, SETTINGS, JOURNAL::activeSession, Surveyor::inMines,
			TRACKER::inMiningPlace);
	static final LiveOwnRank OWN_RANK = new LiveOwnRank(SETTINGS);
	static final LiveTradeMenu TRADE_MENU = new LiveTradeMenu(MONEY);
	static final LiveMeterMenu METER_MENU = new LiveMeterMenu(MONEY);
	public static final LiveMeter METER = new LiveMeter(MONEY, JOURNAL::allEntries, JOURNAL::allCount, Surveyor::extraRoll, () -> SETTINGS.get().mining(),
			ENTRY_TITLE::running, ALERT_TITLE, IO);
	static final LivePatterns PATTERNS = new LivePatterns(IO, RECORDER::onPatterns);
	static final Keys KEYS = new Keys();
	static final BlockWatch BLOCKS = new BlockWatch(Hooks::blockBroken);
	public static final LiveCracks CRACKS = new LiveCracks(() -> SETTINGS.get().mining().isSmoothCracks(), TRACKER);

	public static final LiveCalmChat CALM_CHAT = new LiveCalmChat(() -> SETTINGS.get().mining().isCalmChat() && inMines(), Surveyor::finePrice);

	public static void archive(Archived now) {
		LIVE_JOURNAL.archive(now);
	}

	public static boolean sessionBook(SessionBook now) {
		return LIVE_JOURNAL.sessionBook(now);
	}

	public static String ownRank(UUID player) {
		return OWN_RANK.of(player);
	}

	@Override
	public void onInitializeClient() {
		// Minecraft turns awt off and awt looks only once, so allow it for the clipboard before anything uses it
		CardClipboard.allowAwt(System.getProperty("os.name"));
		// before anything can write: once the new folder exists, the old one is never moved
		DataFolder.moveOld(FabricLoader.getInstance().getGameDir());
		KEYS.register();
		Hooks.register();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> Commands.register(dispatcher));
	}

	private static Owned.Place gearPlace() {
		if (TRACKER.currentShaft() != null) return Owned.Place.SHAFT;
		return TRACKER.inMiningArea() ? Owned.Place.TUNNELS : null;
	}

	private static MeterView meterView(Shaft shaft, long now) {
		return METER.view(shaft, now);
	}

	private static double extraRoll() {
		YourNumbers yours = GUIDE.cachedNumbers();
		return yours == null ? 0 : yours.get(NumberId.EXTRA_ROLL);
	}

	private static double finePrice(String gem) {
		PriceRules rules = MONEY.rules();
		Double price = rules == null ? null : rules.gemPerFine(gem);
		return price == null ? 0 : price;
	}

	static boolean inMines() {
		return TRACKER.inMiningArea() || TRACKER.currentShaft() != null;
	}

	public static boolean flaskRunning() {
		Long left = EFFECTS.left(Consumable.FIESTA_FLASK);
		return left != null && left > 0;
	}

	public static Fiesta.State fiestaState() {
		return JOURNAL.fiestaState(System.currentTimeMillis(), flaskRunning());
	}
}
