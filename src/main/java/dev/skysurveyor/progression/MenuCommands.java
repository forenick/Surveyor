package dev.skysurveyor.progression;

import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;

import dev.skysurveyor.sell.SellGo;

// the only place that sends anything to Hypixel: one command from a fixed list per click on a button or row,
// never from a key, a timer or a retry, and never a click inside the menu
public final class MenuCommands {
	private static final boolean OFF = Boolean.getBoolean("skysurveyor.gametest");

	private final MenuGate gate = new MenuGate();
	private final BooleanSupplier onSkyblock;

	public MenuCommands(BooleanSupplier onSkyblock) {
		this.onSkyblock = onSkyblock;
	}

	public boolean canOpen(Menu menu) {
		return menu.confirmed && menu.read && !OFF && onSkyblock.getAsBoolean();
	}

	public boolean open(Menu menu) {
		Minecraft client = Minecraft.getInstance();
		ClientPacketListener connection = client.getConnection();
		if (OFF || connection == null || client.player == null) return false;
		boolean container = client.gui.screen() instanceof AbstractContainerScreen<?>;
		if (gate.check(menu, onSkyblock.getAsBoolean(), container, System.currentTimeMillis()) != null) return false;
		return send(connection, menu.command());
	}

	// the Sell plan opens the next menu with the chest still open, so only the gap between commands counts here
	public boolean open(SellGo.Go go) {
		Minecraft client = Minecraft.getInstance();
		ClientPacketListener connection = client.getConnection();
		if (OFF || go == null || connection == null || client.player == null || !onSkyblock.getAsBoolean()) return false;
		if (!gate.gap(System.currentTimeMillis())) return false;
		return send(connection, go.command());
	}

	private static boolean send(ClientPacketListener connection, String command) {
		connection.sendCommand(command);
		return true;
	}
}
