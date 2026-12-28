package dev.skysurveyor.util;

import java.nio.file.Path;
import java.util.List;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.GpuDevice;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import org.joml.Quaternionf;

public final class McCompat {
	public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYBOARD;

	private McCompat() {
	}

	public interface ParticleSink {
		void accept(ParticleOptions particle, double x, double y, double z, int count, float dx, float dy, float dz, float speed);
	}

	public static void openPath(Path path) {
		Blaze3D.openPath(path);
	}

	public static void particle(ClientboundLevelParticlesPacket packet, ParticleSink sink) {
		sink.accept(packet.particle(), packet.x(), packet.y(), packet.z(), packet.count(), packet.xDist(), packet.yDist(),
				packet.zDist(), packet.xMaxSpeed());
	}

	public static void tooltip(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner place) {
		graphics.tooltip(font, lines, x, y, place, null, true);
	}

	public static void rotate(PoseStack pose, Quaternionf by) {
		pose.rotate(by);
	}

	public static String gpuName() {
		GpuDevice device = RenderSystem.tryGetDevice();
		if (device == null) return "unknown";
		DeviceInfo info = device.getDeviceInfo();
		return info.name() + ", " + info.vendorName() + ", " + info.backendName() + " " + info.driverInfo();
	}
}
