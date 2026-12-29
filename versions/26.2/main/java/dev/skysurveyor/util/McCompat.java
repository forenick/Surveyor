package dev.skysurveyor.util;

import java.nio.file.Path;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.util.Util;
import org.joml.Quaternionf;

public final class McCompat {
	public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYSYM;

	private McCompat() {
	}

	public interface ParticleSink {
		void accept(ParticleOptions particle, double x, double y, double z, int count, float dx, float dy, float dz, float speed);
	}

	public static void openPath(Path path) {
		Util.getPlatform().openPath(path);
	}

	public static void particle(ClientboundLevelParticlesPacket packet, ParticleSink sink) {
		sink.accept(packet.getParticle(), packet.getX(), packet.getY(), packet.getZ(), packet.getCount(), packet.getXDist(), packet.getYDist(),
				packet.getZDist(), packet.getMaxSpeed());
	}

	public static void tooltip(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner place) {
		graphics.tooltip(font, lines, x, y, place, null);
	}

	public static void rotate(PoseStack pose, Quaternionf by) {
		pose.mulPose(by);
	}

	public static String gpuName() {
		GpuDevice device = RenderSystem.tryGetDevice();
		if (device == null) return "unknown";
		DeviceInfo info = device.getDeviceInfo();
		return info.name() + ", " + info.vendorName() + ", " + info.backendName() + " " + info.driverInfo();
	}
}
