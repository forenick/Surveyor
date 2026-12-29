package dev.skysurveyor.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.Guard;

// the only entity the mod may leave out: the player's own Snowrider rune in first person, off by default
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	// 26.3 has more arguments here, so only the entity is asked for
	@Inject(method = "isEntityVisible", require = 0, cancellable = true, at = @At("HEAD"))
	private void skysurveyor$hideRune(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Entity entity) {
		if (!(entity instanceof ItemDisplay display)) return;
		if (Guard.get("snowrider rune", () -> Surveyor.SNOWRIDER.hides(display), () -> false)) cir.setReturnValue(false);
	}
}
