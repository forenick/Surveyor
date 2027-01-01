package dev.skysurveyor.mixin;

import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.chat.ChatLines;
import dev.skysurveyor.util.Guard;

// adds a badge to the copy that is drawn, the stored message and all listeners keep the original
// calm chat folds or hides the server lines on its list after everything that reads chat has seen them
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements ChatLines {
	@Unique private GuiMessage skysurveyor$in;
	@Unique private GuiMessage skysurveyor$out;

	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private List<GuiMessage> allMessages;
	@Shadow @Final private List<GuiMessage.Line> trimmedMessages;
	@Shadow private int chatScrollbarPos;

	@Shadow
	private void addMessageToDisplayQueue(GuiMessage message) {
	}

	@Shadow
	private void addMessageToQueue(GuiMessage message) {
	}

	@Shadow
	private void refreshTrimmedMessages() {
	}

	@Shadow
	private void logChatMessage(GuiMessage message) {
	}

	@Shadow
	private int getWidth() {
		return 0;
	}

	@Shadow
	private double getScale() {
		return 1;
	}

	@Inject(method = "addServerSystemMessage", require = 0, cancellable = true, at = @At("HEAD"))
	private void skysurveyor$calm(Component message, CallbackInfo ci) {
		if (Guard.get("calm chat", () -> Surveyor.CALM_CHAT.takes(message, this), () -> false)) ci.cancel();
	}

	@Inject(method = "addServerSystemMessage", require = 0, at = @At("RETURN"))
	private void skysurveyor$calmAdded(Component message, CallbackInfo ci) {
		Guard.run("calm chat added", () -> Surveyor.CALM_CHAT.onAdded(message, this));
	}

	@Override
	public GuiMessage skysurveyor$newest() {
		return allMessages.isEmpty() ? null : allMessages.getFirst();
	}

	@Override
	public boolean skysurveyor$isScrolled() {
		return chatScrollbarPos > 0;
	}

	@Override
	public void skysurveyor$log(Component content) {
		logChatMessage(skysurveyor$message(content));
	}

	@Override
	public void skysurveyor$remove(GuiMessage message) {
		if (!allMessages.removeIf(kept -> kept == message)) return;
		// another mod can have put a copy of the message in the drawn lines
		if (!trimmedMessages.removeIf(line -> line.parent() == message)) refreshTrimmedMessages();
	}

	// scrolled up it changes in place so the view stays put, else it moves to the bottom where it stays in sight
	@Override
	public GuiMessage skysurveyor$replace(GuiMessage old, Component content) {
		GuiMessage message = skysurveyor$message(content);
		int at = skysurveyor$indexOf(old);
		if (at >= 0 && chatScrollbarPos > 0) {
			allMessages.set(at, message);
			skysurveyor$redraw(old, message);
			return message;
		}
		if (at >= 0) skysurveyor$remove(old);
		addMessageToDisplayQueue(message);
		addMessageToQueue(message);
		return message;
	}

	@Unique private void skysurveyor$redraw(GuiMessage old, GuiMessage message) {
		int first = 0;
		while (first < trimmedMessages.size() && trimmedMessages.get(first).parent() != old) first++;
		if (first == trimmedMessages.size()) {
			// another mod drew a copy, and a rebuild scrolls a row for every line it adds
			int scrolled = chatScrollbarPos;
			refreshTrimmedMessages();
			chatScrollbarPos = scrolled;
			return;
		}
		int before = trimmedMessages.size();
		trimmedMessages.removeIf(line -> line.parent() == old);
		List<FormattedCharSequence> lines = message.splitLines(minecraft.font, Mth.floor(getWidth() / getScale()));
		for (int i = 0; i < lines.size(); i++) trimmedMessages.add(first, new GuiMessage.Line(message, lines.get(i), i == lines.size() - 1));
		if (first < chatScrollbarPos) chatScrollbarPos += trimmedMessages.size() - before;
	}

	// by identity: a message is a record, and two equal ones can be in chat
	@Unique private int skysurveyor$indexOf(GuiMessage message) {
		for (int i = 0; i < allMessages.size(); i++) if (allMessages.get(i) == message) return i;
		return -1;
	}

	@Unique private GuiMessage skysurveyor$message(Component content) {
		return new GuiMessage(minecraft.gui.hud.getGuiTicks(), content, null, GuiMessageSource.SYSTEM_SERVER, GuiMessageTag.systemSinglePlayer());
	}

	// not at HEAD, other chat mods remember a line by its original object there
	@ModifyVariable(method = "addMessageToDisplayQueue", argsOnly = true, require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"))
	private GuiMessage skysurveyor$badgeParam(GuiMessage message) {
		return skysurveyor$badged(message);
	}

	// splitLines is called on the message loaded before the parameter changed, so that one is swapped too
	@ModifyReceiver(method = "addMessageToDisplayQueue", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"))
	private GuiMessage skysurveyor$badge(GuiMessage message, Font font, int width) {
		return skysurveyor$badged(message);
	}

	@Unique private GuiMessage skysurveyor$badged(GuiMessage message) {
		if (message == skysurveyor$out) return message;
		if (message == skysurveyor$in) return skysurveyor$out;
		if (message.source() != GuiMessageSource.SYSTEM_SERVER) return message;
		GuiMessage out = Guard.get("chat badge", () -> {
			Component badged = Surveyor.BADGES.decorate(message.content());
			return badged == message.content() ? message
					: new GuiMessage(message.addedTime(), badged, message.signature(), message.source(), message.tag());
		}, () -> message);
		skysurveyor$in = message;
		skysurveyor$out = out;
		return out;
	}
}
