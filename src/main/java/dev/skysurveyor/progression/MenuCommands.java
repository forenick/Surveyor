package dev.skysurveyor.progression;

import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;

// only sender, one command per click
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
		connection.sendCommand(menu.command());
		return true;
	}
}
