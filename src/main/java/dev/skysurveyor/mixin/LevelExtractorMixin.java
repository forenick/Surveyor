package dev.skysurveyor.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.Guard;

// the only entities the mod may leave out: your own Snowrider rune in first person, far decoration and players
// each has a setting that is off by default, and everything is drawn on an error
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@Shadow
	private ClientLevel level;

	// 26.3 has more arguments here, so only the entity is asked for
	@Inject(method = "isEntityVisible", require = 0, cancellable = true, at = @At("HEAD"))
	private void skysurveyor$leaveOut(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Entity entity) {
		if (Surveyor.FAR.isOn() && Guard.get("far entities", () -> Surveyor.FAR.hides(entity), () -> false)) {
			cir.setReturnValue(false);
			return;
		}
		if (!(entity instanceof ItemDisplay display)) return;
		if (Guard.get("snowrider rune", () -> Surveyor.SNOWRIDER.hides(display), () -> false)) cir.setReturnValue(false);
	}

	@Inject(method = "extractBlockDestroyAnimation", require = 0, at = @At("TAIL"))
	private void skysurveyor$cracks(Camera camera, LevelRenderState state, CallbackInfo ci) {
		Guard.run("block cracks", () -> Surveyor.CRACKS.draw(level, state.blockBreakingRenderStates));
	}
}
