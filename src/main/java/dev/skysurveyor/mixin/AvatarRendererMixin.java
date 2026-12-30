package dev.skysurveyor.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.FrameTimes;
import dev.skysurveyor.util.Guard;

// only adds to a nametag vanilla already shows, a hidden one stays hidden
// pets and what's around a player too: the pose is at his feet here and doesn't turn with him
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	// full descriptor, there are bridge methods with the same name
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("TAIL"), require = 0)
	private void skysurveyor$badge(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		if (!(entity instanceof Player player)) return;
		// the only thing taken off a player, by a setting that is off by default
		Guard.run("far armor", () -> Surveyor.FAR.undress(player, state));
		Surveyor.FRAMES.time(FrameTimes.Part.PLAYERS, () -> skysurveyor$mark(player, state));
	}

	@Unique private static void skysurveyor$mark(Player player, AvatarRenderState state) {
		Guard.run("nametag badge", () -> state.nameTag = Surveyor.BADGES.decorateNametag(state.nameTag, player.getUUID(),
				player.getGameProfile().name()));
		Guard.run("nametag look", () -> Surveyor.COSMETICS.mark(state, player.getUUID(), player.getGameProfile().name()));
		Guard.run("outfit", () -> Surveyor.WEAR.mark(state, player.getUUID()));
	}

	@Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At("TAIL"), require = 0)
	private void skysurveyor$look(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		Surveyor.FRAMES.time(FrameTimes.Part.PLAYERS, () -> {
			Guard.run("nametag look draw", () -> Surveyor.COSMETICS.draw(state, pose, collector, camera));
			Guard.run("outfit draw", () -> Surveyor.WEAR.draw(state, pose, collector));
		});
	}
}
