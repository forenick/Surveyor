package dev.skysurveyor.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.Guard;

// only adds a badge to the name drawn, getNameForDisplay stays clean for detection and the recorder
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	@ModifyExpressionValue(method = "extractRenderState", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getNameForDisplay(Lnet/minecraft/client/multiplayer/PlayerInfo;)Lnet/minecraft/network/chat/Component;"))
	private Component skysurveyor$badge(Component name) {
		return Guard.get("tab badge", () -> Surveyor.BADGES.decorateTab(name), () -> name);
	}
}
