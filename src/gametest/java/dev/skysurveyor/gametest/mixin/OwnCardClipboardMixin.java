package dev.skysurveyor.gametest.mixin;

import java.nio.file.Files;
import java.nio.file.Path;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.skysurveyor.card.CardClipboard;

@Mixin(CardClipboard.class)
public abstract class OwnCardClipboardMixin {
	@Inject(method = "copy", at = @At("HEAD"), cancellable = true)
	private static void skysurveyorGametest$keep(Path png, CallbackInfoReturnable<Boolean> cir) {
		if (!Boolean.getBoolean("skysurveyor.clipboard")) cir.setReturnValue(Files.isRegularFile(png));
	}
}
