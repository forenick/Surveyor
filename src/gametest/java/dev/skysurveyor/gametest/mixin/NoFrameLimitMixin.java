package dev.skysurveyor.gametest.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FramerateLimitTracker.class)
public abstract class NoFrameLimitMixin {
	@ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
	private int skysurveyorGametest$unlimited(int limit) {
		return 260;
	}
}
