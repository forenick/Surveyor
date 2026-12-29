package dev.skysurveyor.gametest.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyboardHandler.class)
public abstract class OwnClipboardMixin {
	// the hidden desktop shares the real clipboard, tests would overwrite what the developer copied
	@Unique private static volatile String skysurveyorGametest$text = "";

	@Inject(method = "getClipboard", at = @At("HEAD"), cancellable = true)
	private void skysurveyorGametest$get(CallbackInfoReturnable<String> cir) {
		if (!Boolean.getBoolean("skysurveyor.clipboard")) cir.setReturnValue(skysurveyorGametest$text);
	}

	@Inject(method = "setClipboard", at = @At("HEAD"), cancellable = true)
	private void skysurveyorGametest$set(String text, CallbackInfo ci) {
		if (Boolean.getBoolean("skysurveyor.clipboard")) return;
		skysurveyorGametest$text = text;
		ci.cancel();
	}
}
