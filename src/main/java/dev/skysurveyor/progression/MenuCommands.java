package dev.skysurveyor.progression;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.sell.SellGo;

// only sender, one command per click
public final class MenuCommands {
	private static final MenuGate GATE = new MenuGate();
	private static final boolean OFF = Boolean.getBoolean("skysurveyor.gametest");

	private MenuCommands() {
	}

	public static boolean canOpen(Menu menu) {
		return menu.confirmed && menu.read && !OFF && Surveyor.EFFECTS.onSkyblock();
	}

	public static boolean open(Menu menu) {
		Minecraft client = Minecraft.getInstance();
		ClientPacketListener connection = client.getConnection();
		if (OFF || connection == null || client.player == null) return false;
		boolean container = client.gui.screen() instanceof AbstractContainerScreen<?>;
		if (GATE.check(menu, Surveyor.EFFECTS.onSkyblock(), container, System.currentTimeMillis()) != null) return false;
		return send(connection, menu.command());
	}

	public static boolean open(SellGo.Go go) {
		Minecraft client = Minecraft.getInstance();
		ClientPacketListener connection = client.getConnection();
		if (OFF || go == null || connection == null || client.player == null || !Surveyor.EFFECTS.onSkyblock()) return false;
		if (!GATE.gap(System.currentTimeMillis())) return false;
		return send(connection, go.command());
	}

	private static boolean send(ClientPacketListener connection, String command) {
		connection.sendCommand(command);
		return true;
	}
}
