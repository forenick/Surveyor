package dev.skysurveyor.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.Display.ItemDisplay;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.LooksSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class RuneShots {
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
		server.runCommand("fill -12 199 -6 12 199 12 minecraft:air");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(LooksSettings.DEFAULTS)));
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
