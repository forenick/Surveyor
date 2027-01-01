package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.MiningSettings;
import dev.skysurveyor.settings.MiningSettings.BreakStyle;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CrackShots {
	private static final String GEM = "setblock 0 201 2 minecraft:lime_stained_glass";
	private static final String GONE = "setblock 0 201 2 minecraft:air";
	private static final int MINE_TICKS = 20;
	private static final List<String> GEMS = List.of("red", "purple", "lime", "light_blue", "orange", "yellow", "magenta", "white", "blue", "brown", "green", "black");
	private static final List<String> SHAPES = List.of("stone", "clay", "packed_ice", "cobblestone_stairs", "smooth_red_sandstone", "terracotta", "brown_terracotta",
			"lime_stained_glass_pane", "lime_stained_glass_pane[north=true,south=true]", "lime_stained_glass_pane[north=true,east=true]",
			"lime_stained_glass_pane[north=true,east=true,south=true,west=true]", "infested_cobblestone");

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
		area(context, "Dwarven Mines");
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
		styles(context, server);
		gallery(context, server);
		closeUp(context, server);
		inShaft(context);
		for (BreakStyle style : List.of(BreakStyle.CRACKS, BreakStyle.RING)) {
			pick(context, style);
			SettingsPageShots.open(context, "Smooth breaking animation");
			shot(context, "ui-settings-break-" + name(style) + "-scale2");
		}
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(MiningSettings.DEFAULTS)));
		server.runCommand("attribute @p minecraft:block_break_speed base reset");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -4 199 -4 4 199 4 minecraft:air");
		grabMouse(context, false);
		GameSpeed.inWorld(false);
	}

	private static void styles(ClientGameTestContext context, TestServerContext server) {
		for (BreakStyle style : BreakStyle.values()) {
			if (style == BreakStyle.CRACKS) continue;
			pick(context, style);
			hold(context, server, MINE_TICKS / 2);
			if (!cracks(context).isEmpty()) throw new AssertionError("The game's crack is drawn too with " + style);
			worldShot(context, "break-mining-" + name(style) + "-scale2");
			let(context, server);
		}
	}

	// gem glass, panes, the same colours without glass, and stone, all at three stages of Hypixel's own crack
	private static void gallery(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("fill -12 199 -4 12 212 12 minecraft:air");
		server.runCommand("fill -12 199 -4 12 199 12 minecraft:smooth_stone");
		server.runCommand("fill -12 200 12 12 212 12 minecraft:smooth_stone");
		List<BlockPos> blocks = new ArrayList<>();
		for (int i = 0; i < GEMS.size(); i++) {
			int x = 11 - i * 2;
			String gem = GEMS.get(i);
			set(server, blocks, x, 200, 8, gem + "_stained_glass");
			set(server, blocks, x, 202, 8, gem + "_stained_glass_pane[east=true,west=true]");
			set(server, blocks, x, 204, 8, gem + "_concrete");
		}
		for (int i = 0; i < SHAPES.size(); i++) set(server, blocks, 11 - i * 2, 206, 8, SHAPES.get(i));
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a 0.5 202.5 -3 0 0");
		shoot(context, server, blocks, "break", 2, 6, 9);
		context.runOnClient(mc -> mc.options.improvedTransparency().set(true));
		shoot(context, server, blocks, "break-transparency", 6);
		context.runOnClient(mc -> mc.options.improvedTransparency().set(false));
	}

	// a block and panes joined like in a vein, from above and from the side
	private static void closeUp(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("fill -12 200 -4 12 212 11 minecraft:air");
		List<BlockPos> blocks = new ArrayList<>();
		set(server, blocks, 2, 200, 3, "lime_stained_glass");
		set(server, blocks, 1, 200, 3, "lime_stained_glass_pane[east=true,west=true]");
		set(server, blocks, 0, 200, 3, "lime_stained_glass_pane[east=true,west=true,north=true]");
		set(server, blocks, -1, 200, 3, "purple_stained_glass");
		set(server, blocks, 0, 200, 2, "lime_stained_glass_pane[south=true]");
		context.waitTicks(5);
		context.runOnClient(mc -> mc.gui.hud.toggle());
		for (String[] view : new String[][] {{"above", "2.2 200.7 0.7 23 41"}, {"side", "3.4 199.3 1.2 47 16"}}) {
			server.runCommand("tp @a " + view[1]);
			context.waitTicks(10);
			shoot(context, server, blocks, "break-close-" + view[0], 6);
		}
		context.runOnClient(mc -> mc.gui.hud.toggle());
		server.runCommand("fill -12 199 -4 12 212 12 minecraft:air");
		server.runCommand("gamemode survival @a");
	}

	private static void shoot(ClientGameTestContext context, TestServerContext server, List<BlockPos> blocks, String shot, int... stages) {
		context.waitTicks(10);
		context.runOnClient(mc -> blocks.forEach(pos -> Surveyor.CRACKS.onHit(mc.level, pos, false)));
		for (int stage : stages) {
			server.runOnServer(game -> {
				for (int i = 0; i < blocks.size(); i++) {
					ClientboundBlockDestructionPacket crack = new ClientboundBlockDestructionPacket(5_000 + i, blocks.get(i), stage);
					game.getPlayerList().getPlayers().forEach(player -> player.connection.send(crack));
				}
			});
			for (BreakStyle style : BreakStyle.values()) {
				pick(context, style);
				context.waitTicks(5);
				worldShot(context, shot + "-" + name(style) + "-" + stage + "-scale2");
			}
		}
	}

	// the tab list says Mineshaft there, not Dwarven Mines
	private static void inShaft(ClientGameTestContext context) {
		area(context, "Mineshaft");
		context.waitFor(mc -> Surveyor.TRACKER.currentShaft() != null && !Surveyor.TRACKER.inMiningArea(), 100);
		context.runOnClient(mc -> {
			BlockPos pos = new BlockPos(0, 200, 0);
			Surveyor.CRACKS.onHit(mc.level, pos, false);
			List<BlockBreakingRenderState> states = new ArrayList<>(List.of(new BlockBreakingRenderState(pos, mc.level.getBlockState(pos), 4)));
			Surveyor.CRACKS.draw(mc.level, states);
			if (!states.isEmpty()) throw new AssertionError("No break style in a shaft");
			Surveyor.CRACKS.onWorldChange();
		});
		area(context, "Dwarven Mines");
	}

	private static void area(ClientGameTestContext context, String name) {
		context.runOnClient(mc -> {
			PlayerInfo area = new PlayerInfo(new GameProfile(UUID.nameUUIDFromBytes("area".getBytes()), "!area"), false);
			area.setTabListDisplayName(Component.literal("§b§lArea: §7" + name));
			BadgeShots.tabEntries(mc, "playerInfoMap", Map.class).put(area.getProfile().id(), area);
			Set<PlayerInfo> listed = BadgeShots.tabEntries(mc, "listedPlayers", Set.class);
			listed.removeIf(info -> info.getProfile().id().equals(area.getProfile().id()));
			listed.add(area);
		});
	}

	private static void pick(ClientGameTestContext context, BreakStyle style) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withBreakStyle(style))));
	}

	private static String name(BreakStyle style) {
		return style.name().toLowerCase(Locale.ROOT);
	}

	private static void set(TestServerContext server, List<BlockPos> blocks, int x, int y, int z, String block) {
		server.runCommand("setblock " + x + " " + y + " " + z + " minecraft:" + block);
		blocks.add(new BlockPos(x, y, z));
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
