package dev.skysurveyor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.ability.LiveAbility;
import dev.skysurveyor.badges.LiveBadges;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.card.CardClipboard;
import dev.skysurveyor.card.LiveOwnRank;
import dev.skysurveyor.corpse.LiveCorpses;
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
import dev.skysurveyor.hud.HudRenderer;
import dev.skysurveyor.hud.LiveHud;
import dev.skysurveyor.journal.Archived;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.LiveJournal;
import dev.skysurveyor.journal.Pauses;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.leap.LiveLeap;
import dev.skysurveyor.looks.LiveLooks;
import dev.skysurveyor.mining.BlockWatch;
import dev.skysurveyor.mining.LiveEntryCooldown;
import dev.skysurveyor.mining.LivePityStall;
import dev.skysurveyor.mining.LiveSwapDrill;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.LiveTradeMenu;
import dev.skysurveyor.portal.LivePortal;
import dev.skysurveyor.progression.LiveGoalAlert;
import dev.skysurveyor.progression.LiveProgression;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.UpgradeFeed;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.recorder.AutoRecorder;
import dev.skysurveyor.recorder.ShaftRecorder;
import dev.skysurveyor.report.LiveGear;
import dev.skysurveyor.screen.MenuGuideOverlay;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.skills.LiveSkills;
import dev.skysurveyor.sound.LiveSounds;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Guard;

public class Surveyor implements ClientModInitializer {
	public static final String MOD_ID = "skysurveyor";
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	public static final ShaftRecorder RECORDER = new ShaftRecorder();
	public static final LiveTracker TRACKER = new LiveTracker();
	public static final ShaftEventWatch SHAFT_EVENTS = new ShaftEventWatch(TextPatterns.defaults());
	public static final LiveSettings SETTINGS = new LiveSettings();
	public static final LiveMoney MONEY = new LiveMoney(SETTINGS);
	static final LiveJournal LIVE_JOURNAL = new LiveJournal(TRACKER::inMiningArea, () -> TRACKER.currentShaft() != null, MONEY, SETTINGS);
	public static final JournalRun JOURNAL = LIVE_JOURNAL.run();
	public static final LiveEffects EFFECTS = new LiveEffects();
	public static final EventLog EVENT_LOG = new EventLog();
	private static final LiveEventLog LIVE_EVENT_LOG = new LiveEventLog(EVENT_LOG, JOURNAL::activeSession, RECORDER);
	public static final LiveSounds SOUNDS = new LiveSounds(() -> SETTINGS.get().sounds(), LIVE_EVENT_LOG::onSoundBroken);
	private static final AlertTitle ALERT_TITLE = new AlertTitle(() -> SETTINGS.get().titles(), SOUNDS::play);
	public static final LiveGuide GUIDE = new LiveGuide(task -> Minecraft.getInstance().execute(task));
	public static final LiveAbility ABILITY = new LiveAbility(TRACKER, () -> SETTINGS.get().mining().isReadyAlert(),
			() -> GUIDE.freezeIn(TRACKER.currentShaft(), System.currentTimeMillis()), () -> SETTINGS.get().mining().isHoldBoostAlert(), ALERT_TITLE,
			RECORDER::onAbilityWidget, () -> SETTINGS.get().mining().isCountdownAlert(), () -> SETTINGS.get().mining().countdownSeconds());
	public static final LiveDeployables DEPLOYABLES = new LiveDeployables(TRACKER, () -> SETTINGS.get().mining().isDeployableAlert(),
			ALERT_TITLE);
	public static final LiveHud HUD = new LiveHud(TRACKER, JOURNAL, MONEY, SETTINGS, EFFECTS::left, EFFECTS::tabMissing, ABILITY::view,
			ABILITY::widgetMissing, DEPLOYABLES::view);
	public static final LiveBadges BADGES = new LiveBadges(() -> SETTINGS.get().badges().placement());
	public static final LiveLooks LOOKS = new LiveLooks(() -> SETTINGS.get().looks(), () -> HUD.layout().boxes);
	public static final LivePityStall PITY_STALL = new LivePityStall(TRACKER, () -> SETTINGS.get().mining().isPityAlert(), ALERT_TITLE);
	public static final LiveRanOut RAN_OUT = new LiveRanOut(EFFECTS, Surveyor::inMines, () -> SETTINGS.get().mining().isEffectAlert(),
			ALERT_TITLE);
	public static final LiveSkills SKILLS = new LiveSkills(SETTINGS, ALERT_TITLE);
	public static final LiveSwapDrill SWAP_DRILL = new LiveSwapDrill(() -> SETTINGS.get().mining().isSwapDrillAlert(),
			() -> SETTINGS.get().mining().swapDrillCold(), ALERT_TITLE);
	private static final EntryTitleOverlay ENTRY_TITLE = new EntryTitleOverlay(() -> SETTINGS.get().entryTitle());
	private static final FossilWaypointRenderer FOSSIL_WAYPOINT = new FossilWaypointRenderer(TRACKER::currentShaft,
			() -> SETTINGS.get().waypoints());
	public static final LiveEntryCooldown ENTRY_COOLDOWN = new LiveEntryCooldown(() -> SETTINGS.get().mining(), ALERT_TITLE, RECORDER);
	public static final LivePortal PORTAL = new LivePortal(() -> SETTINGS.get().portal(), ENTRY_COOLDOWN::left);
	public static final LiveCorpses CORPSES = new LiveCorpses(TRACKER::currentShaft, () -> SETTINGS.get().waypoints());
	public static final LiveLeap LEAP = new LiveLeap(() -> SETTINGS.get().waypoints(), RECORDER::onLeap);
	public static final LiveChecks CHECKS = new LiveChecks();
	public static final LiveGear GEAR = new LiveGear();
	public static final LiveProgression PROGRESSION = new LiveProgression(Surveyor::gearPlace, EFFECTS::onSkyblock, RECORDER::onGearSeen);
	public static final ProgressionRows PROGRESSION_ROWS = new ProgressionRows(task -> Minecraft.getInstance().execute(task));
	public static final LiveGoalAlert GOAL_ALERT = new LiveGoalAlert(HUD::goal, LiveHud::modScreenOpen, () -> SETTINGS.get().mining().isGoalAlert(),
			ALERT_TITLE);
	public static final ErrorNotice ERROR_NOTICE = new ErrorNotice();
	public static volatile CrashPickup.Crash lastCrash;
	private static final DebugOverlay DEBUG_OVERLAY = new DebugOverlay(EVENT_LOG);
	static final AutoRecorder AUTO_RECORD = new AutoRecorder(RECORDER, SETTINGS, JOURNAL::activeSession, Surveyor::inMines);
	private static final LiveOwnRank OWN_RANK = new LiveOwnRank(SETTINGS);
	private static final LiveTradeMenu TRADE_MENU = new LiveTradeMenu(MONEY);
	static final LivePatterns PATTERNS = new LivePatterns(MONEY::run, RECORDER::onPatterns);
	static final Keys KEYS = new Keys();
	private static final BlockWatch BLOCKS = new BlockWatch((pos, block, ticks, clean, gone) -> {
		Guard.run("recorder block break", () -> RECORDER.onBlockBreak(pos, block, ticks, clean, JOURNAL.boosting(), gone));
		Guard.run("tracker block break", () -> TRACKER.onBlockBreak(block, gone));
		Guard.run("journal block break", () -> LIVE_JOURNAL.onBlockBreak(block, ticks, clean, gone));
		Guard.run("checks block break", CHECKS::onBlockBreak);
		Guard.run("pity stall break", () -> PITY_STALL.onBreak(block));
	});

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
		// mc forces awt headless
		CardClipboard.allowAwt(System.getProperty("os.name"));
		DataFolder.moveOld(FabricLoader.getInstance().getGameDir());
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("recorder tick", () -> RECORDER.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("tracker tick", () -> TRACKER.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("block watch tick", () -> {
			BLOCKS.onTick(client);
			if (BLOCKS.holding()) LIVE_JOURNAL.onStillMining();
		}));
		// after the old folder moved
		KEYS.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("open journal", () -> KEYS.onTick(client)));
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> Guard.run("settings + prices start", () -> {
			Path folder = DataFolder.in(client.gameDirectory.toPath());
			long started = System.currentTimeMillis();
			LIVE_EVENT_LOG.start(folder, MONEY::run, Objects.requireNonNullElse(modVersion(), "dev"), started);
			MONEY.onPriceStatus(LIVE_EVENT_LOG::onPriceStatus);
			SETTINGS.start(folder, MONEY::run);
			SETTINGS.tidyCalculator(calculator -> LIVE_JOURNAL.shaftsAllRead() ? calculator.withKnown(JOURNAL.allEntries()) : calculator);
			MONEY.start(folder, Objects.requireNonNullElse(modVersion(), "dev"), () -> ProgressionList.iconIds(Upgrades.current()));
			SKILLS.start(folder, MONEY::run);
			MONEY.run(() -> AUTO_RECORD.deleteOld(DataFolder.logs(folder)));
			PATTERNS.start(folder);
			MONEY.run(() -> Guard.run("crash pickup", () -> {
				try {
					lastCrash = CrashPickup.check(folder, client.gameDirectory.toPath(), started);
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			}));
			EFFECTS.start(folder, MONEY::run);
			LEAP.start(folder, MONEY::run);
			PROGRESSION.start(folder, MONEY::run);
			// must run after start
			UpgradeFeed.start(folder, Objects.requireNonNullElse(modVersion(), "dev"),
					() -> client.execute(() -> Guard.run("upgrade data", PROGRESSION::upgradesChanged)));
		}));
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> Guard.run("badges start",
				() -> BADGES.start(DataFolder.in(client.gameDirectory.toPath()), Objects.requireNonNullElse(modVersion(), "dev"))));
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> Guard.run("journal start", () -> LIVE_JOURNAL.start(client)));
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> Guard.run("hud start", () -> HUD.start(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("effects tick", () -> EFFECTS.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("progression tick", () -> PROGRESSION.onTick(client)));
		TRACKER.addPollListener(poll -> Guard.run("progression tab", () -> PROGRESSION.onPoll(poll)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("ran out tick", () -> RAN_OUT.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("deployables tick", () -> DEPLOYABLES.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("ability tick", () -> ABILITY.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("pity stall tick", () -> PITY_STALL.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("hud tick", () -> HUD.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("goal alert tick", () -> GOAL_ALERT.onTick(client, PROGRESSION, PROGRESSION_ROWS)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("auto record", () -> AUTO_RECORD.onTick(client)));
		SETTINGS.onChange((before, after) -> Guard.run("recorder settings", () -> RECORDER.onSettings(after)));
		SETTINGS.onChange((before, after) -> Guard.run("auto record settings", () -> AUTO_RECORD.onSettings(before, after)));
		SETTINGS.onChange((before, after) -> Guard.run("settings log", () -> LIVE_EVENT_LOG.onSettings(before, after)));
		RECORDER.onMark(LIVE_EVENT_LOG::onMark);
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("session log", LIVE_EVENT_LOG::onTick));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> Guard.run("screen log", () -> LIVE_EVENT_LOG.onScreen(screen)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("first run hint",
				() -> LIVE_JOURNAL.onTick(inMines())));
		// after effects tick, order matters
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("journal tick", () -> LIVE_JOURNAL.tick(atSpawn(client), flaskRunning())));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("consumables tick",
				() -> MONEY.tickConsumables(runningSession(System.currentTimeMillis()), c -> EFFECTS.left(c) != null)));
		EFFECTS.onUsed(use -> Guard.run("consumable used", () -> MONEY.used(use.consumable(), use.at(), use.splash(), runningSession(use.at()))));
		LIVE_JOURNAL.addEntryListener(entry -> Guard.run("vanguard shaft", () -> MONEY.onShaftLeft(entry)));
		TRACKER.addChatListener(legacy -> Guard.run("vanguard trade chat", () -> MONEY.onTradeChat(legacy, System.currentTimeMillis())));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("vanguard trade menu", () -> TRADE_MENU.onTick(client)));
		HudRenderer.look(LOOKS);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
				(graphics, delta) -> Guard.run("hud render", () -> HUD.render(graphics, delta)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("debug overlay tick", () -> DEBUG_OVERLAY.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("pending chat", () -> PATTERNS.onTick(client)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("fossil waypoint tick", () -> FOSSIL_WAYPOINT.tick(client)));
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> Guard.run("fossil waypoint", FOSSIL_WAYPOINT::render));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("portal tick", () -> PORTAL.onTick(client)));
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> Guard.run("portal waypoint", PORTAL::render));
		TRACKER.addListener(event -> Guard.run("portal event", () -> PORTAL.onEvent(event)));
		TRACKER.onWorldChange(() -> Guard.run("portal world", PORTAL::onWorldChange));
		RECORDER.particlesNear(PORTAL::near);
		TRACKER.addListener(event -> Guard.run("entry cooldown event", () -> ENTRY_COOLDOWN.onEvent(event)));
		TRACKER.addChatListener(legacy -> Guard.run("entry cooldown chat", () -> ENTRY_COOLDOWN.onChat(legacy)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("entry cooldown tick", () -> ENTRY_COOLDOWN.onTick(client, PORTAL.ownLeft() != null)));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> Guard.run("entry cooldown menu", () -> {
			if (!ENTRY_COOLDOWN.isMenu(screen)) return;
			ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, delta) -> Guard.run("entry cooldown cover",
					() -> ENTRY_COOLDOWN.renderCover(shown, graphics)));
		}));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("corpses tick", () -> CORPSES.onTick(client)));
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> Guard.run("corpse waypoints", CORPSES::render));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("leap tick", () -> LEAP.onTick(client)));
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> Guard.run("leap landing", LEAP::render));
		TRACKER.onWorldChange(() -> Guard.run("leap world", LEAP::onWorldChange));
		TRACKER.addChatListener(legacy -> Guard.run("leap chat", () -> LEAP.onChat(legacy)));
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Identifier.fromNamespaceAndPath(MOD_ID, "entry_title"),
				(graphics, delta) -> Guard.run("entry title render", () -> ENTRY_TITLE.render(graphics, HUD.layout().entryTitle)));
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Identifier.fromNamespaceAndPath(MOD_ID, "pity_stall"),
				(graphics, delta) -> Guard.run("alert title render", () -> ALERT_TITLE.render(graphics, HUD.layout().alerts)));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "debug"),
				(graphics, delta) -> Guard.run("debug overlay render", () -> DEBUG_OVERLAY.render(graphics, delta)));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			// before journal close, order matters
			Guard.run("quit", TRACKER::onQuit);
			Guard.run("recorder stop", () -> RECORDER.stop(true));
			Guard.run("journal close", LIVE_JOURNAL::close);
			Guard.run("hud close", HUD::close);
			Guard.run("guide close", GUIDE::close);
			Guard.run("progression rows close", PROGRESSION_ROWS::close);
			// before io thread closes
			Guard.run("effects close", EFFECTS::close);
			Guard.run("progression close", PROGRESSION::close);
			Guard.run("money close", MONEY::close);
		});
		LIVE_JOURNAL.onToast(HUD::showToast);
		LIVE_JOURNAL.addEntryListener(RECORDER::onLiveEntry);
		// must stay first listener
		TRACKER.addListener(RECORDER::onLiveEvent);
		TRACKER.addListener(LIVE_JOURNAL::onEvent);
		TRACKER.addListener(event -> Guard.run("shaft event", () -> SHAFT_EVENTS.onEvent(event)));
		TRACKER.addChatListener(legacy -> Guard.run("shaft event chat", () -> SHAFT_EVENTS.onChat(legacy, System.currentTimeMillis())));
		TRACKER.onWorldChange(() -> Guard.run("shaft event world", () -> SHAFT_EVENTS.onWorldChange(System.currentTimeMillis())));
		TRACKER.addListener(ENTRY_TITLE::onEvent);
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("entry title chat", () -> ENTRY_TITLE.tick(client)));
		TRACKER.addListener(event -> Guard.run("ability event", () -> ABILITY.onEvent(event)));
		TRACKER.addListener(event -> Guard.run("corpses event", () -> CORPSES.onEvent(event)));
		MONEY.onElection(LIVE_JOURNAL::onElection);
		TRACKER.addPollListener(poll -> LIVE_JOURNAL.onTabList(poll.tab()));
		TRACKER.addChatListener(LIVE_JOURNAL::onChat);
		TRACKER.addChatListener(legacy -> Guard.run("own rank", () -> OWN_RANK.onChat(legacy)));
		TRACKER.addChatListener(EFFECTS::onChat);
		TRACKER.addChatListener(ABILITY::onChat);
		TRACKER.addChatListener(legacy -> Guard.run("deployables chat", () -> DEPLOYABLES.onChat(legacy)));
		TRACKER.addChatListener(legacy -> Guard.run("progression chat", () -> PROGRESSION.onChat(legacy)));
		MenuGuideOverlay.register();
		TRACKER.addListener(LIVE_EVENT_LOG::onEvent);
		TRACKER.addChatListener(LIVE_EVENT_LOG::onChat);
		Guard.addListener(ERROR_NOTICE::onFailure);
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("error notice", () -> {
			if (client.player == null) return;
			String text = ERROR_NOTICE.take();
			if (text != null) client.gui.hud.getChat().addClientSystemMessage(Component.literal(text));
		}));
		Guard.addListener(LIVE_EVENT_LOG::onFailure);
		// no guard, would loop
		Guard.addListener(failure -> Minecraft.getInstance().execute(() -> {
			try {
				RECORDER.onError(failure);
			} catch (RuntimeException e) {
				LOGGER.warn("Could not record an error: {}", e.toString());
			}
		}));
		TRACKER.addListener(MONEY::onEvent);
		TRACKER.addListener(event -> Guard.run("checks event", () -> CHECKS.onEvent(event)));
		TRACKER.addPollListener(poll -> Guard.run("checks tab", () -> CHECKS.onTabList(poll.tab())));
		TRACKER.onWorldChangeAt(LIVE_JOURNAL::onWorldChange);
		TRACKER.onWorldChange(LIVE_EVENT_LOG::onWorldChange);
		TRACKER.onWorldChange(BLOCKS::reset);
		TRACKER.addPollListener(poll -> HUD.onTabList(poll.tab()));
		TRACKER.addPollListener(EFFECTS::onPoll);
		// after effects poll, order matters
		TRACKER.addPollListener(poll -> Guard.run("journal effects", () -> LIVE_JOURNAL.onEffects(EFFECTS.running())));
		TRACKER.addPollListener(poll -> Guard.run("pity stall tab", () -> PITY_STALL.onPoll(poll)));
		TRACKER.addListener(event -> Guard.run("pity stall event", () -> PITY_STALL.onEvent(event)));
		TRACKER.onWorldChange(PITY_STALL::onWorldChange);
		TRACKER.addListener(event -> Guard.run("swap drill event", () -> SWAP_DRILL.onEvent(event)));
		TRACKER.addActionBarListener(legacy -> Guard.run("mining xp", () -> {
			long now = System.currentTimeMillis();
			Shaft shaft = TRACKER.currentShaft();
			SKILLS.onActionBar(legacy, now, runningSession(now), shaft == null ? null : shaft.enteredAt());
		}));
		LIVE_JOURNAL.addEntryListener(entry -> Guard.run("mining xp shaft", () -> SKILLS.onShaftSaved(entry)));
		TRACKER.onWorldChange(() -> Guard.run("mining xp world", SKILLS::onWorldChange));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Guard.run("mining xp tick", SKILLS::onTick));
		TRACKER.onWorldChange(() -> Guard.run("swap drill world", SWAP_DRILL::onWorldChange));
		TRACKER.onWorldChange(ALERT_TITLE::clear);
		TRACKER.onWorldChange(() -> Guard.run("deployables world", DEPLOYABLES::onWorldChange));
		TRACKER.addPollListener(poll -> Guard.run("deployables scoreboard", () -> DEPLOYABLES.onPoll(poll)));
		TRACKER.onWorldChange(ABILITY::onWorldChange);
		TRACKER.onWorldChange(HUD::onWorldChange);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (level.isClientSide()) {
				Guard.run("tracker block hit", TRACKER::onBlockHit);
				Guard.run("block hit", LIVE_JOURNAL::onBlockHit);
				Guard.run("ability hit", ABILITY::onBlockHit);
				Guard.run("deployables hit",
						() -> DEPLOYABLES.onBlockHit(BlockWatch.id(level.getBlockState(pos).getBlock())));
				Guard.run("recorder block hit", () -> RECORDER.onBlockHit(pos));
				Guard.run("block watch hit", () -> BLOCKS.onAttack(level, pos));
				Guard.run("gear hit", () -> GEAR.onBlockHit(player.getItemInHand(hand)));
				Guard.run("progression hit", () -> PROGRESSION.onBlockHit(player));
			}
			return InteractionResult.PASS;
		});

		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide()) {
				Guard.run("item use", EFFECTS::onUse);
				Guard.run("leap use", () -> LEAP.onUse(player, hand));
			}
			return InteractionResult.PASS;
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> Commands.register(dispatcher));
	}

	private static Long runningSession(long now) {
		Journal.Session session = JOURNAL.activeSession(now);
		return session == null ? null : session.id();
	}

	private static boolean atSpawn(Minecraft client) {
		if (client.player == null || !SETTINGS.get().journal().pauseAtSpawn()) return false;
		if (!TRACKER.inMiningArea() || TRACKER.currentShaft() != null) return false;
		return Pauses.nearSpawn(client.player.getX(), client.player.getY(), client.player.getZ());
	}

	private static Owned.Place gearPlace() {
		if (TRACKER.currentShaft() != null) return Owned.Place.SHAFT;
		return TRACKER.inMiningArea() ? Owned.Place.TUNNELS : null;
	}

	private static boolean inMines() {
		return TRACKER.inMiningArea() || TRACKER.currentShaft() != null;
	}

	public static boolean flaskRunning() {
		Long left = EFFECTS.left(Consumable.FIESTA_FLASK);
		return left != null && left > 0;
	}

	public static Fiesta.State fiestaState() {
		return JOURNAL.fiestaState(System.currentTimeMillis(), flaskRunning());
	}

	public static Map<String, Integer> journalSkippedLines() {
		return LIVE_JOURNAL.skippedLines();
	}

	public static String modVersion() {
		return FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse(null);
	}
}
