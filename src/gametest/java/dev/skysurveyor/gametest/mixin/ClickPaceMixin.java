package dev.skysurveyor.gametest.mixin;

import net.fabricmc.fabric.impl.client.gametest.TestInputImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.skysurveyor.gametest.GameSpeed;

@Mixin(TestInputImpl.class)
public abstract class ClickPaceMixin {
	@Inject(method = "pressMouse", at = @At("HEAD"))
	private void skysurveyorGametest$pace(CallbackInfo ci) {
		GameSpeed.beforeClick();
	}
}
