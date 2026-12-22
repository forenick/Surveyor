package dev.skysurveyor.gametest.mixin;

import java.nio.file.Path;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.impl.client.gametest.context.ClientGameTestContextImpl;
import net.fabricmc.fabric.impl.client.gametest.screenshot.TestScreenshotCommonOptionsImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientGameTestContextImpl.class)
public abstract class FreeShotMixin {
	@Inject(method = "saveScreenshot", at = @At("RETURN"))
	private static void skysurveyorGametest$free(NativeImage shot, String name, TestScreenshotCommonOptionsImpl<?> options, CallbackInfoReturnable<Path> cir) {
		shot.close();
	}
}
