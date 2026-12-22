package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ChatScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class HowtoShots {
	static void run(ClientGameTestContext context) {
		List<String> cursor = new ArrayList<>();
		setScale(context, 4);
		context.setScreen(() -> null);
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.setScreen(() -> new ChatScreen("", false));
		context.waitTicks(5);
		shot(context, "howto-chat-0");
		String command = "/sv bug";
		for (int i = 0; i < command.length(); i++) {
			context.getInput().typeChars(String.valueOf(command.charAt(i)));
			shot(context, "howto-chat-" + (i + 1));
		}
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(60);
		parkCursor(context);
		shot(context, "howto-report");
		cursor.add("howto-report-chip " + howtoAt(context, label -> findLabel(label, "Wrong number")));
		hoverLabel(context, "Wrong number");
		shot(context, "howto-report-chip");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(60);
		shot(context, "howto-picked");
		parkCursor(context);
		shot(context, "howto-picked-plain");
		double[] save = context.computeOnClient(mc -> {
			ButtonComponent button = find(root(mc), "Save report");
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(button.x() + button.width() / 2.0) * scale, (button.y() + button.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(save[0], save[1]);
		cursor.add("howto-save " + (int) save[0] + " " + (int) save[1]);
		shot(context, "howto-save");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(60);
		shot(context, "howto-saved");
		parkCursor(context);
		try {
			java.nio.file.Path out = java.nio.file.Path.of("screenshots", "howto-cursor.txt");
			java.nio.file.Files.createDirectories(out.getParent());
			java.nio.file.Files.write(out, cursor);
		} catch (java.io.IOException e) {
			throw new AssertionError("Couldnt save the cursor spots", e);
		}
		context.setScreen(() -> null);
	}

	private static String howtoAt(ClientGameTestContext context, java.util.function.Function<UIComponent, LabelComponent> finder) {
		return context.computeOnClient(mc -> {
			LabelComponent label = finder.apply(root(mc));
			int scale = mc.getWindow().getGuiScale();
			return (int) ((label.x() + 4) * scale) + " " + (int) ((label.y() + label.height() / 2.0) * scale);
		});
	}
}
