package dev.skysurveyor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.Guard;

// only adds a badge to the copy that is drawn, the stored message and all listeners keep the original
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@Unique private GuiMessage skysurveyor$in;
	@Unique private GuiMessage skysurveyor$out;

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
