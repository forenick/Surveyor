package dev.skysurveyor.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import org.lwjgl.sdl.SDLMouse;

public final class GametestCompat {
	public static final String VSYNC_MODE = "Lcom/mojang/renderpearl/api/device/GpuSurface$PresentMode;"
			+ "getSupportedVsyncMode(Ljava/util/Collection;Z)Lcom/mojang/renderpearl/api/device/GpuSurface$PresentMode;";

	private GametestCompat() {
	}

	static void sendVelocity(ServerPlayer player) {
		player.syncVelocity = true;
	}

	static void moveCursor(Minecraft mc, double x, double y) {
		SDLMouse.SDL_WarpMouseInWindow(mc.getWindow().handle(), (float) x, (float) y);
	}
}
