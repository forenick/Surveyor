package dev.skysurveyor.gametest;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.LooksSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class RuneShots {
	private static final int OTHER = 900_100;
	private static final String SNOWFLAKE = " {Tags:[\"rune\"],item:{id:\"minecraft:leather_boots\",count:1,components:"
			+ "{\"minecraft:item_model\":\"hypixel_skyblock:item/cosmetic/taylor/winter26/snowflake_large3\"}}}";

	// the test game has no Hypixel pack, so a snowflake is a purple missing model here
	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		setScale(context, 2);
		context.setScreen(() -> null);
		TestServerContext server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -12 199 -6 12 199 12 minecraft:smooth_stone");
		server.runCommand("tp @a 0.5 200 0.5 0 55");
		context.waitTicks(15);
		snowflakes(context, server);
		hidden(context, 0, "the setting is off");
		context.takeScreenshot("rune-shown-scale2");

		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(s.looks().withHideSnowrider(true))));
		server.runCommand("kill @e[tag=rune]");
		context.waitTicks(40);
		snowflakes(context, server);
		hidden(context, 1, "only your own goes");
		context.takeScreenshot("rune-hidden-scale2");

		server.runCommand("tp @a 0.5 200 -2 0 55");
		context.waitTicks(10);
		hidden(context, 1, "yours stays hidden when you walk off");
		context.takeScreenshot("rune-hidden-walked-scale2");

		context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(5);
		hidden(context, 0, "it shows in F5");
		context.takeScreenshot("rune-f5-scale2");

		context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("kill @e[tag=rune]");
		someoneClose(context, server);
		server.runCommand("fill -12 199 -6 12 199 12 minecraft:air");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(LooksSettings.DEFAULTS)));
	}

	private static void someoneClose(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @a 0.5 200 0.5 0 55");
		context.waitTicks(10);
		context.runOnClient(mc -> {
			RemotePlayer other = new RemotePlayer(mc.level, new GameProfile(UUID.nameUUIDFromBytes("rat".getBytes()), "TunnelRat42"));
			other.setId(OTHER);
			other.snapTo(0.5, 200, 1.5, 180, 0);
			mc.level.addEntity(other);
		});
		server.runCommand("summon minecraft:item_display 0.5 200.1 1.5" + SNOWFLAKE);
		context.waitTicks(5);
		hidden(context, 0, "someone standing on you keeps their rune");
		dust(context, 0xE5F9FF, 0, true, "your ring");
		dust(context, 0xE5F9FF, 1.5, false, "the ring of someone close");
		dust(context, 0xE5F9FF, 0.9, false, "the part of their ring at your feet");
		dust(context, 0xFF0000, 0, false, "dust to another colour");
		server.runCommand("kill @e[tag=rune]");
		context.runOnClient(mc -> mc.level.removeEntity(OTHER, Entity.RemovalReason.DISCARDED));
	}

	private static void dust(ClientGameTestContext context, int to, double z, boolean expected, String what) {
		boolean hides = context.computeOnClient(mc -> Surveyor.SNOWRIDER.hides(new DustColorTransitionOptions(0x56A6E4, to, 1), 0.5, 200.1, z));
		if (hides != expected) throw new AssertionError(what + (hides ? " is hidden" : " shows"));
	}

	private static void snowflakes(ClientGameTestContext context, TestServerContext server) {
		for (String at : new String[] { "0.5 200.1 0.5", "0.5 200.1 4.5" }) {
			server.runCommand("summon minecraft:item_display " + at + SNOWFLAKE);
			for (int i = 0; i < 8; i++) {
				String[] xyz = at.split(" ");
				double angle = Math.PI * i / 4;
				server.runCommand("particle minecraft:dust_color_transition{from_color:5678820,to_color:15071743,scale:1} "
						+ (Double.parseDouble(xyz[0]) + 0.75 * Math.cos(angle)) + " 200.1 " + (Double.parseDouble(xyz[2]) + 0.75 * Math.sin(angle)));
			}
		}
		context.waitTicks(5);
	}

	private static void hidden(ClientGameTestContext context, int expected, String what) {
		long hidden = context.computeOnClient(mc -> {
			long count = 0;
			for (var entity : mc.level.entitiesForRendering()) {
				if (entity instanceof ItemDisplay display && Surveyor.SNOWRIDER.hides(display)) count++;
			}
			return count;
		});
		if (hidden != expected) throw new AssertionError(what + ": " + hidden + " snowflakes hidden, not " + expected);
	}
}
