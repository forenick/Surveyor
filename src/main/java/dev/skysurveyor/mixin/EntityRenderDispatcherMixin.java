package dev.skysurveyor.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.Guard;

// here and not in AvatarRendererMixin: the inventory draws you without this step, no nametag or pet there
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@Inject(method = "extractEntity", at = @At("RETURN"), require = 0)
	private void skysurveyor$ownTag(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
		if (cir.getReturnValue() instanceof AvatarRenderState state) {
			Guard.run("own nametag", () -> Surveyor.COSMETICS.ownTag(entity, state, partialTick));
			Guard.run("outfit near", () -> Surveyor.WEAR.near(entity, state));
		}
	}
}
