package dev.skysurveyor.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import org.lwjgl.glfw.GLFW;

public final class GametestCompat {
	public static final String VSYNC_MODE = "Lcom/mojang/blaze3d/systems/GpuSurface$PresentMode;"
			+ "getSupportedVsyncMode(Ljava/util/Collection;Z)Lcom/mojang/blaze3d/systems/GpuSurface$PresentMode;";

	private GametestCompat() {
	}

	static void sendVelocity(ServerPlayer player) {
		player.hurtMarked = true;
	}

	static void moveCursor(Minecraft mc, double x, double y) {
		GLFW.glfwSetCursorPos(mc.getWindow().handle(), x, y);
	}
}
