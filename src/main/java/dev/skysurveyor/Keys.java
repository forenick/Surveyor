package dev.skysurveyor;

import java.nio.file.Path;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.recorder.MarkKey;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.screen.QuickCalcScreen;
import dev.skysurveyor.screen.QuickMarkScreen;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.McCompat;

final class Keys {
	// options.txt saves the key under this name, renaming it drops what players bound
	private final KeyMapping journal = new KeyMapping("key.shaftjournal.journal", McCompat.KEYBOARD, InputConstants.UNKNOWN.getValue(),
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Surveyor.MOD_ID, "main")));
	private final KeyMapping calc = new KeyMapping("key.skysurveyor.calculator", McCompat.KEYBOARD, InputConstants.UNKNOWN.getValue(),
			journal.getCategory());
	private KeyMapping mark;
	private Supplier<Screen> openNext;

	void register() {
		KeyMappingHelper.registerKeyMapping(journal);
		KeyMappingHelper.registerKeyMapping(calc);
		// key mappings can only be registered at startup, so a change to whether the mark key shows needs a restart
		Path gameDir = FabricLoader.getInstance().getGameDir();
		if (!MarkKey.inControls(gameDir, DataFolder.in(gameDir))) return;
		mark = KeyMappingHelper.registerKeyMapping(new KeyMapping(MarkKey.NAME, McCompat.KEYBOARD, InputConstants.UNKNOWN.getValue(),
				journal.getCategory()));
	}

	void openNextTick(Supplier<Screen> screen) {
		openNext = screen;
	}

	static JournalScreen journal() {
		Surveyor.MONEY.refresh();
		return new JournalScreen();
	}

	void onTick(Minecraft client) {
		while (journal.consumeClick()) openNext = Keys::journal;
		if (pressed(calc) && client.gui.screen() == null) client.gui.setScreen(new QuickCalcScreen());
		if (mark != null && pressed(mark) && client.gui.screen() == null) client.gui.setScreen(new QuickMarkScreen(System.currentTimeMillis(), client.getFps()));
		if (openNext == null) return;
		Supplier<Screen> next = openNext;
		openNext = null;
		client.gui.setScreen(next.get());
	}

	private static boolean pressed(KeyMapping key) {
		boolean pressed = false;
		while (key.consumeClick()) pressed = true;
		return pressed;
	}
}
