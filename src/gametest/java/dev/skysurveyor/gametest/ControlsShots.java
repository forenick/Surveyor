package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.Arrays;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;

import dev.skysurveyor.recorder.MarkKey;

import static dev.skysurveyor.gametest.ShotKit.*;

final class ControlsShots {
	static void run(ClientGameTestContext context) {
		setScale(context, 2);
		context.setScreen(() -> new KeyBindsScreen(null, Minecraft.getInstance().options));
		context.waitTicks(10);
		boolean mark = context.computeOnClient(mc -> {
			try {
				Field field = KeyBindsScreen.class.getDeclaredField("keyBindsList");
				field.setAccessible(true);
				KeyBindsList keys = (KeyBindsList) field.get(mc.gui.screen());
				keys.setScrollAmount(keys.maxScrollAmount());
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
			return Arrays.stream(mc.options.keyMappings).anyMatch(key -> key.getName().equals(MarkKey.NAME));
		});
		context.waitTicks(5);
		context.takeScreenshot("controls-scale2");
		System.out.println("[shots] mark key in controls: " + mark);
	}
}
