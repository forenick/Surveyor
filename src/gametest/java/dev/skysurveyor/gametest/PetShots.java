package dev.skysurveyor.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.WearSettings;
import dev.skysurveyor.wear.Gem;

// your pet while you run, jump, climb and stand still
final class PetShots {
	private static final String HERE = "execute as @p at @s run ";

	private PetShots() {}

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			mc.player.setYRot(0);
			mc.player.setXRot(18);
		});
		for (int height = 0; height < 3; height++) {
			world.getServer().runCommand(HERE + "fill ~-4 ~" + height + " ~" + (12 + height * 3) + " ~4 ~" + height + " ~40 minecraft:stone");
		}
		for (String pet : new String[] {"shaftcat", "penguin", "canary"}) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWear(new WearSettings("none", "none", pet, "none", "none", Gem.AMETHYST, false))));
			context.waitTicks(25);
			double start = context.computeOnClient(mc -> mc.player.getZ());
			walk(context, pet);
			world.getServer().runCommand(HERE + "tp @s ~ ~-3 ~-" + context.computeOnClient(mc -> Math.round(mc.player.getZ() - start)));
			context.waitTicks(30);
		}
		context.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.player.setXRot(0);
			Surveyor.SETTINGS.change(s -> s.withWear(WearSettings.DEFAULTS));
		});
	}

	private static void walk(ClientGameTestContext context, String pet) {
		context.takeScreenshot("pets-" + pet + "-stands");
		context.getInput().holdControl();
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(20);
		context.takeScreenshot("pets-" + pet + "-runs");
		context.getInput().holdKey(options -> options.keyJump);
		for (int i = 1; i <= 10; i++) {
			context.waitTicks(6);
			context.takeScreenshot("pets-" + pet + "-jumps-" + i);
		}
		context.getInput().releaseKey(options -> options.keyJump);
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseControl();
		context.waitTicks(12);
		context.takeScreenshot("pets-" + pet + "-stops");
		context.waitTicks(80);
		context.takeScreenshot("pets-" + pet + "-waits");
	}
}
