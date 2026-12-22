package dev.skysurveyor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.debug.CrashPickup;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.hud.HudRenderer;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.Pauses;
import dev.skysurveyor.mining.BlockWatch;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.UpgradeFeed;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.screen.MenuGuideOverlay;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.Surveyor.*;

final class Hooks {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private Hooks() {
	}

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(Hooks::tick);
		ClientLifecycleEvents.CLIENT_STARTED.register(Hooks::started);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopping());
		events();
		chat();
		polls();
		worldChanges();
		entries();
		settings();
		errors();
		slots();
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> gizmos());
		hudElements();
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> screenInit(screen));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> attackBlock(player, level, hand, pos));
		UseItemCallback.EVENT.register(Hooks::useItem);
	}

	private static void tick(Minecraft client) {
		// recorder first, then tracker
		Guard.run("recorder tick", () -> RECORDER.onTick(client));
		Guard.run("tracker tick", () -> TRACKER.onTick(client));
		Guard.run("block watch tick", () -> {
			BLOCKS.onTick(client);
			if (BLOCKS.holding()) LIVE_JOURNAL.onStillMining();
		});
		Guard.run("open journal", () -> KEYS.onTick(client));
		Guard.run("effects tick", () -> EFFECTS.onTick(client));
		Guard.run("progression tick", () -> PROGRESSION.onTick(client));
		// after effects tick
		Guard.run("ran out tick", () -> RAN_OUT.onTick(client));
		Guard.run("deployables tick", () -> DEPLOYABLES.onTick(client));
		Guard.run("ability tick", () -> ABILITY.onTick(client));
		Guard.run("pity stall tick", () -> PITY_STALL.onTick(client));
		// after deployables and ability
		Guard.run("hud tick", () -> HUD.onTick(client));
		// after hud tick
		Guard.run("goal alert tick", () -> GOAL_ALERT.onTick(client, PROGRESSION, PROGRESSION_ROWS));
		Guard.run("auto record", () -> AUTO_RECORD.onTick(client));
		Guard.run("session log", LIVE_EVENT_LOG::onTick);
		Guard.run("first run hint", () -> LIVE_JOURNAL.onTick(inMines()));
		// these two after effects
		Guard.run("journal tick", () -> LIVE_JOURNAL.tick(atSpawn(client), flaskRunning()));
		Guard.run("consumables tick", () -> MONEY.tickConsumables(runningSession(System.currentTimeMillis()), c -> EFFECTS.left(c) != null));
		Guard.run("vanguard trade menu", () -> TRADE_MENU.onTick(client));
		Guard.run("debug overlay tick", () -> DEBUG_OVERLAY.onTick(client));
		Guard.run("pending chat", () -> PATTERNS.onTick(client));
		Guard.run("fossil waypoint tick", () -> FOSSIL_WAYPOINT.tick(client));
		Guard.run("portal tick", () -> PORTAL.onTick(client));
		// after portal tick
		Guard.run("entry cooldown tick", () -> ENTRY_COOLDOWN.onTick(client, PORTAL.ownLeft() != null));
		Guard.run("corpses tick", () -> CORPSES.onTick(client));
		Guard.run("leap tick", () -> LEAP.onTick(client));
		Guard.run("entry title chat", () -> ENTRY_TITLE.tick(client));
		Guard.run("menu guide tick", () -> MenuGuideOverlay.onTick(client));
		Guard.run("error notice", () -> errorNotice(client));
		Guard.run("mining xp tick", SKILLS::onTick);
	}

	private static void started(Minecraft client) {
		Guard.run("settings + prices start", () -> startFiles(client));
		Guard.run("badges start", () -> BADGES.start(DataFolder.in(client.gameDirectory.toPath()), version()));
		Guard.run("journal start", () -> LIVE_JOURNAL.start(client));
		Guard.run("hud start", () -> HUD.start(client));
	}

	// money reads the settings on the io thread, deleteOld keeps every log until they are read
	private static void startFiles(Minecraft client) {
		Path folder = DataFolder.in(client.gameDirectory.toPath());
		long started = System.currentTimeMillis();
		LIVE_EVENT_LOG.start(folder, IO, version(), started);
		MONEY.onPriceStatus(LIVE_EVENT_LOG::onPriceStatus);
		SETTINGS.start(folder, IO);
		SETTINGS.tidyCalculator(calculator -> LIVE_JOURNAL.shaftsAllRead() ? calculator.withKnown(JOURNAL.allEntries()) : calculator);
		MONEY.start(folder, version(), () -> ProgressionList.iconIds(Upgrades.current()));
		SKILLS.start(folder, IO);
		IO.execute(() -> AUTO_RECORD.deleteOld(DataFolder.logs(folder)));
		PATTERNS.start(folder);
		IO.execute(() -> Guard.run("crash pickup", () -> {
			try {
				lastCrash = CrashPickup.check(folder, client.gameDirectory.toPath(), started);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}));
		EFFECTS.start(folder, IO::execute);
		LEAP.start(folder, IO::execute);
		PROGRESSION.start(folder, IO::execute);
		// after progression start
		UpgradeFeed.start(folder, version(), () -> client.execute(() -> Guard.run("upgrade data", PROGRESSION::upgradesChanged)));
	}

	private static void stopping() {
		// before journal close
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
		Guard.run("io close", IO::close);
	}

	private static void events() {
		// recorder before the journal
		TRACKER.addListener(RECORDER::onLiveEvent);
		TRACKER.addListener("portal event", PORTAL::onEvent);
		TRACKER.addListener("entry cooldown event", ENTRY_COOLDOWN::onEvent);
		TRACKER.addListener(LIVE_JOURNAL::onEvent);
		TRACKER.addListener("shaft event", SHAFT_EVENTS::onEvent);
		TRACKER.addListener(ENTRY_TITLE::onEvent);
		TRACKER.addListener("ability event", ABILITY::onEvent);
		TRACKER.addListener("corpses event", CORPSES::onEvent);
		TRACKER.addListener(LIVE_EVENT_LOG::onEvent);
		TRACKER.addListener(MONEY::onEvent);
		TRACKER.addListener("checks event", CHECKS::onEvent);
		TRACKER.addListener("pity stall event", PITY_STALL::onEvent);
		TRACKER.addListener("swap drill event", SWAP_DRILL::onEvent);
	}

	private static void chat() {
		TRACKER.addChatListener("vanguard trade chat", legacy -> MONEY.onTradeChat(legacy, System.currentTimeMillis()));
		TRACKER.addChatListener("entry cooldown chat", ENTRY_COOLDOWN::onChat);
		TRACKER.addChatListener("leap chat", LEAP::onChat);
		TRACKER.addChatListener("shaft event chat", legacy -> SHAFT_EVENTS.onChat(legacy, System.currentTimeMillis()));
		TRACKER.addChatListener(LIVE_JOURNAL::onChat);
		TRACKER.addChatListener("own rank", OWN_RANK::onChat);
		TRACKER.addChatListener(EFFECTS::onChat);
		TRACKER.addChatListener(ABILITY::onChat);
		TRACKER.addChatListener("deployables chat", DEPLOYABLES::onChat);
		TRACKER.addChatListener("progression chat", PROGRESSION::onChat);
		TRACKER.addChatListener(LIVE_EVENT_LOG::onChat);
		TRACKER.addActionBarListener("mining xp", legacy -> {
			long now = System.currentTimeMillis();
			Shaft shaft = TRACKER.currentShaft();
			SKILLS.onActionBar(legacy, now, runningSession(now), shaft == null ? null : shaft.enteredAt());
		});
	}

	private static void polls() {
		TRACKER.addPollListener("progression tab", PROGRESSION::onPoll);
		TRACKER.addPollListener(poll -> LIVE_JOURNAL.onTabList(poll.tab()));
		TRACKER.addPollListener("checks tab", poll -> CHECKS.onTabList(poll.tab()));
		TRACKER.addPollListener(poll -> HUD.onTabList(poll.tab()));
		TRACKER.addPollListener(EFFECTS::onPoll);
		// after effects poll
		TRACKER.addPollListener("journal effects", poll -> LIVE_JOURNAL.onEffects(EFFECTS.running()));
		TRACKER.addPollListener("pity stall tab", PITY_STALL::onPoll);
		TRACKER.addPollListener("deployables scoreboard", DEPLOYABLES::onPoll);
	}

	private static void worldChanges() {
		TRACKER.onWorldChange("portal world", PORTAL::onWorldChange);
		TRACKER.onWorldChange("leap world", LEAP::onWorldChange);
		TRACKER.onWorldChange("shaft event world", () -> SHAFT_EVENTS.onWorldChange(System.currentTimeMillis()));
		TRACKER.onWorldChangeAt(LIVE_JOURNAL::onWorldChange);
		TRACKER.onWorldChange(LIVE_EVENT_LOG::onWorldChange);
		TRACKER.onWorldChange(BLOCKS::reset);
		TRACKER.onWorldChange(PITY_STALL::onWorldChange);
		TRACKER.onWorldChange("mining xp world", SKILLS::onWorldChange);
		TRACKER.onWorldChange("swap drill world", SWAP_DRILL::onWorldChange);
		TRACKER.onWorldChange(ALERT_TITLE::clear);
		TRACKER.onWorldChange("deployables world", DEPLOYABLES::onWorldChange);
		TRACKER.onWorldChange(ABILITY::onWorldChange);
		TRACKER.onWorldChange(HUD::onWorldChange);
	}

	private static void entries() {
		LIVE_JOURNAL.addEntryListener("vanguard shaft", MONEY::onShaftLeft);
		LIVE_JOURNAL.addEntryListener(RECORDER::onLiveEntry);
		LIVE_JOURNAL.addEntryListener("mining xp shaft", SKILLS::onShaftSaved);
	}

	private static void settings() {
		SETTINGS.onChange("recorder settings", (before, after) -> RECORDER.onSettings(after));
		SETTINGS.onChange("auto record settings", AUTO_RECORD::onSettings);
		SETTINGS.onChange("settings log", LIVE_EVENT_LOG::onSettings);
	}

	private static void errors() {
		Guard.addListener(ERROR_NOTICE::onFailure);
		Guard.addListener(LIVE_EVENT_LOG::onFailure);
		// no guard, would loop
		Guard.addListener(failure -> Minecraft.getInstance().execute(() -> {
			try {
				RECORDER.onError(failure);
			} catch (RuntimeException e) {
				LOGGER.warn("Could not record an error: {}", e.toString());
			}
		}));
	}

	private static void slots() {
		RECORDER.onMark(LIVE_EVENT_LOG::onMark);
		EFFECTS.onUsed(use -> Guard.run("consumable used", () -> MONEY.used(use.consumable(), use.at(), use.splash(), runningSession(use.at()))));
		HudRenderer.look(LOOKS);
		RECORDER.particlesNear(PORTAL::near);
		LIVE_JOURNAL.onToast(HUD::showToast);
		MONEY.onElection(LIVE_JOURNAL::onElection);
	}

	private static void gizmos() {
		Guard.run("fossil waypoint", FOSSIL_WAYPOINT::render);
		Guard.run("portal waypoint", PORTAL::render);
		Guard.run("corpse waypoints", CORPSES::render);
		Guard.run("leap landing", LEAP::render);
	}

	// draw order
	private static void hudElements() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
				(graphics, delta) -> Guard.run("hud render", () -> HUD.render(graphics, delta)));
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Identifier.fromNamespaceAndPath(MOD_ID, "entry_title"),
				(graphics, delta) -> Guard.run("entry title render", () -> ENTRY_TITLE.render(graphics, HUD.layout().entryTitle)));
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Identifier.fromNamespaceAndPath(MOD_ID, "pity_stall"),
				(graphics, delta) -> Guard.run("alert title render", () -> ALERT_TITLE.render(graphics, HUD.layout().alerts)));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "debug"),
				(graphics, delta) -> Guard.run("debug overlay render", () -> DEBUG_OVERLAY.render(graphics, delta)));
	}

	// cover before the guide outline
	private static void screenInit(Screen screen) {
		Guard.run("screen log", () -> LIVE_EVENT_LOG.onScreen(screen));
		Guard.run("entry cooldown menu", () -> {
			if (!ENTRY_COOLDOWN.isMenu(screen)) return;
			ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, delta) -> Guard.run("entry cooldown cover",
					() -> ENTRY_COOLDOWN.renderCover(shown, graphics)));
		});
		Guard.run("menu guide init", () -> MenuGuideOverlay.onInit(screen));
	}

	private static InteractionResult attackBlock(Player player, Level level, InteractionHand hand, BlockPos pos) {
		if (level.isClientSide()) {
			Guard.run("tracker block hit", TRACKER::onBlockHit);
			Guard.run("block hit", LIVE_JOURNAL::onBlockHit);
			Guard.run("ability hit", ABILITY::onBlockHit);
			Guard.run("deployables hit", () -> DEPLOYABLES.onBlockHit(BlockWatch.id(level.getBlockState(pos).getBlock())));
			Guard.run("recorder block hit", () -> RECORDER.onBlockHit(pos));
			Guard.run("block watch hit", () -> BLOCKS.onAttack(level, pos));
			Guard.run("gear hit", () -> GEAR.onBlockHit(player.getItemInHand(hand)));
			Guard.run("progression hit", () -> PROGRESSION.onBlockHit(player));
		}
		return InteractionResult.PASS;
	}

	private static InteractionResult useItem(Player player, Level level, InteractionHand hand) {
		if (level.isClientSide()) {
			Guard.run("item use", EFFECTS::onUse);
			Guard.run("leap use", () -> LEAP.onUse(player, hand));
		}
		return InteractionResult.PASS;
	}

	static void blockBroken(BlockPos pos, String block, int ticks, boolean clean, List<String> gone) {
		Guard.run("recorder block break", () -> RECORDER.onBlockBreak(pos, block, ticks, clean, JOURNAL.boosting(), gone));
		Guard.run("tracker block break", () -> TRACKER.onBlockBreak(block, gone));
		Guard.run("journal block break", () -> LIVE_JOURNAL.onBlockBreak(block, ticks, clean, gone));
		Guard.run("checks block break", CHECKS::onBlockBreak);
		Guard.run("pity stall break", () -> PITY_STALL.onBreak(block));
	}

	private static void errorNotice(Minecraft client) {
		if (client.player == null) return;
		String text = ERROR_NOTICE.take();
		if (text != null) client.gui.hud.getChat().addClientSystemMessage(Component.literal(text));
	}

	private static String version() {
		return Objects.requireNonNullElse(VERSION, "dev");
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
}
