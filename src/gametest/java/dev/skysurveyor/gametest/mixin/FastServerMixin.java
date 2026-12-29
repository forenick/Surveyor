package dev.skysurveyor.gametest.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.TickRateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import dev.skysurveyor.gametest.GameSpeed;

@Mixin(TickRateManager.class)
public abstract class FastServerMixin {
	@ModifyReturnValue(method = "nanosecondsPerTick", at = @At("RETURN"))
	private long skysurveyorGametest$faster(long nanos) {
		return nanos / GameSpeed.times();
	}
}
