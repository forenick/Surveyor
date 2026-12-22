package dev.skysurveyor.gametest.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import org.lwjgl.stb.STBImageWrite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.skysurveyor.gametest.GameSpeed;

@Mixin(Minecraft.class)
public abstract class FastTicksMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void skysurveyorGametest$quickPngs(CallbackInfo ci) {
		STBImageWrite.stbi_write_png_compression_level.put(0, 1);
	}

	@ModifyReturnValue(method = "getTickTargetMillis", at = @At("RETURN"))
	private float skysurveyorGametest$faster(float millis) {
		Minecraft mc = (Minecraft) (Object) this;
		// leaps and toasts need the real speed
		GameSpeed.inWorld(mc.level != null && mc.gui.screen() == null);
		return millis / GameSpeed.times();
	}

	@ModifyArg(method = "renderFrame", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/GpuSurface$PresentMode;getSupportedVsyncMode(Ljava/util/Collection;Z)Lcom/mojang/blaze3d/systems/GpuSurface$PresentMode;"), index = 1)
	private boolean skysurveyorGametest$noVsync(boolean vsync) {
		return false;
	}
}
