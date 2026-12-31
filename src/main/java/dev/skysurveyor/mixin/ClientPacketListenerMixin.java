package dev.skysurveyor.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;

// only reads, except for the dust of a hidden Snowrider rune. HEAD runs a first time on the network thread
// only chat is required: if another target moves, one feature is gone instead of a crash on join
@Mixin(value = ClientPacketListener.class, priority = 500)
public abstract class ClientPacketListenerMixin {
	private static final String ENSURE_THREAD =
			"Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";

	@Inject(method = "handleSystemChat", at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onSystemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
		Guard.run("recorder chat", () -> Surveyor.RECORDER.onGameMessage(packet.content(), packet.overlay()));
		Guard.run("chat", () -> Surveyor.TRACKER.onGameMessage(packet.content(), packet.overlay()));
	}

	@Inject(method = "setTitleText", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onTitle(ClientboundSetTitleTextPacket packet, CallbackInfo ci) {
		Guard.run("recorder title", () -> Surveyor.RECORDER.onTitle(packet.text(), false));
	}

	@Inject(method = "setSubtitleText", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onSubtitle(ClientboundSetSubtitleTextPacket packet, CallbackInfo ci) {
		Guard.run("recorder title", () -> Surveyor.RECORDER.onTitle(packet.text(), true));
	}

	@Inject(method = "handleLogin", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
		Guard.run("server change", () -> Surveyor.HUD.onServerChange());
	}

	// a respawn in the same dimension keeps the ClientLevel, so the level alone would miss a server change
	@Inject(method = "handleRespawn", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onRespawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
		Guard.run("server change", () -> Surveyor.HUD.onServerChange());
	}

	@Inject(method = "handleSoundEvent", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onSound(ClientboundSoundPacket packet, CallbackInfo ci) {
		Guard.run("recorder sound", () -> Surveyor.RECORDER.onSound(packet.getSound(), packet.getSource(), packet.getX(), packet.getY(),
				packet.getZ(), packet.getVolume(), packet.getPitch(), null));
		Guard.run("corpse ping", () -> Surveyor.CORPSES.onSound(packet.getSound(), packet.getPitch(), packet.getX(), packet.getY(), packet.getZ()));
	}

	@Inject(method = "handleSoundEntityEvent", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onEntitySound(ClientboundSoundEntityPacket packet, CallbackInfo ci) {
		Guard.run("recorder sound", () -> Surveyor.RECORDER.onSound(packet.getSound(), packet.getSource(), 0, 0, 0, packet.getVolume(),
				packet.getPitch(), packet.getId()));
		Guard.run("corpse ping", () -> Surveyor.CORPSES.onEntitySound(packet.getSound(), packet.getPitch(), packet.getId()));
	}

	@Inject(method = "handleParticleEvent", require = 0, cancellable = true, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onParticle(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
		Guard.run("recorder particle", () -> McCompat.particle(packet, Surveyor.RECORDER::onParticle));
		Guard.run("snowrider dust", () -> McCompat.particle(packet, (particle, x, y, z, count, dx, dy, dz, speed) -> {
			if (Surveyor.SNOWRIDER.hides(particle, x, y, z)) ci.cancel();
		}));
	}

	@Inject(method = "handleSetEntityMotion", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onMotion(ClientboundSetEntityMotionPacket packet, CallbackInfo ci) {
		Guard.run("leap motion", () -> Surveyor.LEAP.onMotion(packet.id(), packet.movement()));
	}

	@Inject(method = "handleBlockChangedAck", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onBlockAck(ClientboundBlockChangedAckPacket packet, CallbackInfo ci) {
		Guard.run("block ack", () -> Surveyor.HUD.onBlockAck(packet.sequence()));
	}

	@Inject(method = "handleBlockDestruction", require = 0, at = @At(value = "INVOKE", target = ENSURE_THREAD, shift = At.Shift.AFTER))
	private void skysurveyor$onBlockCrack(ClientboundBlockDestructionPacket packet, CallbackInfo ci) {
		Guard.run("recorder block crack", () -> Surveyor.RECORDER.onBlockCrack(Minecraft.getInstance().player, packet.getId(),
				packet.getPos(), packet.getProgress()));
	}
}
