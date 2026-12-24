package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.cosmetics.LookList;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.settings.SettingsList;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CosmeticsShots {
	private static final UUID BADGED = UUID.fromString("a50427ae-48e9-4dfa-b44e-f2814d58eda0");

	private record Someone(UUID uuid, String name, double x, double z, boolean sneaks) {
		static Someone of(String name, double x, double z, boolean sneaks) {
			return new Someone(UUID.nameUUIDFromBytes(name.getBytes()), name, x, z, sneaks);
		}
	}

	private CosmeticsShots() {}

	static void run(ClientGameTestContext context) {
		world(context);
		own(context);
		for (int scale : SCALES) settingsPage(context, scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCosmetics(CosmeticSettings.DEFAULTS)));
		setScale(context, 2);
	}

	private static void world(ClientGameTestContext context) {
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCosmetics(s.cosmetics().withOnline(true))));
		// the list of the real server comes in first
		context.waitTicks(60);
		List<Someone> players = List.of(new Someone(BADGED, "Prinses", -1.6, 3.2, false), Someone.of("TunnelRat42", 0, 3.6, true),
				Someone.of("NoTitle", 1.6, 3.2, false), Someone.of("BehindStone", 3.4, 6, false));
		List<RemotePlayer> fakes = new ArrayList<>();
		BlockPos wall = context.computeOnClient(mc -> mc.player.blockPosition().offset(3, 0, 4));
		List<BlockState> before = new ArrayList<>();
		context.runOnClient(mc -> {
			Look both = new Look(Title.SURVEYOR, Plate.GLACITE);
			Surveyor.COSMETICS.looks(new LookList(List.of(new LookList.Player(BADGED, "Prinses", both), new LookList.Player(players.get(1).uuid(), "TunnelRat42", both),
					new LookList.Player(players.get(2).uuid(), "NoTitle", new Look(Title.NONE, Plate.GLACITE)),
					new LookList.Player(players.get(3).uuid(), "BehindStone", both))));
			mc.player.setYRot(0);
			mc.player.setXRot(0);
			for (BlockPos pos : wall(wall)) {
				before.add(mc.level.getBlockState(pos));
				mc.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
			}
			PlayerTeam mvp = mc.level.getScoreboard().addPlayerTeam("sv_mvp");
			mvp.setPlayerPrefix(Component.literal("§b[MVP§a+§b] "));
			mvp.setColor(Optional.of(TeamColor.AQUA));
			for (Someone p : players) {
				RemotePlayer fake = new RemotePlayer(mc.level, new GameProfile(p.uuid(), p.name()));
				fake.setId(900_100 + fakes.size());
				fake.snapTo(mc.player.getX() + p.x(), mc.player.getY(), mc.player.getZ() + p.z(), 180, 0);
				fake.setYHeadRot(180);
				fake.setYBodyRot(180);
				if (p.sneaks()) {
					fake.setShiftKeyDown(true);
					fake.setPose(Pose.CROUCHING);
				}
				mc.level.getScoreboard().addPlayerToTeam(p.name(), mvp);
				mc.level.addEntity(fake);
				fakes.add(fake);
			}
		});
		context.waitTicks(10);
		context.takeScreenshot("cosmetics-nametags");
		context.runOnClient(mc -> {
			Scoreboard board = mc.level.getScoreboard();
			Objective health = board.addObjective("sv_health", ObjectiveCriteria.DUMMY, Component.literal("§c❤"), ObjectiveCriteria.RenderType.INTEGER, false, null);
			board.setDisplayObjective(DisplaySlot.BELOW_NAME, health);
			for (RemotePlayer fake : fakes) board.getOrCreatePlayerScore(ScoreHolder.forNameOnly(fake.getScoreboardName()), health).set(2140);
		});
		context.waitTicks(3);
		context.takeScreenshot("cosmetics-nametags-health");
		BadgeShots.chatShots(context, "-plates", SCALES);
		BadgeShots.tabShots(context, "-plates", SCALES);
		setScale(context, 2);
		drawnPlates(context, players);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCosmetics(s.cosmetics().withOnline(false))));
		context.waitTicks(3);
		context.takeScreenshot("cosmetics-nametags-off");
		context.runOnClient(mc -> {
			for (RemotePlayer fake : fakes) mc.level.removeEntity(fake.getId(), Entity.RemovalReason.DISCARDED);
			Scoreboard board = mc.level.getScoreboard();
			board.removePlayerTeam(board.getPlayerTeam("sv_mvp"));
			board.removeObjective(board.getObjective("sv_health"));
			List<BlockPos> stones = wall(wall);
			for (int i = 0; i < stones.size(); i++) mc.level.setBlock(stones.get(i), before.get(i), 3);
		});
	}

	// each one on the player in front of you and the one that sneaks, in chat and in the tab list
	private static void drawnPlates(ClientGameTestContext context, List<Someone> players) {
		for (Plate plate : Plate.values()) {
			if (plate == Plate.NONE || plate == Plate.GLACITE) continue;
			String name = "-" + plate.id.replace('_', '-');
			context.runOnClient(mc -> Surveyor.COSMETICS.looks(new LookList(List.of(new LookList.Player(BADGED, "Prinses", new Look(Title.SURVEYOR, plate)),
					new LookList.Player(players.get(1).uuid(), "TunnelRat42", new Look(Title.NONE, plate)),
					new LookList.Player(players.get(2).uuid(), "NoTitle", new Look(Title.NONE, plate)),
					new LookList.Player(players.get(3).uuid(), "BehindStone", new Look(Title.NONE, plate))))));
			// drawn on another thread
			context.waitTicks(60);
			context.takeScreenshot("cosmetics-nametags" + name);
			BadgeShots.chatShots(context, name, SCALES);
			BadgeShots.tabShots(context, name, SCALES);
			setScale(context, 2);
		}
	}

	private static void own(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withCosmetics(s.cosmetics().withOnline(true).onServer(new Look(Title.SURVEYOR, Plate.SURVEYOR), mc.player.getUUID(), System.currentTimeMillis())));
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.player.setXRot(0);
		});
		context.waitTicks(5);
		context.takeScreenshot("cosmetics-own-off");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCosmetics(s.cosmetics().withOwnTag(true))));
		context.waitTicks(60);
		context.takeScreenshot("cosmetics-own");
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.waitTicks(5);
		context.takeScreenshot("cosmetics-own-inventory");
		context.setScreen(() -> null);
		context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private static List<BlockPos> wall(BlockPos from) {
		List<BlockPos> blocks = new ArrayList<>();
		for (int x = 0; x < 3; x++) {
			for (int y = 0; y < 5; y++) blocks.add(from.offset(x, y, 0));
		}
		return blocks;
	}

	private static void settingsPage(ClientGameTestContext context, int scale) {
		setScale(context, scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCosmetics(CosmeticSettings.DEFAULTS)));
		openSettings(context, "Cosmetics");
		context.takeScreenshot("cosmetics-settings-off-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCosmetics(s.cosmetics().withOnline(true).withTitle(Title.SURVEYOR).withPlate(Plate.SURVEYOR))));
		openSettings(context, SettingsList.YOUR_PLATE);
		context.waitTicks(80);
		context.takeScreenshot("cosmetics-settings-plate-scale" + scale);
		openSettings(context, SettingsList.DELETE_MY_DATA);
		context.takeScreenshot("cosmetics-settings-delete-scale" + scale);
		context.setScreen(() -> null);
	}
}
