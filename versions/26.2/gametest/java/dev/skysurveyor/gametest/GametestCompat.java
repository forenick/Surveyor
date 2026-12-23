package dev.skysurveyor.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import org.lwjgl.glfw.GLFW;

final class GametestCompat {
	private GametestCompat() {
	}

	static void sendVelocity(ServerPlayer player) {
		player.hurtMarked = true;
	}

	static void moveCursor(Minecraft mc, double x, double y) {
		GLFW.glfwSetCursorPos(mc.getWindow().handle(), x, y);
	}
}
