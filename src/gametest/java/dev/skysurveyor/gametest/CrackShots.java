package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.state.level.BlockBreakingRenderState;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.MiningSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CrackShots {
	private static final String GEM = "setblock 0 201 2 minecraft:lime_stained_glass";
	private static final String GONE = "setblock 0 201 2 minecraft:air";
	private static final int MINE_TICKS = 20;

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		setScale(context, 2);
		context.setScreen(() -> null);
		TestServerContext server = world.getServer();
		GameSpeed.inWorld(true);
		server.runCommand("time set noon");
		server.runCommand("fill -4 199 -4 4 199 4 minecraft:smooth_stone");
		server.runCommand("gamemode survival @a");
		// like on Hypixel: the client can't break it, the server takes it away
		server.runCommand("attribute @p minecraft:block_break_speed base set 0");
		server.runCommand("tp @a 0.5 200 0.5 0 0");
		context.runOnClient(mc -> {
			PlayerInfo area = new PlayerInfo(new GameProfile(UUID.nameUUIDFromBytes("area".getBytes()), "!area"), false);
			area.setTabListDisplayName(Component.literal("§b§lArea: §7Dwarven Mines"));
			BadgeShots.tabEntries(mc, "playerInfoMap", Map.class).put(area.getProfile().id(), area);
			BadgeShots.tabEntries(mc, "listedPlayers", Set.class).add(area);
		});
		context.waitFor(mc -> Surveyor.TRACKER.inMiningArea(), 100);
		grabMouse(context, true);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withSmoothCracks(false))));
		for (int i = 0; i < 5; i++) {
			hold(context, server, MINE_TICKS);
			if (!cracks(context).isEmpty()) throw new AssertionError("A crack with the setting off");
			let(context, server);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withSmoothCracks(true))));
		hold(context, server, 3);
		early(context, server);
		hold(context, server, MINE_TICKS / 2);
		List<BlockBreakingRenderState> half = cracks(context);
		if (half.size() != 1 || half.getFirst().progress() < 3 || half.getFirst().progress() > 7) throw new AssertionError("Not half cracked: " + half);
		context.takeScreenshot("cracks-half-scale2");
		let(context, server);
		if (!cracks(context).isEmpty()) throw new AssertionError("A crack stayed after the block went");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(MiningSettings.DEFAULTS)));
		server.runCommand("attribute @p minecraft:block_break_speed base reset");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -4 199 -4 4 199 4 minecraft:air");
		grabMouse(context, false);
		GameSpeed.inWorld(false);
	}

	private static void early(ClientGameTestContext context, TestServerContext server) {
		List<BlockBreakingRenderState> first = cracks(context);
		if (first.size() != 1 || first.getFirst().progress() > 3) throw new AssertionError("No crack right after the first hit: " + first);
		context.takeScreenshot("cracks-first-scale2");
		let(context, server);
	}

	// the hidden window never gets the mouse, and without it the game stops mining after one tick
	private static void grabMouse(ClientGameTestContext context, boolean grabbed) {
		context.runOnClient(mc -> {
			try {
				Field field = MouseHandler.class.getDeclaredField("mouseGrabbed");
				field.setAccessible(true);
				field.setBoolean(mc.mouseHandler, grabbed);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	private static void hold(ClientGameTestContext context, TestServerContext server, int ticks) {
		server.runCommand(GEM);
		context.waitTicks(5);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(ticks);
	}

	private static void let(ClientGameTestContext context, TestServerContext server) {
		server.runCommand(GONE);
		context.waitTicks(3);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
	}

	private static List<BlockBreakingRenderState> cracks(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			List<BlockBreakingRenderState> states = new ArrayList<>();
			Surveyor.CRACKS.draw(mc.level, states);
			return states;
		});
	}
}
