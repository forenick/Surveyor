package dev.skysurveyor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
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

import dev.skysurveyor.data.IconRules;
import dev.skysurveyor.debug.CrashPickup;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.hud.HudRenderer;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.Pauses;
import dev.skysurveyor.mining.BlockWatch;
import dev.skysurveyor.progression.HotmTree;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.UpgradeFeed;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.screen.MenuGuideOverlay;
import dev.skysurveyor.screen.OrdersPanel;
import dev.skysurveyor.screen.ScreenLook;
import dev.skysurveyor.screen.SellPanel;
import dev.skysurveyor.settings.WearSettings;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.FrameTimes;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.Surveyor.*;

final class Hooks {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");

	private Hooks() {
	}

	static void register() {
		if (WearSettings.ON) WEAR.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> FRAMES.time(FrameTimes.Part.TICKS, () -> tick(client)));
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
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
			Minecraft client = Minecraft.getInstance();
			FRAMES.frame(System.nanoTime(), client.gui.screen() == null && client.gui.overlay() == null);
			FRAMES.time(FrameTimes.Part.WAYPOINTS, Hooks::gizmos);
		});
		hudElements();
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> screenInit(screen));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> attackBlock(player, level, hand, pos));
		UseItemCallback.EVENT.register(Hooks::useItem);
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> Guard.run("sell tooltip", () -> SellPanel.tooltip(stack, lines)));
	}

	private static void tick(Minecraft client) {
		// the recorder writes a line before the tracker reads it, so a log has it above the live events it caused
		Guard.run("recorder tick", () -> RECORDER.onTick(client));
		Guard.run("tracker tick", () -> TRACKER.onTick(client));
		Guard.run("block watch tick", () -> {
			BLOCKS.onTick(client);
			if (BLOCKS.holding()) LIVE_JOURNAL.onStillMining();
			else CRACKS.onRelease();
		});
		Guard.run("open journal", () -> KEYS.onTick(client));
		Guard.run("effects tick", () -> EFFECTS.onTick(client));
		Guard.run("progression tick", () -> PROGRESSION.onTick(client));
		// also with the page closed: a plan follows the levels bought in the game
		Guard.run("hotm plans tick", HOTM_PLANS::onTick);
		Guard.run("sack book tick", () -> SACKS.onTick(client));
		Guard.run("ran out tick", () -> RAN_OUT.onTick(client));
		Guard.run("deployables tick", () -> DEPLOYABLES.onTick(client));
		Guard.run("ability tick", () -> ABILITY.onTick(client));
		Guard.run("pity stall tick", () -> PITY_STALL.onTick(client));
		Guard.run("hud tick", () -> HUD.onTick(client));
		Guard.run("goal alert tick", () -> GOAL_ALERT.onTick(client, PROGRESSION, PROGRESSION_ROWS));
		Guard.run("auto record", () -> AUTO_RECORD.onTick(client));
		Guard.run("session log", LIVE_EVENT_LOG::onTick);
		Guard.run("first run hint", () -> LIVE_JOURNAL.onTick(inMines(), TRACKER.inMiningPlace()));
		Guard.run("journal tick", () -> LIVE_JOURNAL.tick(atSpawn(client), flaskRunning()));
		Guard.run("consumables tick", () -> MONEY.tickConsumables(runningSession(System.currentTimeMillis()), c -> EFFECTS.left(c) != null));
		Guard.run("vanguard trade menu", () -> TRADE_MENU.onTick(client));
		Guard.run("rng meter menu", () -> METER_MENU.onTick(client));
		Guard.run("rng meter alert", METER::onTick);
		Guard.run("debug overlay tick", () -> DEBUG_OVERLAY.onTick(client));
		Guard.run("pending chat", () -> PATTERNS.onTick(client));
		Guard.run("fossil waypoint tick", () -> FOSSIL_WAYPOINT.tick(client));
		Guard.run("portal tick", () -> PORTAL.onTick(client));
		Guard.run("far tick", () -> FAR.onTick(client));
		Guard.run("entry cooldown tick", () -> ENTRY_COOLDOWN.onTick(client, PORTAL.ownLeft() != null));
		Guard.run("corpses tick", () -> CORPSES.onTick(client));
		Guard.run("leap tick", () -> LEAP.onTick(client));
		Guard.run("entry title chat", () -> ENTRY_TITLE.tick(client));
		Guard.run("menu guide tick", () -> MenuGuideOverlay.onTick(client));
		Guard.run("sell plan tick", () -> SellPanel.onTick(client));
		Guard.run("hotm outline tick", () -> HOTM_MENU.onTick(client));
		Guard.run("error notice", () -> errorNotice(client));
		Guard.run("mining xp tick", SKILLS::onTick);
		Guard.run("cosmetics tick", COSMETICS::onTick);
		Guard.run("wear tick", WEAR::onTick);
	}

	private static void started(Minecraft client) {
		Guard.run("settings + prices start", () -> startFiles(client));
		Guard.run("badges start", () -> BADGES.start(DataFolder.in(client.gameDirectory.toPath()), version()));
		Guard.run("cosmetics start", COSMETICS::start);
		Guard.run("changelog start", () -> CHANGELOG.start(DataFolder.in(client.gameDirectory.toPath())));
		Guard.run("journal start", () -> LIVE_JOURNAL.start(client));
		Guard.run("hud start", () -> HUD.start(client));
	}

	// MONEY.start reads config.json on the io thread and needs SETTINGS.start for it
	// deleteOld queues behind that read, before it every old log would be kept
	private static void startFiles(Minecraft client) {
		Path folder = DataFolder.in(client.gameDirectory.toPath());
		long started = System.currentTimeMillis();
		LIVE_EVENT_LOG.start(folder, IO, version(), started);
		MONEY.onPriceStatus(LIVE_EVENT_LOG::onPriceStatus);
		SETTINGS.start(folder, IO);
		SETTINGS.tidyCalculator(calculator -> LIVE_JOURNAL.shaftsAllRead() ? calculator.withKnown(JOURNAL.allEntries()) : calculator);
		MONEY.start(folder, version(), () -> ProgressionList.iconIds(Upgrades.current()));
		SKILLS.start(folder, IO);
		COLEWEIGHT.start(folder, version());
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
		SACKS.start(folder, IO::execute);
		// the first HOTM menu and sell panel would read them while the game draws
		IO.execute(HotmTree::defaults);
		IO.execute(IconRules::defaults);
		HOTM_PLANS.start(folder, IO::execute);
		UpgradeFeed.start(folder, version(), () -> client.execute(() -> Guard.run("upgrade data", PROGRESSION::upgradesChanged)));
	}

	private static void stopping() {
		// quitting ends the shaft you are in, and the game log and journal have to be open to save it
		Guard.run("quit", TRACKER::onQuit);
		Guard.run("cosmetics close", COSMETICS::close);
		Guard.run("coleweight close", COLEWEIGHT::close);
		Guard.run("wear close", WEAR::close);
		Guard.run("recorder stop", () -> RECORDER.stop(true));
		Guard.run("journal close", LIVE_JOURNAL::close);
		Guard.run("hud close", HUD::close);
		Guard.run("guide close", GUIDE::close);
		Guard.run("progression rows close", PROGRESSION_ROWS::close);
		// these queue a last save on the io thread, and money stops a download it would wait for
		Guard.run("effects close", EFFECTS::close);
		Guard.run("progression close", PROGRESSION::close);
		Guard.run("sack book close", SACKS::close);
		Guard.run("hotm plans close", HOTM_PLANS::close);
		Guard.run("skills close", SKILLS::close);
		Guard.run("money close", MONEY::close);
		Guard.run("io close", IO::close);
	}

	private static void events() {
		// the journal makes the recorder write live_entry, and that line belongs below the event it came from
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
		TRACKER.addListener("rng meter event", METER::onEvent);
		TRACKER.addListener("sack book event", SACKS::onEvent);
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
		TRACKER.addChatListener("sack book chat", SACKS::onChat);
		TRACKER.addChatListener("rng meter chat", METER::onChat);
		TRACKER.addChatListener("party chat", FAR::onChat);
		TRACKER.addChatListener(LIVE_EVENT_LOG::onChat);
		TRACKER.addActionBarListener("mining xp", legacy -> {
			long now = System.currentTimeMillis();
			Shaft shaft = TRACKER.currentShaft();
			SKILLS.onActionBar(legacy, now, runningSession(now), shaft == null ? null : shaft.enteredAt());
		});
	}

	private static void polls() {
		TRACKER.addPollListener("progression tab", PROGRESSION::onPoll);
		TRACKER.addPollListener("party tab", FAR::onPoll);
		TRACKER.addPollListener(poll -> LIVE_JOURNAL.onTabList(poll.tab()));
		TRACKER.addPollListener("checks tab", poll -> CHECKS.onTabList(poll.tab()));
		TRACKER.addPollListener(poll -> HUD.onTabList(poll.tab()));
		TRACKER.addPollListener(EFFECTS::onPoll);
		// EFFECTS reads this tab list first, else breaks are saved with the effects of the poll before
		TRACKER.addPollListener("journal effects", poll -> LIVE_JOURNAL.onEffects(EFFECTS.running()));
		TRACKER.addPollListener("pity stall tab", PITY_STALL::onPoll);
		TRACKER.addPollListener("powder tab", poll -> SKILLS.onTab(poll.tab(), poll.at(), runningSession(poll.at()), TRACKER.currentShaft()));
		TRACKER.addPollListener("deployables scoreboard", DEPLOYABLES::onPoll);
	}

	private static void worldChanges() {
		TRACKER.onWorldChange("portal world", PORTAL::onWorldChange);
		TRACKER.onWorldChange("far world", FAR::onWorldChange);
		TRACKER.onWorldChange("leap world", LEAP::onWorldChange);
		TRACKER.onWorldChange("shaft event world", () -> SHAFT_EVENTS.onWorldChange(System.currentTimeMillis()));
		TRACKER.onWorldChangeAt(LIVE_JOURNAL::onWorldChange);
		TRACKER.onWorldChange(LIVE_EVENT_LOG::onWorldChange);
		TRACKER.onWorldChange(BLOCKS::reset);
		TRACKER.onWorldChange("block cracks world", CRACKS::onWorldChange);
		TRACKER.onWorldChange("sack book world", SACKS::onWorldChange);
		TRACKER.onWorldChange("rng meter world", METER::onWorldChange);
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
		// errors come from any thread, the recorder lives on the client thread
		// no Guard inside: a failure there would come straight back to this listener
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
		ScreenLook.of(() -> SETTINGS.get().looks());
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

	// the later one lands next to the vanilla element: debug draws over the HUD, the entry title over alerts
	private static void hudElements() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
				(graphics, delta) -> FRAMES.time(FrameTimes.Part.HUD, () -> Guard.run("hud render", () -> HUD.render(graphics, delta))));
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Identifier.fromNamespaceAndPath(MOD_ID, "entry_title"),
				(graphics, delta) -> Guard.run("entry title render", () -> ENTRY_TITLE.render(graphics, HUD.layout().entryTitle)));
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Identifier.fromNamespaceAndPath(MOD_ID, "pity_stall"),
				(graphics, delta) -> Guard.run("alert title render", () -> ALERT_TITLE.render(graphics, HUD.layout().alerts)));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "debug"),
				(graphics, delta) -> Guard.run("debug overlay render", () -> DEBUG_OVERLAY.render(graphics, delta)));
	}

	private static void screenInit(Screen screen) {
		Guard.run("screen log", () -> LIVE_EVENT_LOG.onScreen(screen));
		Guard.run("entry cooldown menu", () -> {
			if (!ENTRY_COOLDOWN.isMenu(screen)) return;
			ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, delta) -> Guard.run("entry cooldown cover",
					() -> ENTRY_COOLDOWN.renderCover(shown, graphics)));
		});
		Guard.run("menu guide init", () -> MenuGuideOverlay.onInit(screen));
		Guard.run("sell panel init", () -> SellPanel.onInit(screen));
		Guard.run("orders panel init", () -> OrdersPanel.onInit(screen));
		Guard.run("hotm outline init", () -> HOTM_MENU.onInit(screen));
	}

	// always PASS here and in useItem, anything else changes what the player's own click does
	private static InteractionResult attackBlock(Player player, Level level, InteractionHand hand, BlockPos pos) {
		if (level.isClientSide()) {
			Guard.run("tracker block hit", TRACKER::onBlockHit);
			Guard.run("block hit", LIVE_JOURNAL::onBlockHit);
			Guard.run("ability hit", ABILITY::onBlockHit);
			Guard.run("deployables hit", () -> DEPLOYABLES.onBlockHit(BlockWatch.id(level.getBlockState(pos).getBlock())));
			Guard.run("recorder block hit", () -> RECORDER.onBlockHit(pos));
			Guard.run("auto record hit", AUTO_RECORD::onBlockHit);
			Guard.run("block watch hit", () -> BLOCKS.onAttack(level, pos));
			Guard.run("block cracks hit", () -> CRACKS.onHit(level, pos, JOURNAL.boosting()));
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
		Guard.run("block cracks break", () -> CRACKS.onBreak(pos));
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
