package dev.skysurveyor.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.ToDoubleFunction;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.TextUtil;

public final class LiveCalmChat {
	private static final String BLANK_ABOVE_STASH = " ";

	private final BooleanSupplier on;
	private final ToDoubleFunction<String> perFine;
	private final CalmChat calm = new CalmChat(TextPatterns.defaults());
	private final List<GuiMessage> stash = new ArrayList<>();
	private GuiMessage pristine;
	private boolean ofStash;

	public LiveCalmChat(BooleanSupplier on, ToDoubleFunction<String> perFine) {
		this.on = on;
		this.perFine = perFine;
	}

	// a shaft is another server, so each one starts a new line
	public void onWorldChange() {
		calm.clear();
		pristine = null;
	}

	// true when the game shouldn't add this line itself
	public boolean takes(Component message, ChatLines chat) {
		ofStash = false;
		if (!on.getAsBoolean()) {
			// a line that missed drops can't count on
			onWorldChange();
			return false;
		}
		String legacy = TextUtil.toLegacy(message);
		switch (calm.read(legacy)) {
			case PRISTINE -> {
				calm.add(legacy);
				pristine = chat.skysurveyor$replace(pristine, line());
				chat.skysurveyor$log(message);
				return true;
			}
			case COMPACT -> {
				chat.skysurveyor$log(message);
				return true;
			}
			case STASH_COUNT -> {
				GuiMessage above = chat.skysurveyor$newest();
				// taking lines away would move what someone is reading, so an old set waits for the next one
				if (!chat.skysurveyor$isScrolled()) {
					stash.forEach(chat::skysurveyor$remove);
					stash.clear();
				}
				if (above != null && above.content().getString().equals(BLANK_ABOVE_STASH)) stash.add(above);
				ofStash = true;
			}
			case STASH_TYPES, STASH_CLICK, STASH_BLANK -> ofStash = true;
			case OTHER -> {
			}
		}
		return false;
	}

	public void onAdded(Component message, ChatLines chat) {
		GuiMessage added = chat.skysurveyor$newest();
		if (ofStash && added != null && added.content() == message) stash.add(added);
		ofStash = false;
	}

	private Component line() {
		MutableComponent line = Component.literal(calm.text(perFine));
		String hover = calm.hover();
		return hover == null ? line : line.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}
}
