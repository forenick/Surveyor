package dev.skysurveyor.chat;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

// what calm chat needs from the game's chat, ChatComponentMixin has it
public interface ChatLines {
	GuiMessage skysurveyor$newest();

	boolean skysurveyor$isScrolled();

	void skysurveyor$remove(GuiMessage message);

	// old may be null or long gone
	GuiMessage skysurveyor$replace(GuiMessage old, Component content);

	void skysurveyor$log(Component content);
}
